package ra.demo.service.ai;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import ra.demo.exception.TooManyRequestsException;

import java.time.Duration;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisAiRateLimiter implements AiRateLimiter {

    private static final String KEY_PREFIX = "ai:ratelimit:user:";

    private final StringRedisTemplate redisTemplate;

    @Value("${ai.rate-limit.max-requests:20}")
    private long maxRequests;

    @Value("${ai.rate-limit.window-seconds:3600}")
    private long windowSeconds;

    @Override
    public void checkAndConsume(Long userId) {
        if (userId == null) {
            return;
        }

        String key = KEY_PREFIX + userId;
        Long currentCount;
        try {
            currentCount = redisTemplate.opsForValue().increment(key);
            if (currentCount != null && currentCount == 1L) {
                redisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
            }
        } catch (DataAccessException ex) {
            log.warn("Redis unavailable during AI rate limit check; allowing request to proceed.");
            return;
        }

        if (currentCount != null && currentCount > maxRequests) {
            throw new TooManyRequestsException(
                    "Bạn đã vượt quá giới hạn " + maxRequests
                            + " lượt hỏi trợ lý AI trong mỗi giờ. Vui lòng thử lại sau."
            );
        }
    }
}
