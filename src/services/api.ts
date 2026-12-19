import {
  type AdminOverview,
  type AuditLogEntry,
  type AuthUser,
  type AvailabilitySlot,
  type BookingRecord,
  type BookingStatus,
  bookingStatusFromApi,
  type Category,
  type EnquiryRecord,
  type GrantStatus,
  grantStatusFromApi,
  GrantStatus as GrantStatusEnum,
  type InterviewRubric,
  isRubricValid,
  type MentorApplicationRecord,
  type MentorGrantRecord,
  type NotificationItem,
  type PublicMentor,
  type SafetyReportRecord,
  type Skill,
  SyncState,
  type UserRole,
  userRoleFromApi,
} from '../types/models';
import { isAllowedPublicRegistrationRole, isValidServerUrl } from '../utils/validation';
import { storage } from './storage';

export type ApiResult<T> =
  | { kind: 'success'; data: T; message?: string }
  | { kind: 'queued_offline'; summary: string; outboxId: number }
  | { kind: 'server_required'; reason: string }
  | { kind: 'error'; message: string; code?: number };

export interface EnquiryRequestPayload {
  skill_id: string;
  name: string;
  contact: string;
  format: string;
  location: string;
  message: string;
}

export interface ContactRequestPayload {
  name: string;
  email: string;
  message: string;
}

export interface SafetyReportRequestPayload {
  category: string;
  target_type: string;
  target_label: string;
  description: string;
}

export interface LegacyTrainerApplicationPayload {
  name: string;
  email: string;
  phone: string;
  category: string;
  skill: string;
  level: string;
  experience: string;
  consent: boolean;
}

export interface CreateBookingPayload {
  mentor_id: number;
  skill_id: string;
  level: string;
  format: string;
  slot_label: string;
  note: string;
}

export interface AvailabilitySlotPayload {
  skill_id: string;
  level: string;
  weekday_label: string;
  start_time: string;
  end_time: string;
  format: string;
}

function getBaseUrl(): string | null {
  const raw = storage.getServerBaseUrl();
  if (!raw || !isValidServerUrl(raw)) return null;
  return raw;
}

async function apiFetch<T>(
  path: string,
  options: RequestInit = {}
): Promise<{ ok: boolean; status: number; data: T | null; networkError?: boolean }> {
  const base = getBaseUrl();
  if (!base) return { ok: false, status: 0, data: null, networkError: true };
  const token = storage.getToken();
  const headers: Record<string, string> = {
    Accept: 'application/json',
    ...(options.body ? { 'Content-Type': 'application/json' } : {}),
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.headers as Record<string, string> | undefined),
  };

  try {
    const resp = await fetch(`${base}/${path.replace(/^\/+/, '')}`, {
      ...options,
      headers,
    });
    let data: T | null = null;
    const text = await resp.text();
    if (text) {
      try {
        data = JSON.parse(text) as T;
      } catch {
        data = null;
      }
    }
    return { ok: resp.ok, status: resp.status, data };
  } catch {
    return { ok: false, status: 0, data: null, networkError: true };
  }
}

/* eslint-disable @typescript-eslint/no-explicit-any */
function mapAuthUser(dto: any): AuthUser {
  return {
    id: dto.id,
    email: dto.email,
    displayName: dto.display_name,
    role: userRoleFromApi(dto.role),
    emailVerified: Boolean(dto.email_verified),
    isMinor: Boolean(dto.is_minor),
    guardianConsentVerified: Boolean(dto.guardian_consent_verified),
    sessionVersion: Number(dto.session_version ?? 0),
  };
}

function mapMentorApp(dto: any): MentorApplicationRecord {
  return {
    id: dto.id,
    applicantName: dto.applicant_name,
    skillId: dto.skill_id,
    skillTitle: dto.skill_title,
    level: dto.level,
    categoryName: dto.category_name ?? '',
    experience: dto.experience ?? '',
    evidenceFileName: dto.evidence_file_name ?? null,
    status: grantStatusFromApi(dto.status),
    interviewScheduledAt: dto.interview_scheduled_at ?? null,
    interviewNote: dto.interview_note ?? null,
    decisionRationale: dto.decision_rationale ?? null,
    updatedAt: dto.updated_at ?? '',
  };
}

