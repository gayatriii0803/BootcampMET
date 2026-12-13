-- Phase 4 Production Features Migration (MySQL 8.0)

CREATE TABLE IF NOT EXISTS provider_service_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    provider_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(255),
    duration_minutes INT NOT NULL DEFAULT 15,
    price DECIMAL(10, 2) NOT NULL DEFAULT 500.00,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_psi_provider FOREIGN KEY (provider_id) REFERENCES providers(id) ON DELETE CASCADE,
    INDEX idx_psi_provider (provider_id, is_active)
);

CREATE TABLE IF NOT EXISTS promo_coupons (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    description VARCHAR(200),
    discount_percent INT NOT NULL DEFAULT 10,
    max_discount_amount DECIMAL(10, 2),
    valid_until DATE,
    usage_limit INT,
    used_count INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL
);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_notifications_enabled BOOLEAN DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS sms_notifications_enabled BOOLEAN DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS reminders_enabled BOOLEAN DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS profile_image_url MEDIUMTEXT NULL;

ALTER TABLE providers
    ADD COLUMN IF NOT EXISTS queue_paused BOOLEAN DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS queue_pause_message VARCHAR(255) NULL;

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS service_offering_id BIGINT NULL,
    ADD COLUMN IF NOT EXISTS service_name VARCHAR(120) NULL,
    ADD COLUMN IF NOT EXISTS service_duration_minutes INT NULL,
    ADD COLUMN IF NOT EXISTS quoted_fee DECIMAL(10, 2) NULL,
    ADD COLUMN IF NOT EXISTS promo_code VARCHAR(40) NULL,
    ADD COLUMN IF NOT EXISTS discount_amount DECIMAL(10, 2) NULL,
    ADD COLUMN IF NOT EXISTS intake_notes TEXT NULL,
    ADD COLUMN IF NOT EXISTS attachment_name VARCHAR(200) NULL,
    ADD COLUMN IF NOT EXISTS attachment_content_type VARCHAR(100) NULL,
    ADD COLUMN IF NOT EXISTS attachment_data_url MEDIUMTEXT NULL,
    ADD COLUMN IF NOT EXISTS completion_notes TEXT NULL,
    ADD COLUMN IF NOT EXISTS follow_up_suggested_days INT NULL,
    ADD COLUMN IF NOT EXISTS refund_percent INT NULL,
    ADD COLUMN IF NOT EXISTS refund_amount DECIMAL(10, 2) NULL,
    ADD COLUMN IF NOT EXISTS refund_note VARCHAR(255) NULL;

ALTER TABLE platform_policies
    ADD COLUMN IF NOT EXISTS full_refund_hours_threshold INT DEFAULT 24,
    ADD COLUMN IF NOT EXISTS late_refund_percent INT DEFAULT 50;
