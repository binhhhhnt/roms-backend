package com.roms.unit;

import com.roms.service.impl.OtpRedisServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpRedisServiceImplUnitTest {

    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    private OtpRedisServiceImpl otpRedis;

    @BeforeEach
    void setUp() {
        otpRedis = new OtpRedisServiceImpl(stringRedisTemplate, 300L, 5);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("UTCID01 (TC-F008-01) - First attempt aligns TTL to remaining hashKey TTL")
    void incrementAttempts_FirstAttempt_SetsRemainingTtl() {
        when(valueOperations.increment("otp:a@b.com:attempts")).thenReturn(1L);
        when(stringRedisTemplate.getExpire("otp:a@b.com:hash", TimeUnit.SECONDS)).thenReturn(180L);

        int count = otpRedis.incrementAttempts("a@b.com");

        assertThat(count).isEqualTo(1);
        verify(stringRedisTemplate).expire("otp:a@b.com:attempts", Duration.ofSeconds(180L));
    }

    @Test
    @DisplayName("UTCID02 (TC-F008-02) - Subsequent attempt does not reset TTL")
    void incrementAttempts_SubsequentAttempt_DoesNotResetTtl() {
        when(valueOperations.increment("otp:a@b.com:attempts")).thenReturn(2L);

        int count = otpRedis.incrementAttempts("a@b.com");

        assertThat(count).isEqualTo(2);
        verify(stringRedisTemplate, never()).expire(anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("UTCID03 (TC-F008-03) - Remaining TTL <= 0 falls back to defaultTtlSeconds")
    void incrementAttempts_NonPositiveTtl_FallsBackToDefault() {
        when(valueOperations.increment("otp:a@b.com:attempts")).thenReturn(1L);
        when(stringRedisTemplate.getExpire("otp:a@b.com:hash", TimeUnit.SECONDS)).thenReturn(-1L);

        int count = otpRedis.incrementAttempts("a@b.com");

        assertThat(count).isEqualTo(1);
        verify(stringRedisTemplate).expire("otp:a@b.com:attempts", Duration.ofSeconds(300L));
    }

    @Test
    @DisplayName("UTCID04 (TC-F008-04) - Null increment result defaults to 1 and sets TTL")
    void incrementAttempts_NullIncrement_DefaultsTo1() {
        when(valueOperations.increment("otp:a@b.com:attempts")).thenReturn(null);
        when(stringRedisTemplate.getExpire("otp:a@b.com:hash", TimeUnit.SECONDS)).thenReturn(120L);

        int count = otpRedis.incrementAttempts("a@b.com");

        assertThat(count).isEqualTo(1);
        verify(stringRedisTemplate).expire("otp:a@b.com:attempts", Duration.ofSeconds(120L));
    }
}
