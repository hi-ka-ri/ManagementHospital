package ra.demo.service.token;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
@Slf4j
public class TokenBlacklistService {
    private static final String PREFIX = "jwt:blacklist:";
    private final StringRedisTemplate redisTemplate;

    public void blacklist(String token, LocalDateTime expiredAt) {
        if (token == null || token.isBlank()) return;
        Duration ttl = Duration.between(LocalDateTime.now(), expiredAt);
        if (ttl.isNegative() || ttl.isZero()) {
            ttl = Duration.ofSeconds(1);
        }
        redisTemplate.opsForValue().set(key(token), "revoked", ttl);
        log.info("[REDIS] Blacklisted access token with ttl={} seconds", ttl.toSeconds());
    }

    public boolean isBlacklisted(String token) {
        if (token == null || token.isBlank()) return false;
        Boolean exists = redisTemplate.hasKey(key(token));
        return Boolean.TRUE.equals(exists);
    }

    private String key(String token) {
        return PREFIX + token;
    }
}
