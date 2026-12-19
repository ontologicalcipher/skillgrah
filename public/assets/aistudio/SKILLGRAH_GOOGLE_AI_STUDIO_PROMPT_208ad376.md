# SKILLGRAH — Google AI Studio App Build Handoff

You are continuing an EXISTING software project. The attached `skillgrah/` directory is the current coded source snapshot. Do not treat this as a greenfield project and do not discard, replace, or casually rewrite the existing implementation.

## Mission
Build the SKILLGRAH application experience on top of the existing SKILLGRAH platform. The website and app must look and behave like one product. The official logo, brand assets, and existing visual decisions are already included in the source tree.

**Brand:** SKILLGRAH  
**Tagline:** Skills at your home.  
**Visual direction:** dark cinematic, minimalist, professional, approachable and learner/child-friendly without looking childish.  
**Palette direction:** purple, gold and navy.  
**Official assets:** `skillgrah/assets/brand/`, `skillgrah/assets/logo.svg`, `skillgrah/assets/favicon.svg`, `skillgrah/assets/site.webmanifest`, and `skillgrah/BRAND_GUIDE.md`.

## Non-negotiable brand rules
1. Use the exact existing SKILLGRAH logo and emblem from the supplied source. Do not generate, redraw, reinterpret, recolor, replace, or approximate the logo.
2. Reuse the existing brand images and app icons. Preserve their aspect ratios and transparent areas.
3. Read `skillgrah/BRAND_GUIDE.md` and inspect the current HTML/CSS before designing screens.
4. Match the established dark-cinematic direction (purple, gold, navy) and the friendly, rounded, minimal identity. Do not introduce a generic SaaS dashboard theme or an unrelated color system.
5. Keep the exact product spelling `SKILLGRAH` and tagline casing `Skills at your home.`

## First: inspect before coding
Read all of these before changing anything:
- `skillgrah/README.md`
- `skillgrah/BRAND_GUIDE.md`
- `skillgrah/IMPLEMENTATION_REPORT.md`
- `skillgrah/REPAIR_NOTES.md`
- `skillgrah/app/` routes, auth, database and schema
- `skillgrah/migrations/`
- `skillgrah/assets/app.js` and `skillgrah/assets/style.css`
- all existing tests
- `SKILLGRAH_AUDIT_2026-12-19.md`

Treat the audit as a recorded assessment, not unquestionable truth. Verify every important claim against the supplied code. Do not claim that the repository, GitHub remote, branch, deployment or external services were checked unless you actually have access and performed that check.

## Existing implementation — preserve and extend
The supplied snapshot already contains a Flask application, SQLite schema, Alembic migrations, public catalogue/search API, learner enquiry flow, contact form storage, trainer application intake, admin login/dashboard, catalogue administration, trainer application review, trainer profile/skill assignment, public trainer allowlist, SEO pages, brand assets, and Python/JavaScript tests.

Important gaps identified in the supplied audit:
- Learner and mentor account registration/login are not implemented; current login is admin-only.
- Mentor approval is not yet skill-scoped. An admin can assign a skill without a matching subject-specific evaluation.
- There is no structured interview scheduling/evaluation workflow.
- No complete learner booking, payment, learning delivery, feedback, notification or support workflow exists.
- Some brand integration is present, but the current CSS was previously found to differ from the intended dark-cinematic direction. Verify and correct this carefully using the existing brand guide and assets.
- `.env.example` is missing from the supplied snapshot.
- Migration and JavaScript test coverage needs to be run in a properly provisioned environment; do not invent passing results.

Do not present these missing features as already working. Build them incrementally and test them.

## Product principles
SKILLGRAH lets people teach based on demonstrated competence, not mandatory degrees. A person may apply without a formal qualification, but must be reviewed and approved before teaching.

Mentor approval is strictly skill-specific:
- An approval for Graphic Design does not approve Python, Mathematics, Music or any other subject.
- Each additional subject requires its own application and human evaluation.
- The preferred assessment is a manual interview, not an automated quiz as the sole approval mechanism.
- Record who evaluated the applicant, which subject was assessed, interview date, rubric, evidence, decision and rationale.
- Support suspension, revocation and re-evaluation with an auditable reason.
- Enforce the approval on the server for every listing, course, booking and teaching action.

Use the product vocabulary **mentor** in user-facing screens. Where the legacy database/code uses `trainer`, preserve compatibility and migrate carefully rather than doing a risky global rename.

## App experience to build
Create a mobile-first, responsive application/PWA experience that works on phones, tablets and desktop. It should feel like the app version of the existing SKILLGRAH website, not a separate brand.

### Learner
- Sign up, login, logout, email verification and password reset flows.
- Profile and account settings.
- Home dashboard with search, featured skills, categories and recommended approved mentors.
- Explore/search/filter skills and mentors.
- Mentor profile with only approved subjects, portfolio, experience, availability, ratings and session information.
- Saved mentors, learning dashboard, upcoming sessions, progress and history.
- Booking flow with slot selection, confirmation, cancellation/rescheduling rules and status.
- Notifications and support/reporting entry points.

