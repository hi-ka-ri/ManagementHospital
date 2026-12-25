-- V5: Phase 3 - Automated Chronic Medication Reminders, Email Dispatch Deduplication Logs (F11),
--     and Persistent In-App Real-Time SSE Notifications (F12)

CREATE TABLE medication_reminders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    patient_id BIGINT NOT NULL,
    medical_record_id BIGINT NULL,
    medicine_name VARCHAR(255) NOT NULL,
    dosage_instruction VARCHAR(500) NOT NULL,
    reminder_times VARCHAR(100) NOT NULL,
    chronic BIT(1) NOT NULL DEFAULT 1,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    active BIT(1) NOT NULL DEFAULT 1,
    created_by VARCHAR(100) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_med_reminders_patient FOREIGN KEY (patient_id) REFERENCES users (id),
    CONSTRAINT fk_med_reminders_record FOREIGN KEY (medical_record_id) REFERENCES medical_record (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_med_reminders_patient_active ON medication_reminders (patient_id, active);

CREATE TABLE email_notification_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    dedup_key VARCHAR(180) NOT NULL,
    recipient_user_id BIGINT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    notification_type ENUM(
        'APPOINTMENT_REMINDER_24H',
        'FOLLOW_UP_REMINDER_24H',
        'MEDICATION_REMINDER',
        'MEDICAL_RECORD_SUMMARY',
        'APPOINTMENT_STATUS'
    ) NOT NULL,
    subject VARCHAR(300) NOT NULL,
    status ENUM('SENT', 'FAILED', 'SKIPPED') NOT NULL,
    error_message VARCHAR(500) NULL,
    sent_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_email_notif_dedup_key UNIQUE (dedup_key),
    CONSTRAINT fk_email_notif_user FOREIGN KEY (recipient_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_email_notif_user_sent ON email_notification_logs (recipient_user_id, sent_at);

CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    type ENUM(
        'APPOINTMENT_CONFIRMED',
        'APPOINTMENT_APPROVED',
        'APPOINTMENT_REJECTED',
        'APPOINTMENT_CANCELLED',
        'MEDICAL_RECORD_READY',
        'MEDICATION_REMINDER',
        'MEDICINE_INVOICE_READY',
        'SYSTEM'
    ) NOT NULL,
    title VARCHAR(255) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    link_url VARCHAR(255) NULL,
    is_read BIT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_notifications_user_read_created ON notifications (user_id, is_read, created_at);
