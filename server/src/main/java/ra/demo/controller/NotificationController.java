package ra.demo.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ra.demo.model.dto.response.ApiDataResponse;
import ra.demo.model.dto.response.EmailNotificationLogResponse;
import ra.demo.model.dto.response.NotificationResponse;
import ra.demo.service.NotificationEmailScheduler;
import ra.demo.service.NotificationService;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationEmailScheduler scheduler;

    /** Real-time SSE stream for authenticated users */
    @GetMapping(value = "/api/v1/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamNotifications(Authentication auth) {
        return notificationService.subscribeUserStream(auth.getName());
    }

    @GetMapping("/api/v1/notifications")
    public ResponseEntity<ApiDataResponse<List<NotificationResponse>>> getMyNotifications(Authentication auth) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy danh sách thông báo thành công",
                notificationService.getMyNotifications(auth.getName()),
                200
        ));
    }

    @GetMapping("/api/v1/notifications/unread-count")
    public ResponseEntity<ApiDataResponse<Map<String, Long>>> getUnreadCount(Authentication auth) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy số thông báo chưa đọc thành công",
                Map.of("unreadCount", notificationService.getUnreadCount(auth.getName())),
                200
        ));
    }

    @PutMapping("/api/v1/notifications/{id}/read")
    public ResponseEntity<ApiDataResponse<NotificationResponse>> markAsRead(
            @PathVariable Long id,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Đã đánh dấu thông báo đã đọc",
                notificationService.markAsRead(id, auth.getName()),
                200
        ));
    }

    @PutMapping("/api/v1/notifications/read-all")
    public ResponseEntity<ApiDataResponse<Void>> markAllAsRead(Authentication auth) {
        notificationService.markAllAsRead(auth.getName());
        return ResponseEntity.ok(ApiDataResponse.success("Đã đánh dấu tất cả thông báo đã đọc", null, 200));
    }

    @GetMapping("/api/v1/notifications/email-logs")
    public ResponseEntity<ApiDataResponse<List<EmailNotificationLogResponse>>> getMyEmailLogs(Authentication auth) {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy lịch sử email thông báo thành công",
                notificationService.getMyEmailLogs(auth.getName()),
                200
        ));
    }

    @GetMapping("/api/v1/admin/notifications/email-logs")
    public ResponseEntity<ApiDataResponse<List<EmailNotificationLogResponse>>> getAllEmailLogs() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Lấy toàn bộ lịch sử gửi email hệ thống thành công",
                notificationService.getAllEmailLogs(),
                200
        ));
    }

    @PostMapping("/api/v1/admin/notifications/run-jobs")
    public ResponseEntity<ApiDataResponse<Map<String, Integer>>> runScheduledJobsNow() {
        return ResponseEntity.ok(ApiDataResponse.success(
                "Đã chạy kiểm tra và gửi email nhắc lịch / nhắc uống thuốc thành công",
                scheduler.runAllJobsNow(),
                200
        ));
    }
}
