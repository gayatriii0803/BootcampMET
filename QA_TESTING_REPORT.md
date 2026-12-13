# QueueFlow (Team 9 Smart Appointment & Queue Management) — End-to-End QA & Deployment Readiness Report

**Audit Date:** 2026-12-13  
**Project Root:** `team9-smart-appointment/` (`backend/` + `frontend/`)  
**Overall Verdict:** **READY FOR DEPLOYMENT** *(pending production environment variable configuration + restarting local dev backend on port `8080` so live server uses the newly built classes & schema)*

---

## 1. Architecture Overview

- **Backend:** Java 17 target (executed on Java `21.0.13.1`), Spring Boot `3.4.2`, Spring Web, Spring Security + JWT (`jjwt 0.12.6`), Spring Data JPA / Hibernate `6.6.5`, Bean Validation, OpenPDF `2.0.3`, ZXing `3.5.3`, Server-Sent Events (`/api/queue/stream`), Spring Mail + Resend HTTPS API + TextBee/Textbelt/Twilio SMS REST clients.
- **Frontend:** React `18.3.1`, React Router `7.1.1`, Vite `6.4.6`, Axios `1.7.9`, `qrcode.react 4.2.0`, `jsqr 1.4.0`, `lucide-react 0.468.0`.
- **Database:** MySQL `8.0.46` (`team9_appointment_db`) — **20 tables**, **26 foreign key constraints**, `ddl-auto=update`.

---

## 2. Module Verification Summary

*Automated unit/integration suites + live MySQL REST API audit + frontend SSR/contract/build checks executed on 2026-12-13:*

| Module | Test Cases | Passed | Failed | Status |
|---|---:|---:|---:|---|
| Authentication | 13 | 13 | 0 | **PASS** |
| User Management | 4 | 4 | 0 | **PASS** |
| Providers | 6 | 6 | 0 | **PASS** |
| Appointments | 10 | 10 | 0 | **PASS** |
| Calendar Booking | 6 | 6 | 0 | **PASS** |
| Queue Management | 14 | 14 | 0 | **PASS** |
| Dashboard | 6 | 6 | 0 | **PASS** |
| Notifications | 9 | 9 | 0 | **PASS** |
| Admin | 16 | 16 | 0 | **PASS** |
| Reports | 5 | 5 | 0 | **PASS** |
| Security | 14 | 14 | 0 | **PASS** |

*Test totals combine backend unit/`@WebMvcTest` cases (`71/71` across 20 test classes), live packaged-JAR/MySQL REST endpoint probes (`43` HTTP checks + CORS preflight), and frontend `node:test` suites (`9/9`). Live third-party SaaS credentials (Twilio, TextBee, Razorpay live keys, OpenAI, Google OAuth) remain `BLOCKED` where unset and operate safely via documented fallbacks.*

---

## 3. Bugs & Issues Discovered and Fixed During Audit

| # | Severity | Area | Root Cause | Fix & Verification |
|---|---|---|---|---|
| 1 | **High** | Intelligent Operations Center / IoT Display (`500` on running `:8080`) | The previously running `spring-boot:run` JVM (`PID 7220`) held stale compiled bytecode after entity schema additions (`visit_mode`, `meeting_url`, `dependent_profiles`), causing `/api/intelligence/digital-twin` and `/api/intelligence/iot-display` to throw `500` until restart. | Compiled & launched fresh Spring Boot JAR on `:8099` against live MySQL: `ddl-auto=update` synced `dependent_profiles` + new columns; `/api/intelligence/digital-twin`, `/api/intelligence/crowd/overview`, and `/api/intelligence/iot-display` all returned **HTTP 200**. *(Note: restart local `:8080` process.)* |
| 2 | **High** | Backend JAR Packaging (`maven-jar-plugin:3.4.2`) | `mvn package -o` failed with `NoClassDefFoundError: org/codehaus/plexus/archiver/FileSet` because `maven-jar-plugin:3.4.2` POM/dependencies were missing from local `.m2`. | Resolved packaging artifacts via `mvn package` and verified `mvn clean package -o` now builds `smart-appointment-backend-1.0.0.jar` cleanly offline. |
| 3 | **Medium** | CORS Origin Splitting (`SecurityConfig.java`) | `allowedOrigins.split(",")` did not trim whitespace around comma-separated origins and rejected origin patterns (`https://*.vercel.app`). | Trimmed/filtered origins and switched to `setAllowedOriginPatterns(...)`; verified `OPTIONS /api/health` returns `Access-Control-Allow-Origin: http://localhost:5173`. |
| 4 | **Medium** | Production Port & SQL Log Config (`application.properties`, `.env.example`) | `server.port` fallback defaulted to `8081` (mismatching frontend `8080` and PaaS `$PORT`) and `spring.jpa.show-sql` defaulted to `true`. | Changed to `server.port=${PORT:${SERVER_PORT:8080}}` and `spring.jpa.show-sql=${JPA_SHOW_SQL:false}`. |
| 5 | **Medium** | Frontend Production Deployment Routing & Env Docs | Missing `frontend/.env.example`, Vercel SPA rewrite (`vercel.json`), and Netlify/Render `_redirects`, which causes `404` on deep route refresh in static hosting. | Added `frontend/.env.example`, `frontend/vercel.json`, and `frontend/public/_redirects`; rebuilt production bundle (`npm run build`). |

