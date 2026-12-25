-- V4: Phase 2 - EMR Allergies & Chronic Conditions, Structured Lab Results (F09),
--     and Electronic Prescription Verification Code for QR PDF (F10)

-- 1. Patient allergies & chronic conditions (foundation for EMR summary & chronic medication reminders)
ALTER TABLE patient_profiles ADD COLUMN allergies VARCHAR(1500) NULL;
ALTER TABLE patient_profiles ADD COLUMN chronic_conditions VARCHAR(1500) NULL;

-- 2. Unique electronic prescription verification code on medical_record
ALTER TABLE medical_record ADD COLUMN prescription_code VARCHAR(40) NULL;
ALTER TABLE medical_record ADD CONSTRAINT uk_medical_record_prescription_code UNIQUE (prescription_code);

-- 3. Structured lab & diagnostic test results attached to a medical record
CREATE TABLE lab_results (
    id BIGINT NOT NULL AUTO_INCREMENT,
    medical_record_id BIGINT NOT NULL,
    test_name VARCHAR(255) NOT NULL,
    result_value VARCHAR(255) NOT NULL,
    unit VARCHAR(50) NULL,
    reference_range VARCHAR(100) NULL,
    abnormal BIT(1) NOT NULL DEFAULT 0,
    note VARCHAR(1000) NULL,
    attachment_url VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_lab_results_medical_record FOREIGN KEY (medical_record_id) REFERENCES medical_record (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_lab_results_record ON lab_results (medical_record_id);