function mapGrant(dto: any): MentorGrantRecord {
  return {
    id: dto.id,
    mentorUserId: dto.mentor_user_id,
    mentorName: dto.mentor_name,
    skillId: dto.skill_id,
    skillTitle: dto.skill_title,
    level: dto.level,
    status: grantStatusFromApi(dto.status),
    rationale: dto.rationale ?? '',
    grantedByEmail: dto.granted_by_email ?? null,
    updatedAt: dto.updated_at ?? '',
  };
}

function mapAvailability(dto: any): AvailabilitySlot {
  return {
    id: dto.id ?? 0,
    skillId: dto.skill_id,
    skillTitle: dto.skill_title ?? '',
    level: dto.level,
    weekdayLabel: dto.weekday_label,
    startTime: dto.start_time,
    endTime: dto.end_time,
    format: dto.format,
  };
}

function mapBooking(dto: any): BookingRecord {
  return {
    id: dto.id,
    reference: dto.reference,
    skillId: dto.skill_id,
    skillTitle: dto.skill_title,
    level: dto.level,
    mentorName: dto.mentor_name,
    learnerName: dto.learner_name,
    format: dto.format,
    slotLabel: dto.slot_label,
    status: bookingStatusFromApi(dto.status),
    paymentMode: dto.payment_mode ?? 'demo',
    updatedAt: dto.updated_at ?? '',
    history: Array.isArray(dto.history)
      ? dto.history.map((h: any) => ({
          oldStatus: h.old_status ?? null,
          newStatus: h.new_status,
          changedBy: h.changed_by ?? '',
          note: h.note ?? '',
          createdAt: h.created_at ?? '',
        }))
      : [],
  };
}
/* eslint-enable @typescript-eslint/no-explicit-any */

