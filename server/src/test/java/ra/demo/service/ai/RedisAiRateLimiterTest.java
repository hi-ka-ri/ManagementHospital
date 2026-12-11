package ra.demo.service.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import ra.demo.exception.TooManyRequestsException;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RedisAiRateLimiterTest {

    @Mock StringRedisTemplate redisTemplate;
    @Mock ValueOperations<String, String> valueOperations;

    @Test
    void checkAndConsume_shouldAllowWithinLimitAndSetTtlOnFirstCall() {
        RedisAiRateLimiter limiter = new RedisAiRateLimiter(redisTemplate, 2, 3600, false);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("ai:ratelimit:user:10")).thenReturn(1L, 2L, 3L);

        assertDoesNotThrow(() -> limiter.checkAndConsume(10L));
        assertDoesNotThrow(() -> limiter.checkAndConsume(10L));
        assertThrows(TooManyRequestsException.class, () -> limiter.checkAndConsume(10L));

        verify(redisTemplate, times(1)).expire("ai:ratelimit:user:10", Duration.ofSeconds(3600));
    }

    @Test
    void checkAndConsume_shouldEnforceLocalFallbackLimit_whenRedisIsDown() {
        RedisAiRateLimiter limiter = new RedisAiRateLimiter(redisTemplate, 2, 3600, false);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenThrow(new QueryTimeoutException("Redis down"));

        // Must NOT fail open with unlimited requests; local fallback enforces exact limit of 2
        assertDoesNotThrow(() -> limiter.checkAndConsume(99L));
        assertDoesNotThrow(() -> limiter.checkAndConsume(99L));
        assertThrows(TooManyRequestsException.class, () -> limiter.checkAndConsume(99L));
    }

    @Test
    void checkAndConsume_shouldRejectImmediately_whenRedisIsDownAndFailClosedEnabled() {
        RedisAiRateLimiter limiter = new RedisAiRateLimiter(redisTemplate, 20, 3600, true);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenThrow(new QueryTimeoutException("Redis down"));

        assertThrows(TooManyRequestsException.class, () -> limiter.checkAndConsume(99L));
    }
}
