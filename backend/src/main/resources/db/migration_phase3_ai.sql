-- Phase 3 AI & Predictive Intelligence Schema Migration (Additive & Non-Destructive)
-- Optional branch geographic coordinates for Live Location-Based Arrival Assistance

ALTER TABLE branches
    ADD COLUMN IF NOT EXISTS latitude DOUBLE NULL,
    ADD COLUMN IF NOT EXISTS longitude DOUBLE NULL;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS reset_code_hash VARCHAR(255) NULL,
    ADD COLUMN IF NOT EXISTS reset_code_expires_at DATETIME(6) NULL;
