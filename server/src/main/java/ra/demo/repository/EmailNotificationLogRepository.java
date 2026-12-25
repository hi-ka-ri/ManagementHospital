package ra.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ra.demo.model.entity.EmailNotificationLog;

import java.util.List;

public interface EmailNotificationLogRepository extends JpaRepository<EmailNotificationLog, Long> {
    boolean existsByDedupKey(String dedupKey);

    List<EmailNotificationLog> findTop50ByRecipientUserIdOrderBySentAtDesc(Long userId);

    List<EmailNotificationLog> findTop100ByOrderBySentAtDesc();
}
