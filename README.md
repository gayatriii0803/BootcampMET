# QueueFlow — Smart Appointment & Queue Management System

Full-stack appointment scheduling, live queue tracking, QR digital pass check-in, and intelligent operations platform built with **React + Vite**, **Java 17 / Spring Boot 3.4**, and **MySQL 8.0**.

## Core Capabilities

- **Genuine Role-Based Authentication:** Email + BCrypt password registration and login (`CUSTOMER`, `PROVIDER`, `ADMIN`), 6-digit email/SMS password reset OTP, JWT stateless RBAC. Every user registers and signs in with their own credentials.
- **Clash-Free Calendar & Recurring Booking:** Row-level slot locking, break/holiday/leave validation, interactive month calendar, family/dependent booking profiles, In-Person & Virtual (Video) visits.
- **Live Queue & QR Digital Passes:** Real-time SSE updates, scannable QR digital passes (PNG export + OpenPDF receipts + `.ics` calendar sync), walk-in reception desk, emergency priority escalation, and peer provider queue transfers.
- **Smart Operations & Analytics:** Predictive wait-time intervals, Digital Queue Twin, crowd/workload balancing, waitlist auto-reallocation, automated Email (Resend / SMTP) & SMS (TextBee / Textbelt / Twilio) notifications, Razorpay test-mode verification, loyalty points & promo coupons.

## Local Development

### 1. Backend (`backend/`)
1. Copy `backend/.env.example` to `backend/.env` and set your MySQL credentials (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) and a Base64-encoded 256+ bit `APP_JWT_SECRET`.
2. Start MySQL 8.0 and run:
   ```bash
   cd backend
   mvn spring-boot:run
   ```

### 2. Frontend (`frontend/`)
1. Copy `frontend/.env.example` to `frontend/.env.local` if overriding `VITE_API_BASE_URL` (defaults to `http://localhost:8080/api`).
2. Install dependencies and start Vite:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

## Free Cloud Deployment Architecture

- **Database:** Free MySQL 8.0-compatible database (e.g., Aiven Free MySQL or TiDB Cloud Serverless).
- **Backend:** Render Free Web Service using `backend/Dockerfile` + `render.yaml` (`GET /api/health` health check).
- **Frontend:** Vercel or Cloudflare Pages (`npm run build`, output `dist`, `VITE_API_BASE_URL=https://<your-render-service>.onrender.com/api`).

Set `CORS_ALLOWED_ORIGINS` on Render to your live frontend URL (for example `https://queueflow.vercel.app`) and optionally set `INITIAL_ADMIN_EMAIL` + `INITIAL_ADMIN_PASSWORD` in Render environment variables to bootstrap the first administrator account.