### Mentor
- Mentor applicant account and profile.
- Apply separately for each skill.
- Upload portfolio/evidence using validated, size-limited file handling.
- See application and interview status.
- Interview scheduling and status updates.
- See exactly which subjects are approved, pending, rejected, suspended or revoked.
- Manage availability and bookings only for approved subjects.
- Profile, reviews, session history and earnings view (earnings can remain disabled until payment rules are configured).

### Parent/guardian and minors
- Provide guardian consent and age-appropriate controls where applicable.
- Do not expose a minor's phone number, email or precise location publicly.
- Include reporting and safety-support paths.
- Do not invent background-check, safeguarding or legal-compliance claims. Clearly mark policy decisions requiring owner/legal approval.

### Admin/reviewer
- Separate protected admin/reviewer access and server-side role checks.
- Dashboard for users, applications, subject approvals, interviews, bookings, reports and platform activity.
- Schedule interviews and record structured evaluation: practical competence, subject understanding, communication, teaching ability, safety/suitability, evidence, outcome and rationale.
- Approve/reject/suspend/revoke each subject grant independently.
- Append-only audit history for sensitive actions; never silently overwrite the decision history.
- Admins must not be self-assigned through public registration.

## Technical direction
The existing backend is Python Flask with SQLite and migration files. Preserve it as the backend and extend its existing API and database deliberately.

For the app frontend, choose a maintainable responsive implementation compatible with Google AI Studio's supported environment. If you introduce React/TypeScript/Vite for the app shell, keep it as a separate frontend client that talks to the existing Flask REST API. Do not replace Flask with Firebase, Supabase, or a different backend just because a starter template defaults to it. Do not create a second disconnected database.

Architecture expectations:
- Flask REST API remains the source of truth for users, roles, mentor approvals, skills, bookings and records.
- SQLite is acceptable for local/free pilot development; keep schema portable to PostgreSQL later.
- Use database migrations for every schema change.
- Keep secrets in environment variables; provide `.env.example` with placeholders only.
- Use secure password hashing, CSRF protection where cookie sessions are used, secure cookies, rate limiting, server-side authorization, input validation, upload validation and safe error handling.
- CAPTCHA, email, OAuth and payment providers must be configurable integrations. Clearly label local/demo mode and never claim an external integration works without credentials and a real test.
- Never store card numbers or CVVs.
- Use synthetic development data only.

## Implementation sequence
Do not try to generate the entire marketplace in one unreviewed pass. Work in milestones and keep the project runnable after each one.

**Milestone 0 — Baseline and integration plan**
1. Inventory the supplied files and identify the current run commands and API routes.
2. Run available tests; report missing dependencies separately from code failures.
3. Map existing routes, database tables and current auth model.
4. Propose the app frontend structure and API integration plan.
5. Do not delete files, reset the database, alter Git remotes or deploy.

**Milestone 1 — Brand-matched app shell**
1. Implement responsive app navigation, login/register screens and profile shell.
2. Reuse the exact logo and brand assets.
3. Match website typography, palette, buttons, spacing, cards, icon treatment and overall visual identity.
4. Add PWA manifest/icons and installability where supported.
5. Verify phone, tablet and desktop layouts.

**Milestone 2 — Real accounts and permissions**
1. Add learner and mentor applicant registration/login to Flask.
2. Add secure password reset/email verification integration points.
3. Implement server-enforced roles and permissions.
4. Add tests proving learners cannot access mentor/admin routes and mentors cannot grant themselves approvals.

**Milestone 3 — Skill-specific mentor verification**
1. Add per-subject applications, structured interview scheduling and evaluation.
2. Add subject-specific approval grants and append-only audit records.
3. Enforce exact subject grants throughout the API.
4. Add tests for cross-subject privilege escalation, suspension, revocation and re-evaluation.

**Milestone 4 — Learner discovery and bookings**
1. Connect search/catalogue to existing APIs.
2. Build mentor detail pages and availability.
3. Implement booking lifecycle and notifications using configurable providers.
4. Keep payment in clearly labelled demo mode until a real provider is configured.

**Milestone 5 — QA and handoff**
1. Run Python, migration, frontend and browser tests.
2. Test all roles and authorization boundaries.
3. Test responsive screens and accessibility.
4. Update README, implementation report, migration notes and `.env.example`.
5. Return exact changed files, commands, test results, known limitations and next steps.

## Change-control rules
- Do not rebuild from scratch.
- Do not discard or overwrite existing code without explaining why and obtaining approval for destructive changes.
- Do not delete existing tests to make a suite pass.
- Do not hardcode secrets, API keys or credentials.
- Do not push commits, change repository visibility/remotes, modify production data or deploy without explicit approval.
- Do not fabricate test results or claim a feature is complete based only on generated UI.
- Every visible button and form must either work end-to-end or be clearly marked as unavailable/configuration-required.
- Keep documentation synchronized with the actual code.

## First response expected from you
Before making broad changes, return:
1. A concise inventory of the supplied project.
2. The exact existing backend routes and data models you will reuse.
3. The app architecture you propose, including how it connects to Flask.
4. The milestone plan and any blockers.

Then begin Milestone 0 and Milestone 1. Preserve the current working implementation while adding the app experience.
