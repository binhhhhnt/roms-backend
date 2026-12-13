package com.roms.unit;

import com.roms.enums.UserRole;
import com.roms.security.JwtProperties;
import com.roms.security.JwtTokenProvider;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderUnitTest {

    private JwtProperties jwtProperties;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret("roms-super-secret-key-at-least-32-bytes-long-12345");
        jwtProperties.setAccessTokenExpirationSeconds(900);
    }

    @Test
    @DisplayName("UTCID01 (TC-F006-01) - Valid 32+ byte secret generates and validates JWT claims")
    void jwt_ValidSecret_GeneratesAndValidates() {
        JwtTokenProvider provider = new JwtTokenProvider(jwtProperties);
        provider.init();

        String token = provider.generateAccessToken(1L, UserRole.OWNER, 10L);

        assertThat(provider.validateToken(token)).isTrue();
        assertThat(provider.getUserId(token)).isEqualTo(1L);
        assertThat(provider.getRole(token)).isEqualTo("OWNER");
        assertThat(provider.getSessionId(token)).isEqualTo(10L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F006-02) - Boundary: 31-byte secret fails init while 32-byte succeeds")
    void jwt_SecretLengthBoundary_31vs32() {
        JwtProperties shortProps = new JwtProperties();
        shortProps.setSecret("1234567890123456789012345678901");
        JwtTokenProvider shortProvider = new JwtTokenProvider(shortProps);

        JwtProperties okProps = new JwtProperties();
        okProps.setSecret("12345678901234567890123456789012");
        JwtTokenProvider okProvider = new JwtTokenProvider(okProps);

        assertThatThrownBy(shortProvider::init).isInstanceOf(IllegalStateException.class);
        okProvider.init();
        assertThat(okProvider.validateToken(okProvider.generateAccessToken(1L, "OWNER", 1L))).isTrue();
    }

    @Test
    @DisplayName("UTCID03 (TC-F006-03) - Tampered or malformed token fails validation")
    void jwt_TamperedOrMalformed_ReturnsFalseAndThrowsOnParse() {
        JwtTokenProvider provider = new JwtTokenProvider(jwtProperties);
        provider.init();

        assertThat(provider.validateToken("not.a.jwt")).isFalse();
        assertThatThrownBy(() -> provider.parseClaims("not.a.jwt")).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F006-04) - Null userId and null role produce 'null' subject (NEED CONFIRMATION)")
    void jwt_NullUserIdAndRole_ProducesNullSubject() {
        JwtTokenProvider provider = new JwtTokenProvider(jwtProperties);
        provider.init();

        String token = provider.generateAccessToken(null, (UserRole) null, 5L);

        assertThat(provider.parseClaims(token).getSubject()).isEqualTo("null");
        assertThat(provider.getRole(token)).isNull();
    }
}
