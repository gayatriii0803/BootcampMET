-- ============================================================================
-- TEAM 9 SMART APPOINTMENT & QUEUE MANAGEMENT SYSTEM — PHASE 4 MIGRATION
-- Multi-Branch Management, Razorpay Digital Payments, Loyalty & Rewards
-- Safe incremental migration alongside Hibernate ddl-auto=update
-- ============================================================================

CREATE TABLE IF NOT EXISTS branches (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    code VARCHAR(30) NOT NULL UNIQUE,
    address VARCHAR(255) NOT NULL,
    city VARCHAR(80) NOT NULL,
    phone VARCHAR(25) NULL,
    email VARCHAR(120) NULL,
    opening_time TIME NOT NULL DEFAULT '08:30:00',
    closing_time TIME NOT NULL DEFAULT '20:00:00',
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_branches_city (city, is_active)
);

ALTER TABLE providers
    ADD COLUMN IF NOT EXISTS branch_id BIGINT NULL,
    ADD COLUMN IF NOT EXISTS consultation_fee DECIMAL(10,2) DEFAULT 500.00,
    ADD CONSTRAINT fk_providers_branch FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE SET NULL;

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS branch_id BIGINT NULL,
    ADD COLUMN IF NOT EXISTS payment_status ENUM('UNPAID','PENDING','SUCCESS','FAILED','REFUNDED') DEFAULT 'UNPAID',
    ADD COLUMN IF NOT EXISTS paid_amount DECIMAL(10,2) NULL,
    ADD CONSTRAINT fk_appointments_branch FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE SET NULL;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS loyalty_points_balance INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS referral_code VARCHAR(24) NULL UNIQUE,
    ADD COLUMN IF NOT EXISTS referred_by_user_id BIGINT NULL;

CREATE TABLE IF NOT EXISTS payment_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    appointment_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    provider_id BIGINT NOT NULL,
    receipt_number VARCHAR(40) NOT NULL UNIQUE,
    razorpay_order_id VARCHAR(80) NULL,
    razorpay_payment_id VARCHAR(80) NULL,
    razorpay_signature VARCHAR(180) NULL,
    amount DECIMAL(10,2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status ENUM('UNPAID','PENDING','SUCCESS','FAILED','REFUNDED') NOT NULL DEFAULT 'PENDING',
    failure_reason VARCHAR(255) NULL,
    refund_reference VARCHAR(80) NULL,
    refunded_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_pay_appt (appointment_id, status),
    INDEX idx_pay_cust (customer_id, created_at),
    INDEX idx_pay_order (razorpay_order_id),
    CONSTRAINT fk_pay_appt FOREIGN KEY (appointment_id) REFERENCES appointments(id) ON DELETE CASCADE,
    CONSTRAINT fk_pay_cust FOREIGN KEY (customer_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_pay_prov FOREIGN KEY (provider_id) REFERENCES providers(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS loyalty_rules (
    id BIGINT NOT NULL PRIMARY KEY,
    points_on_completed INT NOT NULL DEFAULT 20,
    points_on_feedback INT NOT NULL DEFAULT 5,
    points_on_referral INT NOT NULL DEFAULT 25,
    redemption_cost_points INT NOT NULL DEFAULT 50,
    redemption_reward_label VARCHAR(120) NOT NULL,
    updated_at DATETIME(6) NULL
);

INSERT INTO loyalty_rules (id, points_on_completed, points_on_feedback, points_on_referral, redemption_cost_points, redemption_reward_label, updated_at)
VALUES (1, 20, 5, 25, 50, 'Priority Pass & INR 100 Consultation Credit', NOW())
ON DUPLICATE KEY UPDATE id = id;

CREATE TABLE IF NOT EXISTS loyalty_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    action_type VARCHAR(40) NOT NULL,
    points INT NOT NULL,
    reference_key VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_loyalty_user (user_id, created_at),
    CONSTRAINT fk_loyalty_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