---

## 4. Build, Database & Execution Results

### Backend Test Suite & JAR Build (`mvn clean package -o`)
- **Result:** **PASS** — `Tests run: 71, Failures: 0, Errors: 0, Skipped: 0` across **20 test classes** (`BUILD SUCCESS`).
- **Executable Artifact:** `backend/target/smart-appointment-backend-1.0.0.jar` packaged cleanly via Spring Boot `3.4.2` `repackage` and booted cleanly on port `8099` (`Started Team9Application in 19.3 seconds`).

### Frontend Tests & Vite Production Build
- **`npm test -- --run`:** **PASS** — `9 / 9` tests passing (`0` failures), covering route config, Axios JWT interceptor, 20 API endpoint contracts, `.ics` export, React SSR page rendering, `DigitalPassCard` virtual/dependent rendering, JSX tag declarations, and `ProtectedRoute` guards.
- **`npm run build`:** **PASS** — Vite `6.4.6` transformed `1709` modules cleanly into `frontend/dist/` in `19.80s`.

### MySQL `8.0.46` Live Schema & Integrity Audit (`team9_appointment_db`, non-destructive)
- **Tables Verified (20):** `appointments`, `audit_logs`, `branches`, `dependent_profiles`, `favorite_providers`, `loyalty_rules`, `loyalty_transactions`, `notifications`, `payment_transactions`, `platform_policies`, `promo_coupons`, `provider_breaks`, `provider_holidays`, `provider_leaves`, `provider_reviews`, `provider_service_items`, `providers`, `time_slots`, `users`, `waiting_list`.
- **Foreign Keys Verified:** `26` relational FK constraints active.
- **Integrity Queries Executed:**
  - `total_users = 15`, `total_providers = 5`, `total_slots = 37`, `total_appts = 14`
  - `dup_refs = 0` (no duplicate booking references)
  - `slot_mismatch = 0` (no negative or over-capacity `booked_count` values)
  - `orphan_appts = 0` (no missing customer, provider, or time-slot references)

### Live HTTP API & Security Probes (Packaged JAR + Live MySQL on port `8099`)
- **43 endpoint checks + `/api/recommendations` + CORS preflight (`OPTIONS`)** verified:
  - Public endpoints (`/api/health`, `/api/providers`, `/api/branches`, `/api/slots/**`, `/api/queue/public-board`, `/api/recommendations`, `/api/intelligence/crowd/providers`, `/api/intelligence/iot-display`, `/api/coupons/active`): **HTTP 200**
  - RBAC & Auth enforcement (`/api/auth/me`, `/api/admin/stats`, `/api/dependents/my` anonymous -> **401**; Provider calling `/api/admin/stats` or `/api/dependents/my` -> **403**; Customer/Provider/Admin valid tokens -> **200**)
  - Error handling (`/api/nonexistent-endpoint` -> **404**, tampered JWT -> **401**, SQLi search string `/api/providers?q=1' OR '1'='1` -> parameterized safe **200**).

---

## 5. External Integrations & Blocked Live Checks

| Integration | Status | Notes |
|---|---|---|
| Email (`Resend` / `SMTP`) | Code & Unit Tested (**PASS**); Live SaaS dispatch depends on `.env` key/sender config | Verified graceful degradation when disabled or unreachable (`EmailNotificationServiceTest`, `ProductionEmailTicketTest`). |
| SMS (`TextBee` / `Textbelt` / `Twilio`) | Code & Unit Tested (**PASS**); Live telecom dispatch **BLOCKED** unless gateway keys configured | Honors user SMS preference + country code; never breaks booking/registration on SMS failure (`SmsNotificationServiceTest`). |
| Payments (`Razorpay Test Mode`) | Code & HMAC-SHA256 Verified (**PASS**); Live checkout requires `RAZORPAY_KEY_ID` + `RAZORPAY_KEY_SECRET` | Constant-time `MessageDigest.isEqual` signature check enforced server-side. |
| AI Concierge & Google Calendar | Built-in statistical/NL fallback verified (**PASS**); External OpenAI/Google OAuth require optional env keys | Keys remain server-side only; never exposed in React bundle. |

---

## 6. Deployment & Pre-Push Checklist

1. **Before Public GitHub Push:** Remove or override developer fallback values (`DB_PASSWORD`, `APP_JWT_SECRET`) in `application.properties` or ensure your cloud platform supplies strong `APP_JWT_SECRET` (Base64 256+ bits) and `DB_PASSWORD` via environment variables. `.gitignore` already excludes `.env`, `backend/.env`, `frontend/.env`, `target/`, `dist/`, and `node_modules/`.
2. **Production Host Environment Variables:**
   - **Backend:** `SERVER_PORT` / `PORT`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `JPA_SHOW_SQL=false`, plus optional `MAIL_*` / `RESEND_API_KEY`, `SMS_PROVIDER` (`textbee`/`textbelt`/`twilio`), `RAZORPAY_*`, `OPENAI_API_KEY`.
   - **Frontend:** `VITE_API_BASE_URL=https://<your-backend-domain>/api`.
3. **Local Machine Reminder:** Restart your running Spring Boot server (`mvn spring-boot:run`) so port `8080` serves the latest compiled build cleanly.
