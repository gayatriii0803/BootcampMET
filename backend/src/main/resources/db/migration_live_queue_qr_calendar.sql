-- ============================================================================
-- TEAM 9 SMART APPOINTMENT & QUEUE MANAGEMENT SYSTEM
-- Incremental MySQL 8.0 Migration: Live Queue, QR Check-In, Prediction & Calendar
-- Safe to keep alongside spring.jpa.hibernate.ddl-auto=update (do NOT drop data)
-- ============================================================================

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS qr_token VARCHAR(64) NULL UNIQUE,
    ADD COLUMN IF NOT EXISTS started_at DATETIME(6) NULL,
    ADD COLUMN IF NOT EXISTS skipped_count INT NOT NULL DEFAULT 0,
    MODIFY COLUMN status ENUM('BOOKED','CHECKED_IN','WAITING','SERVING','IN_PROGRESS','COMPLETED','CANCELLED','NO_SHOW') NOT NULL;

ALTER TABLE providers
    ADD COLUMN IF NOT EXISTS working_days VARCHAR(100) NULL DEFAULT 'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY',
    ADD COLUMN IF NOT EXISTS work_start_time TIME NULL DEFAULT '09:00:00',
    ADD COLUMN IF NOT EXISTS work_end_time TIME NULL DEFAULT '18:00:00',
    ADD COLUMN IF NOT EXISTS max_daily_appointments INT NULL DEFAULT 40;

CREATE TABLE IF NOT EXISTS provider_breaks (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    provider_id BIGINT NOT NULL,
    label VARCHAR(80) NOT NULL DEFAULT 'Break',
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_provider_breaks_prov (provider_id, start_time, end_time),
    CONSTRAINT fk_provider_breaks_provider FOREIGN KEY (provider_id) REFERENCES providers(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS provider_holidays (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    provider_id BIGINT NOT NULL,
    holiday_date DATE NOT NULL,
    reason VARCHAR(160) NULL,
    created_at DATETIME(6) NOT NULL,
    UNIQUE KEY uk_provider_holiday_date (provider_id, holiday_date),
    INDEX idx_provider_holidays_prov_date (provider_id, holiday_date),
    CONSTRAINT fk_provider_holidays_provider FOREIGN KEY (provider_id) REFERENCES providers(id) ON DELETE CASCADE
);
