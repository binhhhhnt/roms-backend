package com.roms.unit;

import com.roms.entity.RefreshToken;
import com.roms.entity.RestaurantTable;
import com.roms.entity.ServiceSession;
import com.roms.entity.User;
import com.roms.enums.UserRole;
import com.roms.repository.RefreshTokenRepository;
import com.roms.repository.ServiceSessionRepository;
import com.roms.repository.UserRepository;
import com.roms.security.JwtTokenProvider;
import com.roms.security.UserPrincipal;
import com.roms.websocket.WebSocketAuthChannelInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketAuthChannelInterceptorUnitTest {

    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private ServiceSessionRepository serviceSessionRepository;
    @Mock private MessageChannel channel;

    private WebSocketAuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketAuthChannelInterceptor(
                jwtTokenProvider, userRepository, refreshTokenRepository, serviceSessionRepository);
    }

    @Test
    @DisplayName("UTCID01 (TC-F046-01) - CONNECT with valid Bearer JWT authenticates UserPrincipal")
    void preSend_ConnectValidJwt_Authenticates() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer valid-jwt");
        accessor.setLeaveMutable(true);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        User u = new User(); u.setId(1L); u.setUsername("staff"); u.setRole(UserRole.SERVICE_STAFF); u.setIsActive(true);
        RefreshToken rt = new RefreshToken(); rt.setId(10L); rt.setExpiresAt(LocalDateTime.now().plusHours(1));

        when(jwtTokenProvider.validateToken("valid-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserId("valid-jwt")).thenReturn(1L);
        when(jwtTokenProvider.getSessionId("valid-jwt")).thenReturn(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(10L)).thenReturn(Optional.of(rt));

        Message<?> out = interceptor.preSend(msg, channel);

        StompHeaderAccessor outAcc = StompHeaderAccessor.wrap(out);
        assertThat(outAcc.getUser()).isInstanceOf(UsernamePasswordAuthenticationToken.class);
    }

    @Test
    @DisplayName("UTCID02 (TC-F046-02) - SUBSCRIBE by TABLE_ACCOUNT to own session topic succeeds")
    void preSend_SubscribeTableAccountOwnSession_Succeeds() {
        UserPrincipal p = new UserPrincipal(5L, "table5", "Password@123", "T5", UserRole.TABLE_ACCOUNT, 5L, 1L, true);
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setUser(new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
        accessor.setDestination("/topic/session/10/orders");
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        RestaurantTable table = new RestaurantTable(); table.setId(5L);
        ServiceSession session = new ServiceSession(); session.setId(10L); session.setTable(table);
        when(serviceSessionRepository.findById(10L)).thenReturn(Optional.of(session));

        Message<?> out = interceptor.preSend(msg, channel);
        assertThat(out).isNotNull();
    }

    @Test
    @DisplayName("UTCID03 (TC-F046-03) - CONNECT missing token or expired session throws")
    void preSend_ConnectMissingOrExpired_Throws() {
        StompHeaderAccessor missingAcc = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> missingMsg = MessageBuilder.createMessage(new byte[0], missingAcc.getMessageHeaders());
        assertThatThrownBy(() -> interceptor.preSend(missingMsg, channel))
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);

        StompHeaderAccessor expiredAcc = StompHeaderAccessor.create(StompCommand.CONNECT);
        expiredAcc.setNativeHeader("Authorization", "Bearer bad-jwt");
        Message<byte[]> expiredMsg = MessageBuilder.createMessage(new byte[0], expiredAcc.getMessageHeaders());
        when(jwtTokenProvider.validateToken("bad-jwt")).thenReturn(false);
        assertThatThrownBy(() -> interceptor.preSend(expiredMsg, channel))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F046-04) - SUBSCRIBE unauthenticated or unauthorized destination throws AccessDeniedException")
    void preSend_SubscribeUnauthorized_ThrowsAccessDenied() {
        StompHeaderAccessor unauth = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        unauth.setDestination("/topic/kitchen/orders");
        Message<byte[]> unauthMsg = MessageBuilder.createMessage(new byte[0], unauth.getMessageHeaders());
        assertThatThrownBy(() -> interceptor.preSend(unauthMsg, channel))
                .isInstanceOf(AccessDeniedException.class);

        UserPrincipal p = new UserPrincipal(5L, "table5", "Password@123", "T5", UserRole.TABLE_ACCOUNT, 5L, 1L, true);
        StompHeaderAccessor forbidden = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        forbidden.setUser(new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
        forbidden.setDestination("/topic/kitchen/orders");
        Message<byte[]> forbiddenMsg = MessageBuilder.createMessage(new byte[0], forbidden.getMessageHeaders());
        assertThatThrownBy(() -> interceptor.preSend(forbiddenMsg, channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("UTCID05 (TC-F046-05) - Immutable CONNECT accessor builds new Message; SEND passes through")
    void preSend_ImmutableAccessorAndSend_Handled() {
        StompHeaderAccessor sendAcc = StompHeaderAccessor.create(StompCommand.SEND);
        Message<byte[]> sendMsg = MessageBuilder.createMessage(new byte[0], sendAcc.getMessageHeaders());
        assertThat(interceptor.preSend(sendMsg, channel)).isSameAs(sendMsg);

        StompHeaderAccessor immAcc = StompHeaderAccessor.create(StompCommand.CONNECT);
        immAcc.setNativeHeader("token", "valid-jwt");
        Message<byte[]> immMsg = MessageBuilder.createMessage(new byte[0], immAcc.getMessageHeaders());
        User u = new User(); u.setId(1L); u.setUsername("staff"); u.setRole(UserRole.SERVICE_STAFF); u.setIsActive(true);
        RefreshToken rt = new RefreshToken(); rt.setId(10L); rt.setExpiresAt(LocalDateTime.now().plusHours(1));

        when(jwtTokenProvider.validateToken("valid-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserId("valid-jwt")).thenReturn(1L);
        when(jwtTokenProvider.getSessionId("valid-jwt")).thenReturn(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(10L)).thenReturn(Optional.of(rt));

        Message<?> out = interceptor.preSend(immMsg, channel);
        assertThat(StompHeaderAccessor.wrap(out).getUser()).isNotNull();
    }
}
