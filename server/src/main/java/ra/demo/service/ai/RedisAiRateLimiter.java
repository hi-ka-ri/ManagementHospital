package ra.demo.service.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import ra.demo.exception.TooManyRequestsException;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class RedisAiRateLimiter implements AiRateLimiter {

    private static final String KEY_PREFIX = "ai:ratelimit:user:";
    private static final int MAX_LOCAL_ENTRIES_BEFORE_PRUNE = 1000;

    private final StringRedisTemplate redisTemplate;
    private final long maxRequests;
    private final long windowSeconds;
    private final boolean failClosed;
    private final ConcurrentHashMap<Long, LocalWindow> localFallbackWindows = new ConcurrentHashMap<>();

    public RedisAiRateLimiter(
            StringRedisTemplate redisTemplate,
            @Value("${ai.rate-limit.max-requests:20}") long maxRequests,
            @Value("${ai.rate-limit.window-seconds:3600}") long windowSeconds,
            @Value("${ai.rate-limit.fail-closed:false}") boolean failClosed
    ) {
        this.redisTemplate = redisTemplate;
        this.maxRequests = maxRequests;
        this.windowSeconds = windowSeconds;
        this.failClosed = failClosed;
    }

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
            if (failClosed) {
                log.error("Redis unavailable during AI rate limit check (fail-closed enabled); rejecting request.");
                throw new TooManyRequestsException(
                        "Hệ thống kiểm soát giới hạn AI tạm thời gián đoạn. Vui lòng thử lại sau ít phút."
                );
            }
            log.warn("Redis unavailable during AI rate limit check; enforcing in-memory fallback rate limit.");
            checkAndConsumeLocally(userId);
            return;
        }

        if (currentCount != null && currentCount > maxRequests) {
            throw limitExceededException();
        }
    }

    private void checkAndConsumeLocally(Long userId) {
        long nowMillis = System.currentTimeMillis();
        long windowMillis = windowSeconds * 1000L;

        if (localFallbackWindows.size() > MAX_LOCAL_ENTRIES_BEFORE_PRUNE) {
            localFallbackWindows.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis <= nowMillis);
        }

        LocalWindow updated = localFallbackWindows.compute(userId, (id, existing) -> {
            if (existing == null || existing.expiresAtMillis <= nowMillis) {
                return new LocalWindow(1L, nowMillis + windowMillis);
            }
            return new LocalWindow(existing.count + 1L, existing.expiresAtMillis);
        });

        if (updated != null && updated.count > maxRequests) {
            throw limitExceededException();
        }
    }

    private TooManyRequestsException limitExceededException() {
        return new TooManyRequestsException(
                "Bạn đã vượt quá giới hạn " + maxRequests
                        + " lượt hỏi trợ lý AI trong mỗi giờ. Vui lòng thử lại sau."
        );
    }

    private record LocalWindow(long count, long expiresAtMillis) {
    }
}
