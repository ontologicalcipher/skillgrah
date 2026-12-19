import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import {
  type AdminOverview,
  type AuditLogEntry,
  type AuthUser,
  type AvailabilitySlot,
  type BookingRecord,
  type BookingStatus,
  bookingStatusLabel,
  type Category,
  ConnectionMode,
  EMPTY_FILTER,
  type EnquiryRecord,
  type ExploreFilterState,
  type GrantStatus,
  GrantStatus as GrantStatusEnum,
  type InterviewRubric,
  type MentorApplicationRecord,
  type MentorGrantRecord,
  type NotificationItem,
  OFFICIAL_CATALOG_SEED,
  type PendingOutboxItem,
  type PublicMentor,
  type SafetyReportRecord,
  type SavedMentorRef,
  type Skill,
  type StatusMessage,
  SyncState,
  UserRole,
} from '../types/models';
import { isValidEmail, isValidServerUrl, normalizeContactKey, validateField, validatePassword } from '../utils/validation';
import { type ApiResult, skillgrahApi } from '../services/api';
import { storage } from '../services/storage';
import { auth } from '../lib/firebase';
import { deleteSavedMentorCloud, saveMentorCloud } from '../services/firestoreService';

interface SkillgrahContextValue {
  connectionMode: ConnectionMode;
  lastSyncMs: number;
  serverUrlInput: string;
  currentUser: AuthUser | null;
  categories: Category[];
  skills: Skill[];
  filteredSkills: Skill[];
  filter: ExploreFilterState;
  publicMentors: PublicMentor[];
  savedMentors: SavedMentorRef[];
  pendingOutbox: PendingOutboxItem[];
  notifications: NotificationItem[];
  myApplications: MentorApplicationRecord[];
  myGrants: MentorGrantRecord[];
  myAvailability: AvailabilitySlot[];
  bookings: BookingRecord[];
  enquiryStatusResult: string | null;
  adminOverview: AdminOverview | null;
  adminApplications: MentorApplicationRecord[];
  adminGrants: MentorGrantRecord[];
  adminEnquiries: EnquiryRecord[];
  adminSafetyReports: SafetyReportRecord[];
  auditLogs: AuditLogEntry[];
  isBusy: boolean;
  statusBanner: StatusMessage | null;

  dismissBanner: () => void;
  updateFilter: (patch: Partial<ExploreFilterState>) => void;
  clearFilters: () => void;
  saveServerUrlAndSync: (rawUrl: string) => Promise<void>;
  refreshCatalog: () => Promise<void>;
  flushOutbox: () => Promise<void>;
  discardOutboxItem: (id: number) => void;
  toggleSaveMentor: (mentor: PublicMentor) => void;
  submitEnquiry: (
    skillId: string,
    name: string,
    contact: string,
    format: string,
    location: string,
    message: string
  ) => Promise<void>;
  lookupEnquiryStatus: (reference: string, contact: string) => Promise<void>;
  submitContact: (name: string, email: string, message: string) => Promise<void>;
  submitSafetyReport: (
    category: string,
    targetType: string,
    targetLabel: string,
    description: string
  ) => Promise<void>;
  login: (email: string, password: string) => Promise<boolean>;
  register: (
    email: string,
    password: string,
    displayName: string,
    role: UserRole,
    isMinor: boolean
  ) => Promise<boolean>;
  logout: () => Promise<void>;
  requestPasswordReset: (email: string) => Promise<void>;
  requestEmailVerification: () => Promise<void>;
  submitGuardianConsent: (
    guardianName: string,
    guardianContact: string,
    scope: string,
    confirmed: boolean
  ) => Promise<void>;
  submitMentorApplication: (
    name: string,
    email: string,
    phone: string,
    categoryName: string,
    skillTitle: string,
    level: string,
    experience: string,
    consent: boolean
  ) => Promise<void>;
  addAvailability: (
    skillId: string,
    level: string,
    weekday: string,
    start: string,
    end: string,
    format: string
  ) => Promise<void>;
  createBooking: (
    mentorId: number,
    skillId: string,
    level: string,
    format: string,
    slotLabel: string,
    note: string
  ) => Promise<void>;
  transitionBooking: (bookingId: number, target: BookingStatus, reason: string) => Promise<void>;
  loadAdminData: () => Promise<void>;
  scheduleInterview: (applicationId: number, scheduledUtc: string, note: string) => Promise<void>;
  evaluateInterview: (interviewId: number, rubric: InterviewRubric) => Promise<void>;
  updateGrantDecision: (grantId: number, status: GrantStatus, reason: string) => Promise<void>;
  updateEnquiryStatus: (id: number, status: string, note: string) => Promise<void>;
}

