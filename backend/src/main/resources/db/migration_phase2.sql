-- ============================================================================
-- TEAM 9 SMART APPOINTMENT & QUEUE MANAGEMENT SYSTEM — PHASE 2 MIGRATION
-- Review Moderation, Emergency Priority Queue, User Restrictions & Policies
-- Safe incremental migration alongside Hibernate ddl-auto=update
-- ============================================================================

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS queue_priority ENUM('NORMAL','PRIORITY','EMERGENCY') NOT NULL DEFAULT 'NORMAL',
    ADD COLUMN IF NOT EXISTS priority_note VARCHAR(255) NULL;

ALTER TABLE provider_reviews
    ADD COLUMN IF NOT EXISTS visible TINYINT(1) NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS moderation_note VARCHAR(255) NULL;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS booking_restricted TINYINT(1) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS restriction_reason VARCHAR(255) NULL;

CREATE TABLE IF NOT EXISTS platform_policies (
    id BIGINT NOT NULL PRIMARY KEY,
    no_show_restriction_threshold INT NOT NULL DEFAULT 3,
    max_active_bookings_when_restricted INT NOT NULL DEFAULT 1,
    enforce_active_booking_cap TINYINT(1) NOT NULL DEFAULT 1,
    updated_at DATETIME(6) NULL
);

INSERT INTO platform_policies (id, no_show_restriction_threshold, max_active_bookings_when_restricted, enforce_active_booking_cap, updated_at)
VALUES (1, 3, 1, 1, NOW())
ON DUPLICATE KEY UPDATE id = id;
