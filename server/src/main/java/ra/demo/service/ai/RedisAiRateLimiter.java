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

    private static final String USER_KEY_PREFIX = "ai:ratelimit:user:";
    private static final String GUEST_KEY_PREFIX = "ai:ratelimit:guest:";
    private static final int MAX_LOCAL_ENTRIES_BEFORE_PRUNE = 1000;

    private final StringRedisTemplate redisTemplate;
    private final long maxRequests;
    private final long windowSeconds;
    private final boolean failClosed;
    private final long guestMaxRequests;
    private final ConcurrentHashMap<String, LocalWindow> localFallbackWindows = new ConcurrentHashMap<>();

    public RedisAiRateLimiter(
            StringRedisTemplate redisTemplate,
            @Value("${ai.rate-limit.max-requests:20}") long maxRequests,
            @Value("${ai.rate-limit.window-seconds:3600}") long windowSeconds,
            @Value("${ai.rate-limit.fail-closed:false}") boolean failClosed
    ) {
        this(redisTemplate, maxRequests, windowSeconds, failClosed, maxRequests);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RedisAiRateLimiter(
            StringRedisTemplate redisTemplate,
            @Value("${ai.rate-limit.max-requests:20}") long maxRequests,
            @Value("${ai.rate-limit.window-seconds:3600}") long windowSeconds,
            @Value("${ai.rate-limit.fail-closed:false}") boolean failClosed,
            @Value("${ai.rate-limit.guest-max-requests:10}") long guestMaxRequests
    ) {
        this.redisTemplate = redisTemplate;
        this.maxRequests = maxRequests;
        this.windowSeconds = windowSeconds;
        this.failClosed = failClosed;
        this.guestMaxRequests = guestMaxRequests;
    }

    @Override
    public void checkAndConsume(Long userId) {
        if (userId == null) {
            return;
        }
        consume(USER_KEY_PREFIX + userId, maxRequests);
    }

    @Override
    public void checkAndConsumeGuest(String clientKey) {
        String safeKey = (clientKey == null || clientKey.isBlank()) ? "unknown" : clientKey.trim();
        consume(GUEST_KEY_PREFIX + safeKey, guestMaxRequests);
    }

    private void consume(String key, long limit) {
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
            checkAndConsumeLocally(key, limit);
            return;
        }

        if (currentCount != null && currentCount > limit) {
            throw limitExceededException(limit);
        }
    }

    private void checkAndConsumeLocally(String key, long limit) {
        long nowMillis = System.currentTimeMillis();
        long windowMillis = windowSeconds * 1000L;

        if (localFallbackWindows.size() > MAX_LOCAL_ENTRIES_BEFORE_PRUNE) {
            localFallbackWindows.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis <= nowMillis);
        }

        LocalWindow updated = localFallbackWindows.compute(key, (k, existing) -> {
            if (existing == null || existing.expiresAtMillis <= nowMillis) {
                return new LocalWindow(1L, nowMillis + windowMillis);
            }
            return new LocalWindow(existing.count + 1L, existing.expiresAtMillis);
        });

        if (updated != null && updated.count > limit) {
            throw limitExceededException(limit);
        }
    }

    private TooManyRequestsException limitExceededException(long limit) {
        return new TooManyRequestsException(
                "Bạn đã vượt quá giới hạn " + limit
                        + " lượt hỏi trợ lý AI trong mỗi giờ. Vui lòng thử lại sau."
        );
    }

    private record LocalWindow(long count, long expiresAtMillis) {
    }
}
