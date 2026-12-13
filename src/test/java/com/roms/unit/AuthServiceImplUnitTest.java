package com.roms.unit;

import com.roms.dto.request.ForgotPasswordRequest;
import com.roms.dto.request.LoginRequest;
import com.roms.dto.request.ResetPasswordRequest;
import com.roms.dto.request.VerifyOtpRequest;
import com.roms.dto.response.AuthResult;
import com.roms.entity.RefreshToken;
import com.roms.entity.User;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.exception.UnauthorizedException;
import com.roms.repository.UserRepository;
import com.roms.security.JwtProperties;
import com.roms.security.JwtTokenProvider;
import com.roms.security.TokenHashUtil;
import com.roms.service.EmailService;
import com.roms.service.OtpRedisService;
import com.roms.service.RefreshTokenService;
import com.roms.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplUnitTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private OtpRedisService otpRedisService;
    @Mock private EmailService emailService;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("roms-super-secret-key-at-least-32-bytes-long-12345");
        jwtProperties.setAccessTokenExpirationSeconds(900);
        jwtProperties.setRefreshTokenStaffExpirationDays(7);
        jwtProperties.setRefreshTokenTabletExpirationDays(30);

        authService = new AuthServiceImpl(
                userRepository, refreshTokenService, jwtTokenProvider,
                passwordEncoder, jwtProperties, otpRedisService, emailService
        );
    }

    private User activeUser(Long id, UserRole role) {
        User u = new User();
        u.setId(id);
        u.setUsername("user" + id);
        u.setPasswordHash("hashed");
        u.setEmail("user" + id + "@roms.vn");
        u.setRole(role);
        u.setIsActive(true);
        return u;
    }

    @Test
    @DisplayName("UTCID01 (TC-F001-01) - Active staff user logs in with valid credentials")
    void login_ActiveStaff_ReturnsStaffTtlAndTokens() {
        User user = activeUser(1L, UserRole.SERVICE_STAFF);
        LoginRequest req = LoginRequest.builder().username("service01").password("Password@123").deviceId("web").build();
        RefreshToken session = new RefreshToken(); session.setId(10L);
        when(userRepository.findByUsername("service01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password@123", "hashed")).thenReturn(true);
        when(refreshTokenService.createSession(eq(user), anyString(), eq("web"), eq(7))).thenReturn(session);
        when(jwtTokenProvider.generateAccessToken(1L, UserRole.SERVICE_STAFF, 10L)).thenReturn("jwt-token");

        AuthResult result = authService.login(req, "web");

        assertThat(result.getAuthResponse().getAccessToken()).isEqualTo("jwt-token");
        assertThat(result.getMaxAgeSeconds()).isEqualTo(7 * 86400);
    }

    @Test
    @DisplayName("UTCID02 (TC-F001-02) - Active TABLE_ACCOUNT logs in with tablet TTL")
    void login_ActiveTableAccount_UsesTabletTtl() {
        User user = activeUser(2L, UserRole.TABLE_ACCOUNT);
        LoginRequest req = LoginRequest.builder().username("user2").password("Password@123").deviceId("tab1").build();
        RefreshToken session = new RefreshToken(); session.setId(20L);
        when(userRepository.findByUsername("user2")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password@123", "hashed")).thenReturn(true);
        when(refreshTokenService.createSession(eq(user), anyString(), eq("tab1"), eq(30))).thenReturn(session);
        when(jwtTokenProvider.generateAccessToken(2L, UserRole.TABLE_ACCOUNT, 20L)).thenReturn("jwt-tab");

        AuthResult result = authService.login(req, "tab1");

        assertThat(result.getMaxAgeSeconds()).isEqualTo(30 * 86400);
    }

    @Test
    @DisplayName("UTCID03 (TC-F001-03) - Unknown username throws UnauthorizedException")
    void login_UnknownUsername_ThrowsUnauthorized() {
        LoginRequest req = LoginRequest.builder().username("missing").password("Password@123").build();
        when(userRepository.findByUsername("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(req, "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid username or password");
    }

    @Test
    @DisplayName("UTCID04 (TC-F001-04) - Password mismatch throws UnauthorizedException")
    void login_WrongPassword_ThrowsUnauthorized() {
        User user = activeUser(1L, UserRole.OWNER);
        LoginRequest req = LoginRequest.builder().username("service01").password("WrongPass@123").build();
        when(userRepository.findByUsername("service01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPass@123", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(req, "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid username or password");
    }

    @Test
    @DisplayName("UTCID05 (TC-F001-05) - Inactive user throws UnauthorizedException")
    void login_InactiveUser_ThrowsUnauthorized() {
        User user = activeUser(1L, UserRole.OWNER);
        user.setIsActive(false);
        LoginRequest req = LoginRequest.builder().username("service01").password("Password@123").build();
        when(userRepository.findByUsername("service01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password@123", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(req, "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Account is inactive");
    }

    @Test
    @DisplayName("UTCID06 (TC-F001-06) - Null deviceId delegates safely to createSession")
    void login_NullDeviceId_Succeeds() {
        User user = activeUser(1L, UserRole.OWNER);
        LoginRequest req = LoginRequest.builder().username("service01").password("Password@123").build();
        RefreshToken session = new RefreshToken(); session.setId(11L);
        when(userRepository.findByUsername("service01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password@123", "hashed")).thenReturn(true);
        when(refreshTokenService.createSession(eq(user), anyString(), isNull(), eq(7))).thenReturn(session);
        when(jwtTokenProvider.generateAccessToken(1L, UserRole.OWNER, 11L)).thenReturn("jwt");

        AuthResult result = authService.login(req, null);

        assertThat(result.getAuthResponse().getAccessToken()).isEqualTo("jwt");
    }

    @Test
    @DisplayName("UTCID01 (TC-F002-01) - Valid staff refresh token with whitespace rotates session")
    void refresh_ValidStaffToken_RotatesAndReturnsTokens() {
        User user = activeUser(1L, UserRole.SERVICE_STAFF);
        RefreshToken session = new RefreshToken();
        session.setId(10L); session.setUser(user); session.setExpiresAt(LocalDateTime.now().plusDays(2));
        when(refreshTokenService.findSessionByTokenHash(TokenHashUtil.sha256("raw-token"))).thenReturn(Optional.of(session));
        when(refreshTokenService.rotateSession(eq(10L), anyString(), eq(7))).thenReturn(session);
        when(jwtTokenProvider.generateAccessToken(1L, UserRole.SERVICE_STAFF, 10L)).thenReturn("new-jwt");

        AuthResult result = authService.refresh("  raw-token  ", "web");

        assertThat(result.getAuthResponse().getAccessToken()).isEqualTo("new-jwt");
        assertThat(result.getMaxAgeSeconds()).isEqualTo(7 * 86400);
    }

    @Test
    @DisplayName("UTCID02 (TC-F002-02) - Valid TABLE_ACCOUNT refresh token uses tablet TTL")
    void refresh_ValidTableToken_UsesTabletTtl() {
        User user = activeUser(2L, UserRole.TABLE_ACCOUNT);
        RefreshToken session = new RefreshToken();
        session.setId(20L); session.setUser(user); session.setExpiresAt(LocalDateTime.now().plusDays(10));
        when(refreshTokenService.findSessionByTokenHash(TokenHashUtil.sha256("tok"))).thenReturn(Optional.of(session));
        when(refreshTokenService.rotateSession(eq(20L), anyString(), eq(30))).thenReturn(session);
        when(jwtTokenProvider.generateAccessToken(2L, UserRole.TABLE_ACCOUNT, 20L)).thenReturn("tab-jwt");

        AuthResult result = authService.refresh("tok", "tab");

        assertThat(result.getMaxAgeSeconds()).isEqualTo(30 * 86400);
    }

    @Test
    @DisplayName("UTCID03 (TC-F002-03) - Null or blank refresh token throws UnauthorizedException")
    void refresh_BlankToken_ThrowsUnauthorized() {
        assertThatThrownBy(() -> authService.refresh("   ", "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Refresh token is required");
    }

    @Test
    @DisplayName("UTCID04 (TC-F002-04) - Unknown token hash throws UnauthorizedException")
    void refresh_UnknownHash_ThrowsUnauthorized() {
        when(refreshTokenService.findSessionByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh("unknown", "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Invalid refresh token");
    }

    @Test
    @DisplayName("UTCID05 (TC-F002-05) - Revoked session throws UnauthorizedException")
    void refresh_RevokedSession_ThrowsUnauthorized() {
        RefreshToken session = new RefreshToken();
        session.setRevokedAt(LocalDateTime.now().minusMinutes(1));
        when(refreshTokenService.findSessionByTokenHash(anyString())).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> authService.refresh("tok", "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Session has been revoked");
    }

    @Test
    @DisplayName("UTCID06 (TC-F002-06) - Expired session throws UnauthorizedException")
    void refresh_ExpiredSession_ThrowsUnauthorized() {
        RefreshToken session = new RefreshToken();
        session.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(refreshTokenService.findSessionByTokenHash(anyString())).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> authService.refresh("tok", "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Session has expired");
    }

    @Test
    @DisplayName("UTCID07 (TC-F002-07) - Inactive user throws UnauthorizedException")
    void refresh_InactiveUser_ThrowsUnauthorized() {
        User user = activeUser(1L, UserRole.OWNER); user.setIsActive(false);
        RefreshToken session = new RefreshToken();
        session.setUser(user); session.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(refreshTokenService.findSessionByTokenHash(anyString())).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> authService.refresh("tok", "web"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Account is inactive");
    }

    @Test
    @DisplayName("UTCID08 (TC-F002-08) - Mismatched deviceId currently succeeds (NEED CONFIRMATION)")
    void refresh_MismatchedDeviceId_CurrentlyIgnored() {
        User user = activeUser(1L, UserRole.OWNER);
        RefreshToken session = new RefreshToken();
        session.setId(10L); session.setUser(user); session.setDeviceId("device-A");
        session.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(refreshTokenService.findSessionByTokenHash(anyString())).thenReturn(Optional.of(session));
        when(refreshTokenService.rotateSession(eq(10L), anyString(), eq(7))).thenReturn(session);
        when(jwtTokenProvider.generateAccessToken(1L, UserRole.OWNER, 10L)).thenReturn("jwt");

        AuthResult result = authService.refresh("tok", "device-B");

        assertThat(result.getAuthResponse().getAccessToken()).isEqualTo("jwt");
    }

    @Test
    @DisplayName("UTCID01 (TC-F003-01) - Active user receives 6-digit OTP stored in Redis and emailed")
    void forgotPassword_ActiveUser_StoresAndEmailsOtp() {
        User user = activeUser(1L, UserRole.OWNER);
        when(userRepository.findByEmail("service01@roms.vn")).thenReturn(Optional.of(user));

        authService.forgotPassword(ForgotPasswordRequest.builder().email(" Service01@Roms.VN ").build());

        verify(otpRedisService).storeOtp(eq("service01@roms.vn"), argThat(h -> h.length() == 64));
        verify(emailService).sendOtpEmail(eq("service01@roms.vn"), argThat(otp -> otp.matches("\\d{6}")));
    }

    @Test
    @DisplayName("UTCID02 (TC-F003-02) - Unknown email completes silently without storing or emailing")
    void forgotPassword_UnknownEmail_SilentNoOp() {
        when(userRepository.findByEmail("none@roms.vn")).thenReturn(Optional.empty());
        authService.forgotPassword(ForgotPasswordRequest.builder().email("none@roms.vn").build());
        verifyNoInteractions(otpRedisService, emailService);
    }

    @Test
    @DisplayName("UTCID03 (TC-F003-03) - Inactive user completes silently without storing or emailing")
    void forgotPassword_InactiveUser_SilentNoOp() {
        User user = activeUser(1L, UserRole.OWNER); user.setIsActive(false);
        when(userRepository.findByEmail("service01@roms.vn")).thenReturn(Optional.of(user));
        authService.forgotPassword(ForgotPasswordRequest.builder().email("service01@roms.vn").build());
        verifyNoInteractions(otpRedisService, emailService);
    }

    @Test
    @DisplayName("UTCID04 (TC-F003-04) - Redis storeOtp failure prevents email from being sent")
    void forgotPassword_RedisFails_DoesNotSendEmail() {
        User user = activeUser(1L, UserRole.OWNER);
        when(userRepository.findByEmail("service01@roms.vn")).thenReturn(Optional.of(user));
        doThrow(new RuntimeException("Redis down")).when(otpRedisService).storeOtp(anyString(), anyString());

        assertThatThrownBy(() -> authService.forgotPassword(ForgotPasswordRequest.builder().email("service01@roms.vn").build()))
                .isInstanceOf(RuntimeException.class);
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("UTCID01 (TC-F004-01) - Valid OTP within attempt limit succeeds")
    void verifyOtp_ValidOtp_Succeeds() {
        when(otpRedisService.isMaxAttemptsReached("a@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("a@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));

        authService.verifyOtp(VerifyOtpRequest.builder().email("a@roms.vn").otp("123456").build());

        verify(otpRedisService, never()).incrementAttempts(anyString());
    }

    @Test
    @DisplayName("UTCID02 (TC-F004-02) - Max attempts reached throws OTP_MAX_ATTEMPTS_EXCEEDED")
    void verifyOtp_MaxAttemptsReached_Throws() {
        when(otpRedisService.isMaxAttemptsReached("a@roms.vn")).thenReturn(true);
        assertThatThrownBy(() -> authService.verifyOtp(VerifyOtpRequest.builder().email("a@roms.vn").otp("123456").build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("OTP_MAX_ATTEMPTS_EXCEEDED");
    }

    @Test
    @DisplayName("UTCID03 (TC-F004-03) - Missing or expired OTP throws OTP_EXPIRED_OR_INVALID")
    void verifyOtp_MissingOtp_Throws() {
        when(otpRedisService.isMaxAttemptsReached("a@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("a@roms.vn")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.verifyOtp(VerifyOtpRequest.builder().email("a@roms.vn").otp("123456").build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("OTP_EXPIRED_OR_INVALID");
    }

    @Test
    @DisplayName("UTCID04 (TC-F004-04) - Wrong OTP increments attempts and throws INVALID_OTP")
    void verifyOtp_WrongOtp_IncrementsAndThrows() {
        when(otpRedisService.isMaxAttemptsReached("a@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("a@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));
        when(otpRedisService.incrementAttempts("a@roms.vn")).thenReturn(2);
        when(otpRedisService.getMaxAttempts()).thenReturn(5);

        assertThatThrownBy(() -> authService.verifyOtp(VerifyOtpRequest.builder().email("a@roms.vn").otp("000000").build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("INVALID_OTP");
    }

    @Test
    @DisplayName("UTCID05 (TC-F004-05) - Leading/trailing spaces on OTP are trimmed before matching")
    void verifyOtp_WhitespaceOtp_TrimsAndSucceeds() {
        when(otpRedisService.isMaxAttemptsReached("a@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("a@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));

        authService.verifyOtp(VerifyOtpRequest.builder().email("a@roms.vn").otp(" 123456 ").build());
        verify(otpRedisService, never()).incrementAttempts(anyString());
    }

    @Test
    @DisplayName("UTCID06 (TC-F004-06) - Boundary: 4th failure allowed vs 5th attempt blocked")
    void verifyOtp_AttemptBoundary_4vs5() {
        VerifyOtpRequest req = VerifyOtpRequest.builder().email("a@roms.vn").otp("000000").build();
        when(otpRedisService.isMaxAttemptsReached("a@roms.vn")).thenReturn(false).thenReturn(true);
        when(otpRedisService.getOtpHash("a@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));
        when(otpRedisService.incrementAttempts("a@roms.vn")).thenReturn(4);
        when(otpRedisService.getMaxAttempts()).thenReturn(5);

        assertThatThrownBy(() -> authService.verifyOtp(req))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("INVALID_OTP");
        assertThatThrownBy(() -> authService.verifyOtp(req))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("OTP_MAX_ATTEMPTS_EXCEEDED");
    }

    @Test
    @DisplayName("UTCID01 (TC-F005-01) - Valid OTP resets password, deletes OTP, and revokes all sessions")
    void resetPassword_Valid_UpdatesAndRevokesAll() {
        User user = activeUser(1L, UserRole.OWNER);
        ResetPasswordRequest req = ResetPasswordRequest.builder()
                .email("service01@roms.vn").otp("123456").newPassword("newPass").build();
        when(otpRedisService.isMaxAttemptsReached("service01@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("service01@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));
        when(userRepository.findByEmail("service01@roms.vn")).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("newPass")).thenReturn("newHash");

        authService.resetPassword(req);

        assertThat(user.getPasswordHash()).isEqualTo("newHash");
        verify(userRepository).saveAndFlush(user);
        verify(otpRedisService).deleteOtp("service01@roms.vn");
        verify(refreshTokenService).revokeAllUserSessions(1L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F005-02) - Max OTP attempts exceeded throws OTP_MAX_ATTEMPTS_EXCEEDED")
    void resetPassword_MaxAttempts_Throws() {
        when(otpRedisService.isMaxAttemptsReached("service01@roms.vn")).thenReturn(true);
        assertThatThrownBy(() -> authService.resetPassword(
                ResetPasswordRequest.builder().email("service01@roms.vn").otp("123456").newPassword("newPass").build()))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("OTP_MAX_ATTEMPTS_EXCEEDED");
    }

    @Test
    @DisplayName("UTCID03 (TC-F005-03) - Wrong OTP increments attempts and throws INVALID_OTP")
    void resetPassword_WrongOtp_Throws() {
        when(otpRedisService.isMaxAttemptsReached("service01@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("service01@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));
        when(otpRedisService.incrementAttempts("service01@roms.vn")).thenReturn(1);
        when(otpRedisService.getMaxAttempts()).thenReturn(5);

        assertThatThrownBy(() -> authService.resetPassword(
                ResetPasswordRequest.builder().email("service01@roms.vn").otp("999999").newPassword("newPass").build()))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("INVALID_OTP");
    }

    @Test
    @DisplayName("UTCID04 (TC-F005-04) - User missing in DB throws ResourceNotFoundException")
    void resetPassword_UserMissing_ThrowsNotFound() {
        when(otpRedisService.isMaxAttemptsReached("service01@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("service01@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));
        when(userRepository.findByEmail("service01@roms.vn")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.resetPassword(
                ResetPasswordRequest.builder().email("service01@roms.vn").otp("123456").newPassword("newPass").build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID05 (TC-F005-05) - Inactive user throws ACCOUNT_INACTIVE without updating password")
    void resetPassword_InactiveUser_Throws() {
        User user = activeUser(1L, UserRole.OWNER); user.setIsActive(false);
        when(otpRedisService.isMaxAttemptsReached("service01@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("service01@roms.vn")).thenReturn(Optional.of(TokenHashUtil.sha256("123456")));
        when(userRepository.findByEmail("service01@roms.vn")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.resetPassword(
                ResetPasswordRequest.builder().email("service01@roms.vn").otp("123456").newPassword("newPass").build()))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("ACCOUNT_INACTIVE");
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTCID06 (TC-F005-06) - Missing or expired OTP throws OTP_EXPIRED_OR_INVALID")
    void resetPassword_ExpiredOtp_Throws() {
        when(otpRedisService.isMaxAttemptsReached("service01@roms.vn")).thenReturn(false);
        when(otpRedisService.getOtpHash("service01@roms.vn")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.resetPassword(
                ResetPasswordRequest.builder().email("service01@roms.vn").otp("123456").newPassword("newPass").build()))
                .isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("OTP_EXPIRED_OR_INVALID");
    }
}
