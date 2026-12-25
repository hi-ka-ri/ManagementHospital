package ra.demo.model.dto.response;

import lombok.*;
import ra.demo.model.enums.EmailDispatchStatus;
import ra.demo.model.enums.EmailNotificationType;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailNotificationLogResponse {
    private Long id;
    private String recipientEmail;
    private EmailNotificationType notificationType;
    private String subject;
    private EmailDispatchStatus status;
    private String errorMessage;
    private LocalDateTime sentAt;
}
