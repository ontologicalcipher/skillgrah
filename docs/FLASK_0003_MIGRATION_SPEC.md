# SKILLGRAH Flask Backend Integration & Migration Blueprint (`0003`)

This Android app treats the existing **SKILLGRAH Flask + SQLite** repository (`skillgrah/`) as the **single authoritative backend**. Because this workspace compiles only the Android APK, apply these backward-compatible changes inside the separate Python Flask repository.

## 1. Existing Endpoints Preserved Verbatim
- `GET /healthz`
- `GET /api/categories`
- `GET /api/skills`
- `GET /api/skills/<slug>`
- `GET /api/trainers` *(update query to emit only active approved `(skill_id, level)` grants)*
- `POST /api/enquiries`
- `POST /api/enquiries/<ref>/status`
- `POST /api/trainer-applications`
- `POST /api/contact`

## 2. Proposed Alembic Migration `0003_android_auth_grants_and_bookings`
- **`api_tokens`**: `id`, `user_id` FK `users`, `token_hash` UNIQUE (SHA-256 of opaque random token), `session_version`, `expires_at`, `revoked_at`, `created_at`.
- **`users` additions**: `display_name TEXT`, `email_verified INTEGER DEFAULT 0`, `is_minor INTEGER DEFAULT 0`. Retain `CHECK(role IN ('learner','trainer','admin'))`.
- **`mentor_subject_grants`**: `id`, `mentor_user_id` FK `users`, `skill_id` FK `skills`, `level` CHECK(`Beginner`/`Intermediate`/`Advanced`), `status` CHECK(`pending`/`under_review`/`interview_scheduled`/`approved`/`rejected`/`suspended`/`revoked`), `rationale TEXT`, `granted_by` FK `users`, `updated_at`, `UNIQUE(mentor_user_id, skill_id, level)`.
- **`interviews`**: `id`, `application_id` FK, `scheduled_at_utc`, `interviewer_id` FK `users`, `practical_competence` (1..5), `subject_understanding` (1..5), `communication` (1..5), `teaching_ability` (1..5), `safety_and_suitability` (1..5), `evidence_summary`, `outcome`, `rationale`, `created_at`.
- **`audit_logs`** (append-only): `id`, `actor_user_id`, `action`, `target_type`, `target_id`, `old_state`, `new_state`, `reason`, `created_at`.
- **`guardian_consents`**: `id`, `minor_user_id` FK `users`, `guardian_name`, `guardian_contact`, `consent_scope`, `verified_by`, `created_at`.
- **`safety_reports`**: `id`, `reporter_user_id`, `category`, `target_type`, `target_label`, `description`, `status`, `resolution_note`, `created_at`.
- **`bookings` + `booking_status_history`**: enforce active `mentor_subject_grants` match on `(mentor_user_id, skill_id, level)` before accepting availability or booking creation; default `payment_mode='demo'`.
- **`notifications` & `saved_mentors`**.

## 3. Environment Variables (`.env.example` for Flask Repo)
```env
SECRET_KEY=replace-with-48-char-random-secret
DATABASE=instance/skillgrah.db
SESSION_COOKIE_SECURE=true
SESSION_LIFETIME_HOURS=8
RATE_PER_MIN=10
REDIS_URL=
TRUSTED_PROXY_COUNT=0
SITE_URL=https://skillgrah.example
```

## 4. Security Notes
- Enforce `role='admin'` strictly on the server for all `/api/v1/admin/*` endpoints.
- Reject `role='admin'` in `POST /api/v1/auth/register`.
- Enforce exact `(skill_id, level)` `approved` grant check on server before accepting `/api/v1/mentor/availability` or `/api/v1/bookings`.
- Never expose minor users' email, phone, or exact location in public endpoints.
- Do not add card/CVV fields while `payment_mode='demo'`.
