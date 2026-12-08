package ra.demo.service.ai;

public interface AiRateLimiter {
    void checkAndConsume(Long userId);
}
