package com.roms.unit;

import com.roms.entity.RefreshToken;
import com.roms.exception.UnauthorizedException;
import com.roms.repository.RefreshTokenRepository;
import com.roms.security.TokenHashUtil;
import com.roms.service.impl.RefreshTokenServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceImplUnitTest {

    @Mock private RefreshTokenRepository refreshTokenRepository;
    private RefreshTokenServiceImpl refreshService;

    @BeforeEach
    void setUp() {
        refreshService = new RefreshTokenServiceImpl(refreshTokenRepository);
    }

    @Test
    @DisplayName("UTCID01 (TC-F009-01) - Valid unrevoked unexpired session updates tokenHash and expiresAt")
    void rotateSession_Valid_UpdatesHashAndExpiry() {
        RefreshToken session = new RefreshToken();
        session.setId(1L); session.setExpiresAt(LocalDateTime.now().plusDays(1));
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(1L)).thenReturn(Optional.of(session));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        RefreshToken rotated = refreshService.rotateSession(1L, "new-raw", 7);

        assertThat(rotated.getTokenHash()).isEqualTo(TokenHashUtil.sha256("new-raw"));
        assertThat(rotated.getExpiresAt()).isAfter(LocalDateTime.now().plusDays(6));
    }

    @Test
    @DisplayName("UTCID02 (TC-F009-02) - Missing or revoked session throws UnauthorizedException")
    void rotateSession_NotFound_ThrowsUnauthorized() {
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> refreshService.rotateSession(99L, "raw", 7))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("UTCID03 (TC-F009-03) - Expired session sets revokedAt, saves, and throws UnauthorizedException")
    void rotateSession_Expired_RevokesAndThrows() {
        RefreshToken session = new RefreshToken();
        session.setId(1L); session.setExpiresAt(LocalDateTime.now().minusSeconds(5));
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(1L)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> refreshService.rotateSession(1L, "raw", 7))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Session has expired");
        assertThat(session.getRevokedAt()).isNotNull();
        verify(refreshTokenRepository).save(session);
    }

    @Test
    @DisplayName("UTCID04 (TC-F009-04) - Boundary: expiresAt slightly after/equal now (NEED CONFIRMATION)")
    void rotateSession_BoundaryNotBeforeNow_Succeeds() {
        RefreshToken session = new RefreshToken();
        session.setId(1L); session.setExpiresAt(LocalDateTime.now().plusSeconds(5));
        when(refreshTokenRepository.findByIdAndRevokedAtIsNull(1L)).thenReturn(Optional.of(session));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        RefreshToken rotated = refreshService.rotateSession(1L, "raw", 7);

        assertThat(rotated.getTokenHash()).isEqualTo(TokenHashUtil.sha256("raw"));
    }
}