export const skillgrahApi = {
  async syncCatalog(): Promise<
    ApiResult<{ categories: Category[]; skills: Skill[]; mentors: PublicMentor[]; syncedAt: number }>
  > {
    const base = getBaseUrl();
    if (!base) {
      return {
        kind: 'server_required',
        reason: 'No Flask server URL configured. Showing read-only Demo Preview catalogue.',
      };
    }

    const health = await apiFetch<{ status: string; database: string }>('healthz');
    if (health.networkError) {
      return { kind: 'error', message: 'Unable to reach Flask server. Showing cached data.' };
    }
    if (!health.ok || health.data?.status !== 'ok') {
      return {
        kind: 'error',
        message: `Flask health check failed (HTTP ${health.status}).`,
        code: health.status,
      };
    }

    const [catsRes, skillsRes, trainersRes] = await Promise.all([
      apiFetch<Array<{ slug: string; name: string; blurb?: string }>>('api/categories'),
      apiFetch<
        Array<{
          id: string;
          cat: string;
          title: string;
          level: string;
          format?: string[];
          summary?: string;
          outcomes?: string[];
          prereq?: string;
          duration_hours_min?: number | null;
          duration_hours_max?: number | null;
        }>
      >('api/skills'),
      apiFetch<
        Array<{
          id: number;
          display_name: string;
          bio?: string;
          city?: string;
          skills?: Array<{ id: string; title: string; level?: string | null; formats?: string[]; status?: string | null }>;
        }>
      >('api/trainers'),
    ]);

    if (!catsRes.ok || !skillsRes.ok || !trainersRes.ok) {
      return { kind: 'error', message: 'Could not refresh all catalogue endpoints from Flask.' };
    }

    const categories: Category[] = (catsRes.data ?? []).map((c) => ({
      slug: c.slug,
      name: c.name,
      blurb: c.blurb ?? '',
      syncState: SyncState.SYNCED,
    }));

    const skills: Skill[] = (skillsRes.data ?? []).map((s) => ({
      id: s.id,
      categorySlug: s.cat,
      title: s.title,
      level: s.level,
      formats: s.format ?? [],
      summary: s.summary ?? '',
      outcomes: s.outcomes ?? [],
      prerequisites: s.prereq ?? 'None',
      durationHoursMin: s.duration_hours_min ?? null,
      durationHoursMax: s.duration_hours_max ?? null,
      syncState: SyncState.SYNCED,
    }));

    const mentors: PublicMentor[] = (trainersRes.data ?? []).map((t) => ({
      id: t.id,
      displayName: t.display_name,
      bio: t.bio ?? '',
      city: t.city ?? '',
      grants: (t.skills ?? [])
        .filter((sk) => sk.status == null || sk.status.toLowerCase() === 'approved')
        .map((sk) => ({
          skillId: sk.id,
          skillTitle: sk.title,
          level: sk.level ?? 'Unspecified',
          formats: sk.formats ?? [],
          status: GrantStatusEnum.APPROVED,
        })),
      syncState: SyncState.SYNCED,
    }));

    const syncedAt = Date.now();
    storage.saveCachedCategories(categories);
    storage.saveCachedSkills(skills);
    storage.saveCachedMentors(mentors);
    storage.saveLastCatalogSyncMs(syncedAt);

    return {
      kind: 'success',
      data: { categories, skills, mentors, syncedAt },
      message: `Synced ${categories.length} categories, ${skills.length} skills, and ${mentors.length} approved mentors from Flask.`,
    };
  },

  async submitEnquiry(payload: EnquiryRequestPayload): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return { kind: 'server_required', reason: 'Unconnected' };
    }
    const resp = await apiFetch<{ reference?: string; message?: string; error?: string }>('api/enquiries', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (resp.networkError) return { kind: 'error', message: 'Offline', code: 0 };
    if (resp.ok) {
      const msg = resp.data?.message ?? `Enquiry submitted. Reference: ${resp.data?.reference ?? 'issued'}.`;
      return { kind: 'success', data: msg, message: msg };
    }
    return {
      kind: 'error',
      message: resp.data?.error ?? `Server rejected enquiry (HTTP ${resp.status}).`,
      code: resp.status,
    };
  },

  async lookupEnquiryStatus(reference: string, contact: string): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: 'Connect to the SKILLGRAH Flask server to check an enquiry status.',
      };
    }
    const resp = await apiFetch<{ status?: string; updated_at?: string; error?: string }>(
      `api/enquiries/${encodeURIComponent(reference.trim().toUpperCase())}/status`,
      {
        method: 'POST',
        body: JSON.stringify({ contact: contact.trim() }),
      }
    );
    if (resp.networkError) {
      return { kind: 'error', message: 'Could not reach Flask server to verify enquiry status.' };
    }
    if (resp.ok) {
      const text = `Status: ${resp.data?.status ?? 'unknown'} (updated ${resp.data?.updated_at ?? 'n/a'})`;
      return { kind: 'success', data: text, message: text };
    }
    return {
      kind: 'error',
      message: `No enquiry found for that reference and contact (HTTP ${resp.status}).`,
      code: resp.status,
    };
  },

  async submitContact(payload: ContactRequestPayload): Promise<ApiResult<string>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Unconnected' };
    const resp = await apiFetch<{ message?: string }>('api/contact', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (resp.networkError) return { kind: 'error', message: 'Offline', code: 0 };
    if (resp.ok) {
      const msg = resp.data?.message ?? 'Message stored by Flask backend.';
      return { kind: 'success', data: msg, message: msg };
    }
    return {
      kind: 'error',
      message: `Could not send contact message (HTTP ${resp.status}).`,
      code: resp.status,
    };
  },

  async submitSafetyReport(payload: SafetyReportRequestPayload): Promise<ApiResult<string>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Unconnected' };
    const resp = await apiFetch<{ message?: string }>('api/v1/safety-reports', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (resp.networkError) return { kind: 'error', message: 'Offline', code: 0 };
    if (resp.ok) {
      const msg = resp.data?.message ?? 'Safety report received by Flask backend.';
      return { kind: 'success', data: msg, message: msg };
    }
    return {
      kind: 'error',
      message: `Server rejected report (HTTP ${resp.status}).`,
      code: resp.status,
    };
  },

  async submitLegacyMentorApplication(payload: LegacyTrainerApplicationPayload): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: 'Mentor applications require a live SKILLGRAH Flask server so human reviewers can verify them.',
      };
    }
    const resp = await apiFetch<{ message?: string }>('api/trainer-applications', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (resp.networkError) {
      return { kind: 'error', message: 'Offline: could not submit application to Flask.' };
    }
    if (resp.ok) {
      const msg = resp.data?.message ?? 'Application received for manual human review.';
      return { kind: 'success', data: msg, message: msg };
    }
    return {
      kind: 'error',
      message: `Application rejected (HTTP ${resp.status}).`,
      code: resp.status,
    };
  },

  // --- Auth (/api/v1/auth/*) ---

  async restoreSession(): Promise<ApiResult<AuthUser>> {
    if (!storage.getToken()) return { kind: 'server_required', reason: 'Not signed in.' };
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Flask server URL is not configured.' };
    const resp = await apiFetch<Record<string, unknown>>('api/v1/auth/me');
    if (resp.networkError) return { kind: 'error', message: 'Cannot verify active session while offline.' };
    if (resp.ok && resp.data) {
      return { kind: 'success', data: mapAuthUser(resp.data) };
    }
    if (resp.status === 401) storage.clearToken();
    return { kind: 'error', message: 'Session expired or server unavailable.', code: resp.status };
  },

  async register(
    email: string,
    password: string,
    displayName: string,
    role: UserRole,
    isMinor: boolean
  ): Promise<ApiResult<AuthUser>> {
    if (!isAllowedPublicRegistrationRole(role)) {
      return { kind: 'error', message: 'Admin accounts cannot be created through public registration.' };
    }
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: 'Account registration requires a connected SKILLGRAH Flask server. Demo Preview cannot create accounts.',
      };
    }
    const resp = await apiFetch<{ token: string; user: Record<string, unknown> }>('api/v1/auth/register', {
      method: 'POST',
      body: JSON.stringify({
        email: email.trim(),
        password,
        display_name: displayName.trim(),
        role,
        is_minor: isMinor,
      }),
    });
    if (resp.networkError) return { kind: 'error', message: 'Offline: cannot register account without reaching Flask.' };
    if (resp.ok && resp.data?.token && resp.data.user) {
      storage.saveToken(resp.data.token);
      return { kind: 'success', data: mapAuthUser(resp.data.user), message: 'Account registered on Flask.' };
    }
    return { kind: 'error', message: `Registration failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async login(email: string, password: string): Promise<ApiResult<AuthUser>> {
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: 'Sign-in requires a connected SKILLGRAH Flask server. Configure the server URL in Settings.',
      };
    }
    const resp = await apiFetch<{ token: string; user: Record<string, unknown> }>('api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email: email.trim(), password }),
    });
    if (resp.networkError) return { kind: 'error', message: 'Offline: Flask backend could not be reached.' };
    if (resp.ok && resp.data?.token && resp.data.user) {
      storage.saveToken(resp.data.token);
      return { kind: 'success', data: mapAuthUser(resp.data.user), message: 'Signed in via Flask.' };
    }
    return { kind: 'error', message: `Invalid email or password (HTTP ${resp.status}).`, code: resp.status };
  },

  async logout(): Promise<ApiResult<string>> {
    let message = 'Local token cleared.';
    if (getBaseUrl()) {
      const resp = await apiFetch('api/v1/auth/logout', { method: 'POST' });
      if (resp.networkError) message = 'Local token cleared (server unreachable for revocation).';
      else if (resp.ok) message = 'Signed out and server session revoked.';
      else message = 'Local session cleared; confirm server revocation.';
    }
    storage.clearToken();
    return { kind: 'success', data: message, message };
  },

  async requestPasswordReset(email: string): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return { kind: 'server_required', reason: 'Password reset requires a live Flask server with email configured.' };
    }
    const resp = await apiFetch<{ message?: string }>('api/v1/auth/password-reset-request', {
      method: 'POST',
      body: JSON.stringify({ email: email.trim() }),
    });
    if (resp.networkError) return { kind: 'error', message: 'Offline: cannot request password reset.' };
    if (resp.ok) {
      return {
        kind: 'success',
        data: resp.data?.message ?? 'If an account exists, reset instructions were queued.',
        message: resp.data?.message ?? 'If an account exists, reset instructions were queued.',
      };
    }
    return { kind: 'error', message: `Password reset request failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async requestEmailVerification(email: string): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return { kind: 'server_required', reason: 'Email verification requires a live Flask server.' };
    }
    const resp = await apiFetch<{ message?: string }>('api/v1/auth/email-verification-request', {
      method: 'POST',
      body: JSON.stringify({ email: email.trim() }),
    });
    if (resp.networkError) return { kind: 'error', message: 'Offline: cannot send verification request.' };
    if (resp.ok) {
      const msg = resp.data?.message ?? 'Verification email request sent.';
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Request failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async submitGuardianConsent(
    guardianName: string,
    guardianContact: string,
    scope: string,
    confirmed: boolean
  ): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: 'Guardian consent must be recorded on the authoritative Flask server.',
      };
    }
    const resp = await apiFetch<{ message?: string }>('api/v1/guardian-consent', {
      method: 'POST',
      body: JSON.stringify({
        guardian_name: guardianName.trim(),
        guardian_contact: guardianContact.trim(),
        consent_scope: scope.trim(),
        confirmed,
      }),
    });
    if (resp.networkError) {
      return { kind: 'error', message: 'Offline: guardian consent requires live server acknowledgement.' };
    }
    if (resp.ok) {
      const msg = resp.data?.message ?? 'Guardian consent recorded for review.';
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Could not record guardian consent (HTTP ${resp.status}).`, code: resp.status };
  },

  // --- Notifications, Mentor, Bookings ---

  async fetchNotifications(): Promise<ApiResult<NotificationItem[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask to load notifications.' };
    const resp = await apiFetch<Array<{ id: number; title: string; message: string; created_at: string; is_read?: boolean }>>(
      'api/v1/notifications'
    );
    if (resp.ok) {
      return {
        kind: 'success',
        data: (resp.data ?? []).map((n) => ({
          id: n.id,
          title: n.title,
          message: n.message,
          createdAt: n.created_at,
          isRead: Boolean(n.is_read),
        })),
      };
    }
    return { kind: 'error', message: `Could not load notifications (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchMyMentorApplications(): Promise<ApiResult<MentorApplicationRecord[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask to load your mentor applications.' };
    const resp = await apiFetch<Array<Record<string, unknown>>>('api/v1/mentor/applications');
    if (resp.ok) return { kind: 'success', data: (resp.data ?? []).map(mapMentorApp) };
    return { kind: 'error', message: `Could not load applications (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchMyMentorGrants(): Promise<ApiResult<MentorGrantRecord[]>> {
    if (!getBaseUrl()) {
      return { kind: 'server_required', reason: 'Connect to Flask to inspect server-verified (subject, level) grants.' };
    }
    const resp = await apiFetch<Array<Record<string, unknown>>>('api/v1/mentor/grants');
    if (resp.ok) return { kind: 'success', data: (resp.data ?? []).map(mapGrant) };
    return { kind: 'error', message: `Could not load grants (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchMyAvailability(): Promise<ApiResult<AvailabilitySlot[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask to manage availability.' };
    const resp = await apiFetch<Array<Record<string, unknown>>>('api/v1/mentor/availability');
    if (resp.ok) return { kind: 'success', data: (resp.data ?? []).map(mapAvailability) };
    return { kind: 'error', message: `Failed to load availability (HTTP ${resp.status}).`, code: resp.status };
  },

  async addAvailability(payload: AvailabilitySlotPayload): Promise<ApiResult<AvailabilitySlot>> {
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: 'Availability updates must be validated by Flask against your active (subject, level) grant.',
      };
    }
    const resp = await apiFetch<Record<string, unknown>>('api/v1/mentor/availability', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (resp.ok && resp.data) return { kind: 'success', data: mapAvailability(resp.data) };
    return {
      kind: 'error',
      message: `Server rejected slot — confirm you hold an active approved grant for this exact subject and level (HTTP ${resp.status}).`,
      code: resp.status,
    };
  },

  async fetchBookings(): Promise<ApiResult<BookingRecord[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask to view server-verified bookings.' };
    const resp = await apiFetch<Array<Record<string, unknown>>>('api/v1/bookings');
    if (resp.ok) return { kind: 'success', data: (resp.data ?? []).map(mapBooking) };
    return { kind: 'error', message: `Could not load bookings (HTTP ${resp.status}).`, code: resp.status };
  },

  async createBooking(payload: CreateBookingPayload): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: "Bookings require a live Flask server to validate the mentor's active (subject, level) grant.",
      };
    }
    const resp = await apiFetch<{ reference?: string }>('api/v1/bookings', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (resp.ok) {
      const msg = `Booking requested (Ref: ${resp.data?.reference ?? 'issued'}). Payment remains in Demo Mode.`;
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Booking rejected by server (HTTP ${resp.status}).`, code: resp.status };
  },

  async transitionBooking(id: number, targetStatus: BookingStatus, reason: string): Promise<ApiResult<string>> {
    if (!getBaseUrl()) {
      return { kind: 'server_required', reason: 'Booking updates require a live Flask connection.' };
    }
    const resp = await apiFetch(`api/v1/bookings/${id}/transition`, {
      method: 'POST',
      body: JSON.stringify({ status: targetStatus, reason: reason.trim() }),
    });
    if (resp.ok) {
      const msg = `Booking updated to ${targetStatus}.`;
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Transition rejected (HTTP ${resp.status}).`, code: resp.status };
  },

  // --- Admin (/api/v1/admin/*) ---

  async fetchAdminOverview(): Promise<ApiResult<AdminOverview>> {
    if (!getBaseUrl()) {
      return { kind: 'server_required', reason: 'Admin portal requires an authenticated Flask server connection.' };
    }
    const resp = await apiFetch<{
      new_enquiries?: number;
      pending_applications?: number;
      published_skills?: number;
      active_mentors?: number;
      open_safety_reports?: number;
      contact_messages?: number;
    }>('api/v1/admin/overview');
    if (resp.ok && resp.data) {
      return {
        kind: 'success',
        data: {
          newEnquiries: resp.data.new_enquiries ?? 0,
          pendingApplications: resp.data.pending_applications ?? 0,
          publishedSkills: resp.data.published_skills ?? 0,
          activeMentors: resp.data.active_mentors ?? 0,
          openSafetyReports: resp.data.open_safety_reports ?? 0,
          contactMessages: resp.data.contact_messages ?? 0,
        },
      };
    }
    return { kind: 'error', message: `Admin access denied or unavailable (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchAdminApplications(): Promise<ApiResult<MentorApplicationRecord[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask as Admin.' };
    const resp = await apiFetch<Array<Record<string, unknown>>>('api/v1/admin/applications');
    if (resp.ok) return { kind: 'success', data: (resp.data ?? []).map(mapMentorApp) };
    return { kind: 'error', message: `Unauthorized or failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchAdminGrants(): Promise<ApiResult<MentorGrantRecord[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask as Admin.' };
    const resp = await apiFetch<Array<Record<string, unknown>>>('api/v1/admin/grants');
    if (resp.ok) return { kind: 'success', data: (resp.data ?? []).map(mapGrant) };
    return { kind: 'error', message: `Unauthorized or failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async scheduleInterview(applicationId: number, scheduledUtc: string, note: string): Promise<ApiResult<string>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask as Admin.' };
    const resp = await apiFetch<{ message?: string }>('api/v1/admin/interviews', {
      method: 'POST',
      body: JSON.stringify({
        application_id: applicationId,
        scheduled_at_utc: scheduledUtc.trim(),
        note: note.trim(),
      }),
    });
    if (resp.ok) {
      const msg = resp.data?.message ?? 'Interview scheduled.';
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async submitInterviewEvaluation(interviewId: number, rubric: InterviewRubric): Promise<ApiResult<string>> {
    if (!isRubricValid(rubric)) {
      return {
        kind: 'error',
        message: 'Complete all 5 rubric scores (1–5) and record a rationale of at least 10 characters.',
      };
    }
    if (!getBaseUrl()) {
      return {
        kind: 'server_required',
        reason: 'Evaluation decisions must be saved on Flask with append-only audit logs.',
      };
    }
    const resp = await apiFetch<{ message?: string }>(`api/v1/admin/interviews/${interviewId}/evaluate`, {
      method: 'POST',
      body: JSON.stringify({
        practical_competence: rubric.practicalCompetence,
        subject_understanding: rubric.subjectUnderstanding,
        communication: rubric.communication,
        teaching_ability: rubric.teachingAbility,
        safety_and_suitability: rubric.safetyAndSuitability,
        evidence_summary: rubric.evidenceSummary.trim(),
        outcome: rubric.outcome,
        rationale: rubric.rationale.trim(),
      }),
    });
    if (resp.ok) {
      const msg = resp.data?.message ?? 'Evaluation recorded in audit log.';
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Server rejected evaluation (HTTP ${resp.status}).`, code: resp.status };
  },

  async updateGrantDecision(grantId: number, status: GrantStatus, reason: string): Promise<ApiResult<string>> {
    if (reason.trim().length < 5) {
      return {
        kind: 'error',
        message: 'A recorded rationale (minimum 5 characters) is mandatory for every grant decision.',
      };
    }
    if (!getBaseUrl()) {
      return { kind: 'server_required', reason: 'Grant changes can only be performed on the live Flask server.' };
    }
    const resp = await apiFetch<{ message?: string }>(`api/v1/admin/grants/${grantId}/decision`, {
      method: 'POST',
      body: JSON.stringify({ status, reason: reason.trim() }),
    });
    if (resp.ok) {
      const msg = resp.data?.message ?? `Grant updated to ${status} with audit entry.`;
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchAuditLogs(): Promise<ApiResult<AuditLogEntry[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask as Admin.' };
    const resp = await apiFetch<
      Array<{
        id: number;
        actor_email: string;
        action: string;
        target_label: string;
        old_state?: string | null;
        new_state?: string | null;
        reason: string;
        created_at: string;
      }>
    >('api/v1/admin/audit-logs');
    if (resp.ok) {
      return {
        kind: 'success',
        data: (resp.data ?? []).map((l) => ({
          id: l.id,
          actorEmail: l.actor_email,
          action: l.action,
          targetLabel: l.target_label,
          oldState: l.old_state ?? null,
          newState: l.new_state ?? null,
          reason: l.reason,
          createdAt: l.created_at,
        })),
      };
    }
    return { kind: 'error', message: `Unauthorized or failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchAdminEnquiries(): Promise<ApiResult<EnquiryRecord[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask as Admin.' };
    const resp = await apiFetch<
      Array<{
        id: number;
        reference: string;
        skill_title: string;
        learner_name: string;
        format: string;
        location?: string | null;
        message?: string | null;
        status: string;
        created_at: string;
      }>
    >('api/v1/admin/enquiries');
    if (resp.ok) {
      return {
        kind: 'success',
        data: (resp.data ?? []).map((e) => ({
          id: e.id,
          reference: e.reference,
          skillTitle: e.skill_title,
          learnerName: e.learner_name,
          format: e.format,
          location: e.location ?? null,
          message: e.message ?? null,
          status: e.status,
          createdAt: e.created_at,
        })),
      };
    }
    return { kind: 'error', message: `Unauthorized or failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async updateAdminEnquiryStatus(id: number, status: string, note: string): Promise<ApiResult<string>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask as Admin.' };
    const resp = await apiFetch(`api/v1/admin/enquiries/${id}/status`, {
      method: 'POST',
      body: JSON.stringify({ status, note: note.trim() }),
    });
    if (resp.ok) {
      const msg = `Enquiry updated to ${status}.`;
      return { kind: 'success', data: msg, message: msg };
    }
    return { kind: 'error', message: `Failed (HTTP ${resp.status}).`, code: resp.status };
  },

  async fetchAdminSafetyReports(): Promise<ApiResult<SafetyReportRecord[]>> {
    if (!getBaseUrl()) return { kind: 'server_required', reason: 'Connect to Flask as Admin.' };
    const resp = await apiFetch<
      Array<{
        id: number;
        category: string;
        target_label: string;
        description: string;
        status: string;
        created_at: string;
      }>
    >('api/v1/admin/reports');
    if (resp.ok) {
      return {
        kind: 'success',
        data: (resp.data ?? []).map((r) => ({
          id: r.id,
          category: r.category,
          targetLabel: r.target_label,
          description: r.description,
          status: r.status,
          createdAt: r.created_at,
        })),
      };
    }
    return { kind: 'error', message: `Unauthorized or failed (HTTP ${resp.status}).`, code: resp.status };
  },
};
