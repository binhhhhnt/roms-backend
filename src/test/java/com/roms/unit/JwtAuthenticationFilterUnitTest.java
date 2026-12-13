package com.roms.unit;

import com.roms.entity.RefreshToken;
import com.roms.entity.User;
import com.roms.enums.UserRole;
import com.roms.repository.RefreshTokenRepository;
import com.roms.repository.UserRepository;
import com.roms.security.JwtAuthenticationFilter;
import com.roms.security.JwtTokenProvider;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterUnitTest {

    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User activeUser() {
        User u = new User();
        u.setId(1L); u.setUsername("u1"); u.setRole(UserRole.OWNER); u.setIsActive(true);
        return u;
    }

    @Test
    @DisplayName("UTCID01 (TC-F007-01) - Valid Bearer JWT with active user and session sets SecurityContext")
    void doFilter_ValidToken_SetsSecurityContext() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtTokenProvider, userRepository, refreshTokenRepository);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer valid-jwt");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        RefreshToken session = new RefreshToken();
        session.setId(10L); session.setExpiresAt(LocalDateTime.now().plusHours(1));

        when(jwtTokenProvider.validateToken("valid-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserId("valid-jwt")).thenReturn(1L);
        when(jwtTokenProvider.getSessionId("valid-jwt")).thenReturn(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(activeUser()));
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(10L)).thenReturn(Optional.of(session));

        filter.doFilter(req, res, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        verify(chain).doFilter(req, res);
    }

    @Test
    @DisplayName("UTCID02 (TC-F007-02) - Missing or non-Bearer header leaves SecurityContext empty")
    void doFilter_MissingHeader_LeavesContextEmpty() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtTokenProvider, userRepository, refreshTokenRepository);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Basic abc");
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(eq(req), any());
    }

    @Test
    @DisplayName("UTCID03 (TC-F007-03) - Inactive user leaves SecurityContext empty")
    void doFilter_InactiveUser_LeavesContextEmpty() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtTokenProvider, userRepository, refreshTokenRepository);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer valid-jwt");
        FilterChain chain = mock(FilterChain.class);
        User u = activeUser(); u.setIsActive(false);

        when(jwtTokenProvider.validateToken("valid-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserId("valid-jwt")).thenReturn(1L);
        when(jwtTokenProvider.getSessionId("valid-jwt")).thenReturn(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(u));

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(eq(req), any());
    }

    @Test
    @DisplayName("UTCID04 (TC-F007-04) - Session expiresAt in the past leaves SecurityContext empty")
    void doFilter_ExpiredSession_LeavesContextEmpty() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtTokenProvider, userRepository, refreshTokenRepository);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer valid-jwt");
        FilterChain chain = mock(FilterChain.class);
        RefreshToken session = new RefreshToken(); session.setExpiresAt(LocalDateTime.now().minusSeconds(1));

        when(jwtTokenProvider.validateToken("valid-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserId("valid-jwt")).thenReturn(1L);
        when(jwtTokenProvider.getSessionId("valid-jwt")).thenReturn(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(activeUser()));
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(10L)).thenReturn(Optional.of(session));

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(eq(req), any());
    }

    @Test
    @DisplayName("UTCID05 (TC-F007-05) - Repository exception is caught and filter chain continues")
    void doFilter_RepositoryThrows_ContinuesChain() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtTokenProvider, userRepository, refreshTokenRepository);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer valid-jwt");
        FilterChain chain = mock(FilterChain.class);

        when(jwtTokenProvider.validateToken("valid-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserId("valid-jwt")).thenReturn(1L);
        when(jwtTokenProvider.getSessionId("valid-jwt")).thenReturn(10L);
        when(userRepository.findById(1L)).thenThrow(new RuntimeException("DB error"));

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(eq(req), any());
    }
}