const SkillgrahContext = createContext<SkillgrahContextValue | null>(null);

export const SkillgrahProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const initialUrl = storage.getServerBaseUrl();
  const [serverUrlInput, setServerUrlInput] = useState(initialUrl);
  const [connectionMode, setConnectionMode] = useState<ConnectionMode>(
    initialUrl ? ConnectionMode.OFFLINE_CACHED : ConnectionMode.DEMO_PREVIEW
  );
  const [lastSyncMs, setLastSyncMs] = useState(storage.getLastCatalogSyncMs());
  const [currentUser, setCurrentUser] = useState<AuthUser | null>(null);

  const [cachedCategories, setCachedCategories] = useState<Category[]>(() => storage.getCachedCategories());
  const [cachedSkills, setCachedSkills] = useState<Skill[]>(() => storage.getCachedSkills());
  const [cachedMentors, setCachedMentors] = useState<PublicMentor[]>(() => storage.getCachedMentors());
  const [savedMentors, setSavedMentors] = useState<SavedMentorRef[]>(() => storage.getSavedMentors());
  const [pendingOutbox, setPendingOutbox] = useState<PendingOutboxItem[]>(() => storage.getOutbox());

  const [filter, setFilter] = useState<ExploreFilterState>(EMPTY_FILTER);
  const [isBusy, setIsBusy] = useState(false);
  const [statusBanner, setStatusBanner] = useState<StatusMessage | null>(null);
  const [enquiryStatusResult, setEnquiryStatusResult] = useState<string | null>(null);

  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [myApplications, setMyApplications] = useState<MentorApplicationRecord[]>([]);
  const [myGrants, setMyGrants] = useState<MentorGrantRecord[]>([]);
  const [myAvailability, setMyAvailability] = useState<AvailabilitySlot[]>([]);
  const [bookings, setBookings] = useState<BookingRecord[]>([]);

  const [adminOverview, setAdminOverview] = useState<AdminOverview | null>(null);
  const [adminApplications, setAdminApplications] = useState<MentorApplicationRecord[]>([]);
  const [adminGrants, setAdminGrants] = useState<MentorGrantRecord[]>([]);
  const [adminEnquiries, setAdminEnquiries] = useState<EnquiryRecord[]>([]);
  const [adminSafetyReports, setAdminSafetyReports] = useState<SafetyReportRecord[]>([]);
  const [auditLogs, setAuditLogs] = useState<AuditLogEntry[]>([]);

  const postResult = useCallback((result: ApiResult<unknown>) => {
    switch (result.kind) {
      case 'success':
        setStatusBanner({ text: result.message ?? (typeof result.data === 'string' ? result.data : 'Done.') });
        break;
      case 'queued_offline':
        setStatusBanner({ text: result.summary, isWarning: true });
        break;
      case 'server_required':
        setStatusBanner({ text: result.reason, isWarning: true });
        break;
      case 'error':
        setStatusBanner({ text: result.message, isError: true });
        break;
    }
  }, []);

  const categories = useMemo<Category[]>(() => {
    if (cachedCategories.length === 0 && connectionMode === ConnectionMode.DEMO_PREVIEW) {
      return OFFICIAL_CATALOG_SEED.categories;
    }
    const state = connectionMode === ConnectionMode.CONNECTED_LIVE ? SyncState.SYNCED : SyncState.CACHED;
    return cachedCategories.map((c) => ({ ...c, syncState: state }));
  }, [cachedCategories, connectionMode]);

  const skills = useMemo<Skill[]>(() => {
    if (cachedSkills.length === 0 && connectionMode === ConnectionMode.DEMO_PREVIEW) {
      return OFFICIAL_CATALOG_SEED.skills;
    }
    const state = connectionMode === ConnectionMode.CONNECTED_LIVE ? SyncState.SYNCED : SyncState.CACHED;
    return cachedSkills.map((s) => ({ ...s, syncState: state }));
  }, [cachedSkills, connectionMode]);

  const publicMentors = useMemo<PublicMentor[]>(() => {
    const state = connectionMode === ConnectionMode.CONNECTED_LIVE ? SyncState.SYNCED : SyncState.CACHED;
    return cachedMentors.map((m) => ({ ...m, syncState: state }));
  }, [cachedMentors, connectionMode]);

  const filteredSkills = useMemo<Skill[]>(() => {
    const q = filter.query.trim().toLowerCase();
    return skills.filter((s) => {
      const textMatch = !q || `${s.title} ${s.summary}`.toLowerCase().includes(q);
      const catMatch = !filter.categorySlug || s.categorySlug === filter.categorySlug;
      const levelMatch = !filter.level || s.level.toLowerCase() === filter.level.toLowerCase();
      const formatMatch =
        !filter.format || s.formats.some((fmt) => fmt.toLowerCase() === filter.format.toLowerCase());
      let durationMatch = true;
      if (filter.duration) {
        const lo = s.durationHoursMin;
        const hi = s.durationHoursMax;
        if (lo == null && hi == null) {
          durationMatch = false;
        } else {
          const est = lo != null && hi != null ? (lo + hi) / 2 : lo ?? hi ?? 0;
          if (filter.duration === 'under-5') durationMatch = est < 5;
          else if (filter.duration === '5-20') durationMatch = est >= 5 && est <= 20;
          else if (filter.duration === 'over-20') durationMatch = est > 20;
        }
      }
      return textMatch && catMatch && levelMatch && formatMatch && durationMatch;
    });
  }, [skills, filter]);

  const loadAdminData = useCallback(async () => {
    const [ov, apps, grants, logs, enqs, reps] = await Promise.all([
      skillgrahApi.fetchAdminOverview(),
      skillgrahApi.fetchAdminApplications(),
      skillgrahApi.fetchAdminGrants(),
      skillgrahApi.fetchAuditLogs(),
      skillgrahApi.fetchAdminEnquiries(),
      skillgrahApi.fetchAdminSafetyReports(),
    ]);
    if (ov.kind === 'success') setAdminOverview(ov.data);
    if (apps.kind === 'success') setAdminApplications(apps.data);
    if (grants.kind === 'success') setAdminGrants(grants.data);
    if (logs.kind === 'success') setAuditLogs(logs.data);
    if (enqs.kind === 'success') setAdminEnquiries(enqs.data);
    if (reps.kind === 'success') setAdminSafetyReports(reps.data);
  }, []);

  const loadAuthenticatedData = useCallback(
    async (user: AuthUser | null) => {
      if (!user) return;
      const [notifRes, bookRes] = await Promise.all([
        skillgrahApi.fetchNotifications(),
        skillgrahApi.fetchBookings(),
      ]);
      if (notifRes.kind === 'success') setNotifications(notifRes.data);
      if (bookRes.kind === 'success') setBookings(bookRes.data);

      if (user.role === UserRole.MENTOR || user.role === UserRole.ADMIN) {
        const [appRes, grantRes, availRes] = await Promise.all([
          skillgrahApi.fetchMyMentorApplications(),
          skillgrahApi.fetchMyMentorGrants(),
          skillgrahApi.fetchMyAvailability(),
        ]);
        if (appRes.kind === 'success') setMyApplications(appRes.data);
        if (grantRes.kind === 'success') setMyGrants(grantRes.data);
        if (availRes.kind === 'success') setMyAvailability(availRes.data);
      }
      if (user.role === UserRole.ADMIN) {
        await loadAdminData();
      }
    },
    [loadAdminData]
  );

  const runCatalogSync = useCallback(async () => {
    const base = storage.getServerBaseUrl();
    if (!base) {
      setConnectionMode(ConnectionMode.DEMO_PREVIEW);
      return {
        kind: 'server_required' as const,
        reason: 'No Flask server URL configured. Showing read-only Demo Preview catalogue.',
      };
    }
    const res = await skillgrahApi.syncCatalog();
    if (res.kind === 'success') {
      setCachedCategories(res.data.categories);
      setCachedSkills(res.data.skills);
      setCachedMentors(res.data.mentors);
      setLastSyncMs(res.data.syncedAt);
      setConnectionMode(ConnectionMode.CONNECTED_LIVE);
    } else if (res.kind === 'server_required') {
      setConnectionMode(ConnectionMode.DEMO_PREVIEW);
    } else {
      setConnectionMode(ConnectionMode.OFFLINE_CACHED);
    }
    return res;
  }, []);

  // Auto-sync and restore session on mount if a Flask URL was saved
  useEffect(() => {
    if (storage.getServerBaseUrl()) {
      void (async () => {
        await runCatalogSync();
        const me = await skillgrahApi.restoreSession();
        if (me.kind === 'success') {
          setCurrentUser(me.data);
          await loadAuthenticatedData(me.data);
        }
      })();
    }
  }, [runCatalogSync, loadAuthenticatedData]);

  const enqueueOutbox = useCallback(
    (type: PendingOutboxItem['type'], summary: string, payload: unknown): PendingOutboxItem => {
      const item: PendingOutboxItem = {
        id: Date.now() + Math.floor(Math.random() * 1000),
        type,
        summary,
        payloadJson: JSON.stringify(payload),
        createdAtMs: Date.now(),
        lastError: null,
      };
      setPendingOutbox((prev) => {
        const next = [item, ...prev];
        storage.saveOutbox(next);
        return next;
      });
      return item;
    },
    []
  );

  const dismissBanner = useCallback(() => setStatusBanner(null), []);
  const updateFilter = useCallback((patch: Partial<ExploreFilterState>) => {
    setFilter((prev) => ({ ...prev, ...patch }));
  }, []);
  const clearFilters = useCallback(() => setFilter(EMPTY_FILTER), []);

  const saveServerUrlAndSync = useCallback(
    async (rawUrl: string) => {
      const cleaned = rawUrl.trim().replace(/\/+$/, '');
      if (!isValidServerUrl(cleaned)) {
        setStatusBanner({
          text: 'Invalid URL. Use HTTPS (or http://localhost / http://10.0.2.2 for local Flask testing).',
          isError: true,
        });
        return;
      }
      storage.saveServerBaseUrl(cleaned);
      setServerUrlInput(cleaned);
      setIsBusy(true);
      const res = await runCatalogSync();
      postResult(res);
      if (cleaned && res.kind === 'success') {
        const me = await skillgrahApi.restoreSession();
        if (me.kind === 'success') {
          setCurrentUser(me.data);
          await loadAuthenticatedData(me.data);
        }
      } else if (!cleaned) {
        storage.clearToken();
        setCurrentUser(null);
      }
      setIsBusy(false);
    },
    [runCatalogSync, postResult, loadAuthenticatedData]
  );

  const refreshCatalog = useCallback(async () => {
    setIsBusy(true);
    const res = await runCatalogSync();
    postResult(res);
    setIsBusy(false);
  }, [runCatalogSync, postResult]);

  const flushOutbox = useCallback(async () => {
    if (!storage.getServerBaseUrl()) {
      setStatusBanner({
        text: 'Configure a reachable Flask server URL before syncing queued items.',
        isWarning: true,
      });
      return;
    }
    if (pendingOutbox.length === 0) {
      setStatusBanner({ text: 'No pending items to sync.' });
      return;
    }
    setIsBusy(true);
    let synced = 0;
    const remaining: PendingOutboxItem[] = [];
    for (const item of pendingOutbox) {
      try {
        const parsed = JSON.parse(item.payloadJson);
        let res: ApiResult<string>;
        if (item.type === 'enquiry') res = await skillgrahApi.submitEnquiry(parsed);
        else if (item.type === 'contact') res = await skillgrahApi.submitContact(parsed);
        else res = await skillgrahApi.submitSafetyReport(parsed);

        if (res.kind === 'success') {
          synced++;
        } else {
          remaining.push({ ...item, lastError: res.kind === 'error' ? res.message : 'Server required.' });
        }
      } catch {
        remaining.push({ ...item, lastError: 'Malformed draft payload.' });
      }
    }
    setPendingOutbox(remaining);
    storage.saveOutbox(remaining);
    if (remaining.length === 0) {
      setStatusBanner({ text: `Synced ${synced} queued item(s) to Flask.` });
    } else {
      setStatusBanner({ text: `Synced ${synced} item(s); ${remaining.length} remained queued.`, isError: true });
    }
    setIsBusy(false);
  }, [pendingOutbox]);

  const discardOutboxItem = useCallback((id: number) => {
    setPendingOutbox((prev) => {
      const next = prev.filter((item) => item.id !== id);
      storage.saveOutbox(next);
      return next;
    });
  }, []);

  const toggleSaveMentor = useCallback((mentor: PublicMentor) => {
    setSavedMentors((prev) => {
      const exists = prev.some((m) => m.mentorId === mentor.id);
      const next = exists
        ? prev.filter((m) => m.mentorId !== mentor.id)
        : [{ mentorId: mentor.id, displayName: mentor.displayName, city: mentor.city, savedAtMs: Date.now() }, ...prev];
      storage.saveSavedMentors(next);
      if (auth.currentUser) {
        void (exists
          ? deleteSavedMentorCloud(mentor.id)
          : saveMentorCloud({
              mentorId: mentor.id,
              displayName: mentor.displayName,
              city: mentor.city,
            })
        ).catch((err) => {
          console.error('Failed to sync saved mentor to Firestore:', err);
        });
      }
      return next;
    });
  }, []);

  const submitEnquiry = useCallback(
    async (
      skillId: string,
      name: string,
      contact: string,
      format: string,
      location: string,
      message: string
    ) => {
      const err =
        validateField(name, 'Name', 2, 100) ??
        (normalizeContactKey(contact) == null ? 'Enter a valid email or Indian mobile number.' : null);
      if (err) {
        setStatusBanner({ text: err, isError: true });
        return;
      }
      const payload = {
        skill_id: skillId,
        name: name.trim(),
        contact: contact.trim(),
        format: format.toLowerCase(),
        location: location.trim(),
        message: message.trim(),
      };
      setIsBusy(true);
      const res = await skillgrahApi.submitEnquiry(payload);
      if (res.kind === 'server_required' || (res.kind === 'error' && res.code === 0)) {
        enqueueOutbox('enquiry', `Enquiry draft: ${payload.skill_id} (${payload.format})`, payload);
        setStatusBanner({
          text:
            res.kind === 'server_required'
              ? 'Saved to Pending Outbox (not yet submitted to Flask; no reference issued).'
              : 'Offline: enquiry queued for retry when Flask is reachable.',
          isWarning: true,
        });
      } else {
        postResult(res);
      }
      setIsBusy(false);
    },
    [enqueueOutbox, postResult]
  );

  const lookupEnquiryStatus = useCallback(async (reference: string, contact: string) => {
    if (!reference.trim() || normalizeContactKey(contact) == null) {
      setEnquiryStatusResult('Enter a valid reference code and the matching email or Indian mobile number.');
      return;
    }
    setIsBusy(true);
    const res = await skillgrahApi.lookupEnquiryStatus(reference, contact);
    if (res.kind === 'success') setEnquiryStatusResult(res.data);
    else if (res.kind === 'server_required') setEnquiryStatusResult(res.reason);
    else if (res.kind === 'error') setEnquiryStatusResult(res.message);
    setIsBusy(false);
  }, []);

  const submitContact = useCallback(
    async (name: string, email: string, message: string) => {
      const err =
        validateField(name, 'Name', 2, 100) ??
        (!isValidEmail(email) ? 'Enter a valid email address.' : null) ??
        validateField(message, 'Message', 5, 2000);
      if (err) {
        setStatusBanner({ text: err, isError: true });
        return;
      }
      const payload = { name: name.trim(), email: email.trim(), message: message.trim() };
      setIsBusy(true);
      const res = await skillgrahApi.submitContact(payload);
      if (res.kind === 'server_required' || (res.kind === 'error' && res.code === 0)) {
        enqueueOutbox('contact', `Contact message draft from ${payload.name}`, payload);
        setStatusBanner({
          text:
            res.kind === 'server_required'
              ? 'Saved to Pending Outbox (not yet sent to Flask).'
              : 'Offline: message queued for retry when Flask is reachable.',
          isWarning: true,
        });
      } else {
        postResult(res);
      }
      setIsBusy(false);
    },
    [enqueueOutbox, postResult]
  );

  const submitSafetyReport = useCallback(
    async (category: string, targetType: string, targetLabel: string, description: string) => {
      const err = validateField(description, 'Report details', 10, 2000);
      if (err) {
        setStatusBanner({ text: err, isError: true });
        return;
      }
      const payload = {
        category,
        target_type: targetType,
        target_label: targetLabel.trim(),
        description: description.trim(),
      };
      setIsBusy(true);
      const res = await skillgrahApi.submitSafetyReport(payload);
      if (res.kind === 'server_required' || (res.kind === 'error' && res.code === 0)) {
        enqueueOutbox('safety_report', `Safety report draft: ${payload.category}`, payload);
        setStatusBanner({
          text:
            res.kind === 'server_required'
              ? 'Saved locally in Pending Outbox. Connect to Flask so the team actually receives it.'
              : 'Offline: safety report queued for retry.',
          isWarning: true,
        });
      } else {
        postResult(res);
      }
      setIsBusy(false);
    },
    [enqueueOutbox, postResult]
  );

  const login = useCallback(
    async (email: string, password: string) => {
      if (!isValidEmail(email) || !password) {
        setStatusBanner({ text: 'Enter a valid email and password.', isError: true });
        return false;
      }
      setIsBusy(true);
      const res = await skillgrahApi.login(email, password);
      postResult(res);
      let ok = false;
      if (res.kind === 'success') {
        setCurrentUser(res.data);
        await loadAuthenticatedData(res.data);
        ok = true;
      }
      setIsBusy(false);
      return ok;
    },
    [postResult, loadAuthenticatedData]
  );

  const register = useCallback(
    async (email: string, password: string, displayName: string, role: UserRole, isMinor: boolean) => {
      if (role === UserRole.ADMIN) {
        setStatusBanner({ text: 'Admin accounts cannot be self-registered.', isError: true });
        return false;
      }
      const err =
        validateField(displayName, 'Full name', 2, 100, true, true) ??
        (!isValidEmail(email) ? 'Enter a valid email address.' : null) ??
        validatePassword(password);
      if (err) {
        setStatusBanner({ text: err, isError: true });
        return false;
      }
      setIsBusy(true);
      const res = await skillgrahApi.register(email, password, displayName, role, isMinor);
      postResult(res);
      let ok = false;
      if (res.kind === 'success') {
        setCurrentUser(res.data);
        await loadAuthenticatedData(res.data);
        ok = true;
      }
      setIsBusy(false);
      return ok;
    },
    [postResult, loadAuthenticatedData]
  );

  const logout = useCallback(async () => {
    setIsBusy(true);
    const res = await skillgrahApi.logout();
    setCurrentUser(null);
    setNotifications([]);
    setMyApplications([]);
    setMyGrants([]);
    setMyAvailability([]);
    setBookings([]);
    setAdminOverview(null);
    setAdminApplications([]);
    setAdminGrants([]);
    setAuditLogs([]);
    setAdminEnquiries([]);
    setAdminSafetyReports([]);
    postResult(res);
    setIsBusy(false);
  }, [postResult]);

  const requestPasswordReset = useCallback(
    async (email: string) => {
      if (!isValidEmail(email)) {
        setStatusBanner({ text: 'Enter a valid email address.', isError: true });
        return;
      }
      setIsBusy(true);
      postResult(await skillgrahApi.requestPasswordReset(email));
      setIsBusy(false);
    },
    [postResult]
  );

  const requestEmailVerification = useCallback(async () => {
    if (!currentUser?.email) return;
    setIsBusy(true);
    postResult(await skillgrahApi.requestEmailVerification(currentUser.email));
    setIsBusy(false);
  }, [currentUser, postResult]);

  const submitGuardianConsent = useCallback(
    async (guardianName: string, guardianContact: string, scope: string, confirmed: boolean) => {
      const err =
        validateField(guardianName, 'Guardian name', 2, 100) ??
        (normalizeContactKey(guardianContact) == null ? 'Enter a valid guardian email or Indian mobile.' : null) ??
        (!confirmed ? 'Guardian confirmation checkbox is required.' : null);
      if (err) {
        setStatusBanner({ text: err, isError: true });
        return;
      }
      setIsBusy(true);
      postResult(await skillgrahApi.submitGuardianConsent(guardianName, guardianContact, scope, confirmed));
      setIsBusy(false);
    },
    [postResult]
  );

  const submitMentorApplication = useCallback(
    async (
      name: string,
      email: string,
      phone: string,
      categoryName: string,
      skillTitle: string,
      level: string,
      experience: string,
      consent: boolean
    ) => {
      const err =
        validateField(name, 'Full name', 2, 100) ??
        (!isValidEmail(email) ? 'Enter a valid email address.' : null) ??
        (normalizeContactKey(phone) == null ? 'Enter a valid Indian mobile number.' : null) ??
        validateField(skillTitle, 'Skill', 2, 120, true, true) ??
        validateField(experience, 'Experience', 10, 2000) ??
        (!consent ? 'Please confirm the accuracy declaration.' : null);
      if (err) {
        setStatusBanner({ text: err, isError: true });
        return;
      }
      setIsBusy(true);
      postResult(
        await skillgrahApi.submitLegacyMentorApplication({
          name: name.trim(),
          email: email.trim(),
          phone: phone.trim(),
          category: categoryName,
          skill: skillTitle.trim(),
          level,
          experience: experience.trim(),
          consent,
        })
      );
      setIsBusy(false);
    },
    [postResult]
  );

  const addAvailability = useCallback(
    async (skillId: string, level: string, weekday: string, start: string, end: string, format: string) => {
      const hasApprovedGrant = myGrants.some(
        (g) =>
          g.skillId === skillId &&
          g.level.toLowerCase() === level.toLowerCase() &&
          g.status === GrantStatusEnum.APPROVED
      );
      if (!hasApprovedGrant) {
        setStatusBanner({
          text: 'Blocked: You need a server-approved grant for this exact subject and level before publishing availability.',
          isError: true,
        });
        return;
      }
      setIsBusy(true);
      const res = await skillgrahApi.addAvailability({
        skill_id: skillId,
        level,
        weekday_label: weekday,
        start_time: start,
        end_time: end,
        format,
      });
      if (res.kind === 'success') {
        setMyAvailability((prev) => [...prev, res.data]);
        setStatusBanner({ text: 'Availability slot added on Flask.' });
      } else {
        postResult(res);
      }
      setIsBusy(false);
    },
    [myGrants, postResult]
  );

  const createBooking = useCallback(
    async (mentorId: number, skillId: string, level: string, format: string, slotLabel: string, note: string) => {
      setIsBusy(true);
      const res = await skillgrahApi.createBooking({
        mentor_id: mentorId,
        skill_id: skillId,
        level,
        format,
        slot_label: slotLabel,
        note,
      });
      postResult(res);
      if (res.kind === 'success') await loadAuthenticatedData(currentUser);
      setIsBusy(false);
    },
    [currentUser, loadAuthenticatedData, postResult]
  );

  const transitionBooking = useCallback(
    async (bookingId: number, target: BookingStatus, reason: string) => {
      if (reason.trim().length < 5) {
        setStatusBanner({ text: 'Please enter a short reason for this status change.', isError: true });
        return;
      }
      setIsBusy(true);
      const res = await skillgrahApi.transitionBooking(bookingId, target, reason);
      if (res.kind === 'success') {
        setStatusBanner({ text: `Booking updated to ${bookingStatusLabel(target)}.` });
        await loadAuthenticatedData(currentUser);
      } else {
        postResult(res);
      }
      setIsBusy(false);
    },
    [currentUser, loadAuthenticatedData, postResult]
  );

  const scheduleInterview = useCallback(
    async (applicationId: number, scheduledUtc: string, note: string) => {
      setIsBusy(true);
      postResult(await skillgrahApi.scheduleInterview(applicationId, scheduledUtc, note));
      await loadAdminData();
      setIsBusy(false);
    },
    [loadAdminData, postResult]
  );

  const evaluateInterview = useCallback(
    async (interviewId: number, rubric: InterviewRubric) => {
      setIsBusy(true);
      postResult(await skillgrahApi.submitInterviewEvaluation(interviewId, rubric));
      await loadAdminData();
      setIsBusy(false);
    },
    [loadAdminData, postResult]
  );

  const updateGrantDecision = useCallback(
    async (grantId: number, status: GrantStatus, reason: string) => {
      setIsBusy(true);
      postResult(await skillgrahApi.updateGrantDecision(grantId, status, reason));
      await loadAdminData();
      setIsBusy(false);
    },
    [loadAdminData, postResult]
  );

  const updateEnquiryStatus = useCallback(
    async (id: number, status: string, note: string) => {
      setIsBusy(true);
      postResult(await skillgrahApi.updateAdminEnquiryStatus(id, status, note));
      await loadAdminData();
      setIsBusy(false);
    },
    [loadAdminData, postResult]
  );

  const value: SkillgrahContextValue = {
    connectionMode,
    lastSyncMs,
    serverUrlInput,
    currentUser,
    categories,
    skills,
    filteredSkills,
    filter,
    publicMentors,
    savedMentors,
    pendingOutbox,
    notifications,
    myApplications,
    myGrants,
    myAvailability,
    bookings,
    enquiryStatusResult,
    adminOverview,
    adminApplications,
    adminGrants,
    adminEnquiries,
    adminSafetyReports,
    auditLogs,
    isBusy,
    statusBanner,
    dismissBanner,
    updateFilter,
    clearFilters,
    saveServerUrlAndSync,
    refreshCatalog,
    flushOutbox,
    discardOutboxItem,
    toggleSaveMentor,
    submitEnquiry,
    lookupEnquiryStatus,
    submitContact,
    submitSafetyReport,
    login,
    register,
    logout,
    requestPasswordReset,
    requestEmailVerification,
    submitGuardianConsent,
    submitMentorApplication,
    addAvailability,
    createBooking,
    transitionBooking,
    loadAdminData,
    scheduleInterview,
    evaluateInterview,
    updateGrantDecision,
    updateEnquiryStatus,
  };

  return <SkillgrahContext.Provider value={value}>{children}</SkillgrahContext.Provider>;
};

export function useSkillgrah(): SkillgrahContextValue {
  const ctx = useContext(SkillgrahContext);
  if (!ctx) throw new Error('useSkillgrah must be used inside SkillgrahProvider');
  return ctx;
}
