-- ============================================================================
-- TEAM 9 SMART APPOINTMENT & QUEUE MANAGEMENT SYSTEM — PHASE 1 MIGRATION
-- Waitlist Timed Offers, Provider Leaves, Notification Leave Alert & Audit Logs
-- Safe incremental migration alongside Hibernate ddl-auto=update
-- ============================================================================

ALTER TABLE waiting_list
    ADD COLUMN IF NOT EXISTS offered_slot_id BIGINT NULL,
    ADD COLUMN IF NOT EXISTS offered_at DATETIME(6) NULL,
    ADD COLUMN IF NOT EXISTS offer_expires_at DATETIME(6) NULL,
    ADD CONSTRAINT fk_waitlist_offered_slot FOREIGN KEY (offered_slot_id) REFERENCES time_slots(id) ON DELETE SET NULL;

ALTER TABLE notifications
    MODIFY COLUMN type ENUM('BOOKING','CANCELLATION','REMINDER','WAITLIST','QUEUE_UPDATE','LEAVE_ALERT') NOT NULL;

CREATE TABLE IF NOT EXISTS provider_leaves (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    provider_id BIGINT NOT NULL,
    leave_type ENUM('PLANNED_LEAVE','EMERGENCY') NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    start_time TIME NULL,
    end_time TIME NULL,
    reason VARCHAR(255) NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_provider_leaves_prov_dates (provider_id, active, start_date, end_date),
    CONSTRAINT fk_provider_leaves_provider FOREIGN KEY (provider_id) REFERENCES providers(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    actor_user_id BIGINT NULL,
    actor_email VARCHAR(150) NULL,
    actor_role VARCHAR(30) NULL,
    action_type VARCHAR(60) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id BIGINT NULL,
    record_reference VARCHAR(80) NULL,
    details VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_audit_created (created_at),
    INDEX idx_audit_actor (actor_user_id, created_at),
    INDEX idx_audit_action (action_type, created_at)
);
