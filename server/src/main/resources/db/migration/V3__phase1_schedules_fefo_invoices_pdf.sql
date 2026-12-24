-- V3: Phase 1 - Doctor Schedules & Leaves (F05), Batch/FEFO Medicine Inventory (F08),
--     Medicine Invoices + VNPay/MoMo HMAC Gateway + PDF Support (F06)

-- =========================================================
-- 1. F05: Doctor weekly shifts & leave dates
-- =========================================================
CREATE TABLE doctor_schedules (
    id BIGINT NOT NULL AUTO_INCREMENT,
    doctor_id BIGINT NOT NULL,
    day_of_week INT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    active BIT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    CONSTRAINT fk_doctor_schedules_doctor FOREIGN KEY (doctor_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_doctor_schedules_doctor_day ON doctor_schedules (doctor_id, day_of_week);

CREATE TABLE doctor_leaves (
    id BIGINT NOT NULL AUTO_INCREMENT,
    doctor_id BIGINT NOT NULL,
    leave_date DATE NOT NULL,
    start_time TIME NULL,
    end_time TIME NULL,
    reason VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_doctor_leaves_doctor FOREIGN KEY (doctor_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_doctor_leaves_doctor_date ON doctor_leaves (doctor_id, leave_date);

-- =========================================================
-- 2. F08: Suppliers, Medicine Batches (NSX/HSD/FEFO), Stock Transactions
-- =========================================================
ALTER TABLE medicines ADD COLUMN min_stock INT NOT NULL DEFAULT 20;

CREATE TABLE suppliers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(30) NULL,
    email VARCHAR(255) NULL,
    address VARCHAR(500) NULL,
    active BIT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_suppliers_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE medicine_batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    medicine_id BIGINT NOT NULL,
    supplier_id BIGINT NULL,
    batch_number VARCHAR(100) NOT NULL,
    manufacture_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    quantity_initial INT NOT NULL,
    quantity_remaining INT NOT NULL,
    unit_cost DOUBLE NOT NULL,
    status ENUM('ACTIVE', 'EXPIRED', 'DEPLETED', 'DISPOSED') NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_medicine_batch_number UNIQUE (medicine_id, batch_number),
    CONSTRAINT fk_medicine_batches_medicine FOREIGN KEY (medicine_id) REFERENCES medicines (id),
    CONSTRAINT fk_medicine_batches_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_medicine_batches_fefo ON medicine_batches (medicine_id, status, expiry_date);

CREATE TABLE stock_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    medicine_id BIGINT NOT NULL,
    batch_id BIGINT NULL,
    transaction_type ENUM('IMPORT', 'EXPORT_PRESCRIPTION', 'RETURN_PRESCRIPTION', 'DISPOSE', 'ADJUST') NOT NULL,
    quantity INT NOT NULL,
    reference_type VARCHAR(50) NULL,
    reference_id BIGINT NULL,
    note VARCHAR(500) NULL,
    performed_by VARCHAR(100) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_stock_tx_medicine FOREIGN KEY (medicine_id) REFERENCES medicines (id),
    CONSTRAINT fk_stock_tx_batch FOREIGN KEY (batch_id) REFERENCES medicine_batches (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_stock_tx_medicine_created ON stock_transactions (medicine_id, created_at);

-- =========================================================
-- 3. F06: Medicine Invoices + VNPay/MoMo HMAC Gateway metadata
-- =========================================================
CREATE INDEX idx_invoices_appointment ON invoices (appointment_id);
ALTER TABLE invoices DROP CONSTRAINT uk_invoices_appointment;

ALTER TABLE invoices ADD COLUMN invoice_type ENUM('CONSULTATION', 'MEDICINE', 'COMBINED') NOT NULL DEFAULT 'CONSULTATION';
ALTER TABLE invoices ADD COLUMN medical_record_id BIGINT NULL;
ALTER TABLE invoices ADD COLUMN consultation_fee DOUBLE NOT NULL DEFAULT 0;
ALTER TABLE invoices ADD COLUMN medicine_fee DOUBLE NOT NULL DEFAULT 0;
ALTER TABLE invoices ADD COLUMN payment_gateway ENUM('VIETQR', 'VNPAY', 'MOMO', 'CASH') NULL;
ALTER TABLE invoices ADD COLUMN gateway_txn_ref VARCHAR(120) NULL;

UPDATE invoices SET consultation_fee = amount WHERE invoice_type = 'CONSULTATION' AND consultation_fee = 0;

ALTER TABLE invoices ADD CONSTRAINT uk_invoices_appointment_type UNIQUE (appointment_id, invoice_type);
ALTER TABLE invoices ADD CONSTRAINT fk_invoices_medical_record FOREIGN KEY (medical_record_id) REFERENCES medical_record (id);
