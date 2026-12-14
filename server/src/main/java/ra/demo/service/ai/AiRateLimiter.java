package ra.demo.service.ai;

public interface AiRateLimiter {
    /** Giới hạn theo người dùng đã đăng nhập. */
    void checkAndConsume(Long userId);

    /** Giới hạn cho khách vãng lai (khóa theo IP / client key đã chuẩn hóa). */
    void checkAndConsumeGuest(String clientKey);
}
