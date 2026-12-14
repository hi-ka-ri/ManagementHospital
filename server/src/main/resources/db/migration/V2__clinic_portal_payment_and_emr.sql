-- V2: Clinic Portal, Specialties, Doctor/Patient Profiles, Dual-Flow Booking & Payment Invoices,
--     Clinical Vitals & Doctor Review (no public self-registration; patient accounts provisioned only after PAID)

-- 1. Expand user roles to support Receptionist/Cashier & Pharmacist
ALTER TABLE users MODIFY COLUMN role ENUM('ADMIN', 'DOCTOR', 'PATIENT', 'RECEPTIONIST', 'PHARMACIST') NOT NULL;

-- 2. Specialties catalog (clinic room number, consultation fee, triage knowledge)
CREATE TABLE specialties (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    room_number VARCHAR(50) NOT NULL,
    description VARCHAR(1000) NULL,
    common_symptoms VARCHAR(1500) NULL,
    triage_guidance VARCHAR(1500) NULL,
    consultation_fee DOUBLE NOT NULL,
    active BIT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    CONSTRAINT uk_specialties_code UNIQUE (code),
    CONSTRAINT uk_specialties_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Doctor professional profiles
CREATE TABLE doctor_profiles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    specialty_id BIGINT NOT NULL,
    degree VARCHAR(100) NULL,
    experience_years INT NOT NULL DEFAULT 0,
    bio VARCHAR(1500) NULL,
    room_number VARCHAR(50) NULL,
    consultation_fee DOUBLE NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_doctor_profiles_user UNIQUE (user_id),
    CONSTRAINT fk_doctor_profiles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_doctor_profiles_specialty FOREIGN KEY (specialty_id) REFERENCES specialties (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_doctor_profiles_specialty ON doctor_profiles (specialty_id);

-- 4. Patient profiles (created only after invoice PAID)
CREATE TABLE patient_profiles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    patient_code VARCHAR(30) NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    phone VARCHAR(30) NOT NULL,
    cccd VARCHAR(30) NULL,
    date_of_birth DATE NULL,
    gender VARCHAR(20) NULL,
    email VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_patient_profiles_user UNIQUE (user_id),
    CONSTRAINT uk_patient_profiles_code UNIQUE (patient_code),
    CONSTRAINT fk_patient_profiles_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_patient_profiles_phone ON patient_profiles (phone);
CREATE INDEX idx_patient_profiles_cccd ON patient_profiles (cccd);

-- 5. Appointment: guest booking, dual payment flows, 15-minute payment hold
ALTER TABLE appointment MODIFY COLUMN patient_id BIGINT NULL;
ALTER TABLE appointment MODIFY COLUMN status ENUM(
    'PENDING', 'APPROVED', 'REJECTED', 'CANCELLED', 'COMPLETED',
    'PENDING_PAYMENT', 'PENDING_COUNTER', 'CONFIRMED', 'IN_EXAMINATION', 'EXPIRED_CANCELLED'
) NULL;

ALTER TABLE appointment ADD COLUMN booking_code VARCHAR(40) NULL;
ALTER TABLE appointment ADD COLUMN specialty_id BIGINT NULL;
ALTER TABLE appointment ADD COLUMN booking_type ENUM('ONLINE', 'AT_COUNTER') NULL;
ALTER TABLE appointment ADD COLUMN payment_method ENUM('QR_TRANSFER', 'CASH') NULL;
ALTER TABLE appointment ADD COLUMN payment_expires_at DATETIME(6) NULL;
ALTER TABLE appointment ADD COLUMN guest_full_name VARCHAR(255) NULL;
ALTER TABLE appointment ADD COLUMN guest_phone VARCHAR(30) NULL;
ALTER TABLE appointment ADD COLUMN guest_cccd VARCHAR(30) NULL;
ALTER TABLE appointment ADD COLUMN guest_date_of_birth DATE NULL;
ALTER TABLE appointment ADD COLUMN guest_gender VARCHAR(20) NULL;
ALTER TABLE appointment ADD COLUMN guest_email VARCHAR(255) NULL;

ALTER TABLE appointment ADD CONSTRAINT uk_appointment_booking_code UNIQUE (booking_code);
ALTER TABLE appointment ADD CONSTRAINT fk_appointment_specialty FOREIGN KEY (specialty_id) REFERENCES specialties (id);

CREATE INDEX idx_appointment_guest_phone_status ON appointment (guest_phone, status);
CREATE INDEX idx_appointment_status_expires ON appointment (status, payment_expires_at);

-- 6. Invoices (1-1 with appointment)
CREATE TABLE invoices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    invoice_code VARCHAR(40) NOT NULL,
    appointment_id BIGINT NOT NULL,
    amount DOUBLE NOT NULL,
    payment_method ENUM('QR_TRANSFER', 'CASH') NOT NULL,
    status ENUM('UNPAID', 'PAID', 'CANCELLED') NOT NULL,
    qr_payload VARCHAR(1000) NULL,
    transfer_content VARCHAR(255) NULL,
    confirmed_by BIGINT NULL,
    paid_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_invoices_code UNIQUE (invoice_code),
    CONSTRAINT uk_invoices_appointment UNIQUE (appointment_id),
    CONSTRAINT fk_invoices_appointment FOREIGN KEY (appointment_id) REFERENCES appointment (id),
    CONSTRAINT fk_invoices_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_invoices_status ON invoices (status);

-- 7. Medical record: vitals, doctor clinical review, advice & follow-up
ALTER TABLE medical_record ADD COLUMN blood_pressure VARCHAR(30) NULL;
ALTER TABLE medical_record ADD COLUMN heart_rate INT NULL;
ALTER TABLE medical_record ADD COLUMN temperature DOUBLE NULL;
ALTER TABLE medical_record ADD COLUMN spo2 INT NULL;
ALTER TABLE medical_record ADD COLUMN weight_kg DOUBLE NULL;
ALTER TABLE medical_record ADD COLUMN doctor_review VARCHAR(3000) NULL;
ALTER TABLE medical_record ADD COLUMN doctor_advice VARCHAR(2000) NULL;
ALTER TABLE medical_record ADD COLUMN follow_up_date DATE NULL;
