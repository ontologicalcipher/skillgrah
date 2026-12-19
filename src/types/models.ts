export enum UserRole {
  LEARNER = 'learner',
  // Maps legacy Flask backend 'trainer' role to user-facing 'Mentor' vocabulary
  MENTOR = 'trainer',
  ADMIN = 'admin',
}

export function userRoleLabel(role: UserRole): string {
  switch (role) {
    case UserRole.MENTOR:
      return 'Mentor';
    case UserRole.ADMIN:
      return 'Administrator';
    case UserRole.LEARNER:
    default:
      return 'Learner';
  }
}

export function userRoleFromApi(raw?: string | null): UserRole {
  switch ((raw ?? '').toLowerCase()) {
    case 'trainer':
    case 'mentor':
      return UserRole.MENTOR;
    case 'admin':
      return UserRole.ADMIN;
    default:
      return UserRole.LEARNER;
  }
}

export enum GrantStatus {
  PENDING = 'pending',
  UNDER_REVIEW = 'under_review',
  INTERVIEW_SCHEDULED = 'interview_scheduled',
  APPROVED = 'approved',
  REJECTED = 'rejected',
  SUSPENDED = 'suspended',
  REVOKED = 'revoked',
}

export function grantStatusLabel(status: GrantStatus): string {
  switch (status) {
    case GrantStatus.PENDING:
      return 'Pending';
    case GrantStatus.UNDER_REVIEW:
      return 'Under review';
    case GrantStatus.INTERVIEW_SCHEDULED:
      return 'Interview scheduled';
    case GrantStatus.APPROVED:
      return 'Approved';
    case GrantStatus.REJECTED:
      return 'Rejected';
    case GrantStatus.SUSPENDED:
      return 'Suspended';
    case GrantStatus.REVOKED:
      return 'Revoked';
  }
}

export function grantStatusFromApi(raw?: string | null): GrantStatus {
  const val = (raw ?? '').toLowerCase();
  const match = Object.values(GrantStatus).find((s) => s === val);
  return match ?? GrantStatus.PENDING;
}

export enum BookingStatus {
  REQUESTED = 'requested',
  CONFIRMED = 'confirmed',
  RESCHEDULED = 'rescheduled',
  COMPLETED = 'completed',
  CANCELLED_BY_LEARNER = 'cancelled_by_learner',
  CANCELLED_BY_MENTOR = 'cancelled_by_mentor',
  DISPUTED = 'disputed',
}

export function bookingStatusLabel(status: BookingStatus): string {
  switch (status) {
    case BookingStatus.REQUESTED:
      return 'Requested';
    case BookingStatus.CONFIRMED:
      return 'Confirmed';
    case BookingStatus.RESCHEDULED:
      return 'Rescheduled';
    case BookingStatus.COMPLETED:
      return 'Completed';
    case BookingStatus.CANCELLED_BY_LEARNER:
      return 'Cancelled by learner';
    case BookingStatus.CANCELLED_BY_MENTOR:
      return 'Cancelled by mentor';
    case BookingStatus.DISPUTED:
      return 'Disputed';
  }
}

export function bookingStatusFromApi(raw?: string | null): BookingStatus {
  const val = (raw ?? '').toLowerCase();
  const match = Object.values(BookingStatus).find((s) => s === val);
  return match ?? BookingStatus.REQUESTED;
}

export enum ConnectionMode {
  CONNECTED_LIVE = 'CONNECTED_LIVE',
  OFFLINE_CACHED = 'OFFLINE_CACHED',
  DEMO_PREVIEW = 'DEMO_PREVIEW',
}

export enum SyncState {
  SYNCED = 'Server-verified',
  CACHED = 'Cached',
  PENDING_SYNC = 'Pending sync',
  DEMO_ONLY = 'Demo preview only',
}

export interface Category {
  slug: string;
  name: string;
  blurb: string;
  syncState: SyncState;
}

export interface Skill {
  id: string;
  categorySlug: string;
  title: string;
  level: string;
  formats: string[];
  summary: string;
  outcomes: string[];
  prerequisites: string;
  durationHoursMin: number | null;
  durationHoursMax: number | null;
  syncState: SyncState;
}

export function formatSkillDuration(skill: Skill): string {
  const trimNum = (v: number) => (v % 1 === 0 ? String(Math.trunc(v)) : String(v));
  if (skill.durationHoursMin != null && skill.durationHoursMax != null) {
    return `${trimNum(skill.durationHoursMin)}–${trimNum(skill.durationHoursMax)} typical total learning hours`;
  }
  if (skill.durationHoursMin != null) {
    return `At least ${trimNum(skill.durationHoursMin)} typical total learning hours`;
  }
  if (skill.durationHoursMax != null) {
    return `Up to ${trimNum(skill.durationHoursMax)} typical total learning hours`;
  }
  return 'Duration: Not specified';
}

export interface PublicMentorSkillGrant {
  skillId: string;
  skillTitle: string;
  level: string;
  formats: string[];
  status: GrantStatus;
}

export interface PublicMentor {
  id: number;
  displayName: string;
  bio: string;
  city: string;
  grants: PublicMentorSkillGrant[];
  syncState: SyncState;
}

export function mentorIsApprovedFor(mentor: PublicMentor, skillId: string, level: string): boolean {
  return mentor.grants.some(
    (g) =>
      g.skillId === skillId &&
      g.level.toLowerCase() === level.toLowerCase() &&
      g.status === GrantStatus.APPROVED
  );
}

export interface SavedMentorRef {
  mentorId: number;
  displayName: string;
  city: string;
  savedAtMs: number;
}

export interface AuthUser {
  id: number;
  email: string;
  displayName: string;
  role: UserRole;
  emailVerified: boolean;
  isMinor: boolean;
  guardianConsentVerified: boolean;
  sessionVersion: number;
}

export interface MentorApplicationRecord {
  id: number;
  applicantName: string;
  skillId: string;
  skillTitle: string;
  level: string;
  categoryName: string;
  experience: string;
  evidenceFileName: string | null;
  status: GrantStatus;
  interviewScheduledAt: string | null;
  interviewNote: string | null;
  decisionRationale: string | null;
  updatedAt: string;
}

export interface InterviewRubric {
  practicalCompetence: number;
  subjectUnderstanding: number;
  communication: number;
  teachingAbility: number;
  safetyAndSuitability: number;
  evidenceSummary: string;
  rationale: string;
  outcome: GrantStatus;
}

export function isRubricValid(rubric: InterviewRubric): boolean {
  const scores = [
    rubric.practicalCompetence,
    rubric.subjectUnderstanding,
    rubric.communication,
    rubric.teachingAbility,
    rubric.safetyAndSuitability,
  ];
  return (
    scores.every((s) => s >= 1 && s <= 5) &&
    rubric.rationale.trim().length >= 10 &&
    (rubric.outcome === GrantStatus.APPROVED || rubric.outcome === GrantStatus.REJECTED)
  );
}

export interface MentorGrantRecord {
  id: number;
  mentorUserId: number;
  mentorName: string;
  skillId: string;
  skillTitle: string;
  level: string;
  status: GrantStatus;
  rationale: string;
  grantedByEmail: string | null;
  updatedAt: string;
}

export interface AvailabilitySlot {
  id: number;
  skillId: string;
  skillTitle: string;
  level: string;
  weekdayLabel: string;
  startTime: string;
  endTime: string;
  format: string;
}

export interface BookingStatusEvent {
  oldStatus: string | null;
  newStatus: string;
  changedBy: string;
  note: string;
  createdAt: string;
}

export interface BookingRecord {
  id: number;
  reference: string;
  skillId: string;
  skillTitle: string;
  level: string;
  mentorName: string;
  learnerName: string;
  format: string;
  slotLabel: string;
  status: BookingStatus;
  paymentMode: string;
  updatedAt: string;
  history: BookingStatusEvent[];
}

export interface AuditLogEntry {
  id: number;
  actorEmail: string;
  action: string;
  targetLabel: string;
  oldState: string | null;
  newState: string | null;
  reason: string;
  createdAt: string;
}

export interface EnquiryRecord {
  id: number;
  reference: string;
  skillTitle: string;
  learnerName: string;
  format: string;
  location: string | null;
  message: string | null;
  status: string;
  createdAt: string;
}

export interface SafetyReportRecord {
  id: number;
  category: string;
  targetLabel: string;
  description: string;
  status: string;
  createdAt: string;
}

export interface NotificationItem {
  id: number;
  title: string;
  message: string;
  createdAt: string;
  isRead: boolean;
}

export interface PendingOutboxItem {
  id: number;
  type: 'enquiry' | 'contact' | 'safety_report';
  summary: string;
  payloadJson: string;
  createdAtMs: number;
  lastError: string | null;
}

export interface AdminOverview {
  newEnquiries: number;
  pendingApplications: number;
  publishedSkills: number;
  activeMentors: number;
  openSafetyReports: number;
  contactMessages: number;
}

export interface StatusMessage {
  text: string;
  isError?: boolean;
  isWarning?: boolean;
}

export interface ExploreFilterState {
  query: string;
  categorySlug: string;
  level: string;
  format: string;
  duration: '' | 'under-5' | '5-20' | 'over-20';
}

export const EMPTY_FILTER: ExploreFilterState = {
  query: '',
  categorySlug: '',
  level: '',
  format: '',
  duration: '',
};

/** Read-only official SKILLGRAH catalogue seed parity for Demo Preview when unconfigured. */
export const OFFICIAL_CATALOG_SEED: { categories: Category[]; skills: Skill[] } = {
  categories: [
    {
      slug: 'technology',
      name: 'Technology & Computers',
      blurb: 'Use computers confidently, from everyday tools to first steps in coding.',
      syncState: SyncState.DEMO_ONLY,
    },
    {
      slug: 'creative',
      name: 'Creative & Design',
      blurb: 'Draw, design, edit and make things people want to look at.',
      syncState: SyncState.DEMO_ONLY,
    },
    {
      slug: 'life-skills',
      name: 'Practical Life Skills',
      blurb: 'Cooking, repairs, organisation and other skills for running your own life.',
      syncState: SyncState.DEMO_ONLY,
    },
    {
      slug: 'communication',
      name: 'Communication & Languages',
      blurb: 'Speak, write and present clearly in the languages you need.',
      syncState: SyncState.DEMO_ONLY,
    },
    {
      slug: 'business',
      name: 'Entrepreneurship & Business',
      blurb: 'Turn an idea into something that earns, and learn how to run it.',
      syncState: SyncState.DEMO_ONLY,
    },
    {
      slug: 'science',
      name: 'Science & Experiments',
      blurb: 'Hands-on experiments that explain how the world works.',
      syncState: SyncState.DEMO_ONLY,
    },
    {
      slug: 'finance',
      name: 'Financial Literacy',
      blurb: 'Budgeting, saving and understanding money decisions.',
      syncState: SyncState.DEMO_ONLY,
    },
  ],
  skills: [
    {
      id: 'computer-basics',
      categorySlug: 'technology',
      title: 'Computer basics',
      level: 'Beginner',
      formats: ['Home', 'Online'],
      summary: 'Files, internet, email and everyday software.',
      outcomes: ['Manage files and folders', 'Use email and web safely', 'Write and format a document'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'intro-python',
      categorySlug: 'technology',
      title: 'Introduction to Python',
      level: 'Beginner',
      formats: ['Home', 'Online'],
      summary: 'Write your first programs and understand how code works.',
      outcomes: ['Write programs with variables and loops', 'Read and fix simple errors', 'Build one small project'],
      prerequisites: 'Basic computer use',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'graphic-design',
      categorySlug: 'creative',
      title: 'Graphic design fundamentals',
      level: 'Beginner',
      formats: ['Home', 'Online'],
      summary: 'Layout, colour and type for posters and social posts.',
      outcomes: ['Apply colour and typography rules', 'Design a poster', 'Export files for print and web'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'sketching',
      categorySlug: 'creative',
      title: 'Sketching and drawing',
      level: 'Beginner',
      formats: ['Home'],
      summary: 'Observation, shading and composition with pencil.',
      outcomes: ['Draw from observation', 'Shade form and light', 'Complete a portfolio sheet'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'home-cooking',
      categorySlug: 'life-skills',
      title: 'Everyday home cooking',
      level: 'Beginner',
      formats: ['Home'],
      summary: 'Planning and cooking balanced meals safely.',
      outcomes: ['Use knives and stove safely', 'Cook five core dishes', 'Plan a weekly menu'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'basic-repairs',
      categorySlug: 'life-skills',
      title: 'Basic home repairs',
      level: 'Beginner',
      formats: ['Home'],
      summary: 'Fix common household problems with simple tools.',
      outcomes: ['Choose the right tools', 'Fix leaks, hinges and fittings', 'Know when to call a professional'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'spoken-english',
      categorySlug: 'communication',
      title: 'Spoken English',
      level: 'Beginner',
      formats: ['Home', 'Online'],
      summary: 'Build fluency and confidence in conversation.',
      outcomes: ['Hold everyday conversations', 'Improve pronunciation', 'Introduce yourself in interviews'],
      prerequisites: 'Basic reading ability',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'public-speaking',
      categorySlug: 'communication',
      title: 'Public speaking',
      level: 'Intermediate',
      formats: ['Home', 'Online'],
      summary: 'Structure and deliver talks with confidence.',
      outcomes: ['Structure a short talk', 'Control pace and nerves', 'Deliver a 5-minute presentation'],
      prerequisites: 'Comfort in one language',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'business-basics',
      categorySlug: 'business',
      title: 'Starting a small business',
      level: 'Beginner',
      formats: ['Home', 'Online'],
      summary: 'Test an idea, price it and find first customers.',
      outcomes: ['Validate an idea cheaply', 'Set a price', 'Write a one-page plan'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'marketing-basics',
      categorySlug: 'business',
      title: 'Marketing for small businesses',
      level: 'Intermediate',
      formats: ['Online'],
      summary: 'Reach customers with simple, low-cost channels.',
      outcomes: ['Define a target customer', 'Plan a month of content', 'Track what works'],
      prerequisites: 'A business or idea',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'home-science',
      categorySlug: 'science',
      title: 'Home science experiments',
      level: 'Beginner',
      formats: ['Home'],
      summary: 'Safe experiments using household materials.',
      outcomes: ['Run and record an experiment', 'Form and test a hypothesis', 'Explain results in plain words'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'electronics-intro',
      categorySlug: 'science',
      title: 'Electronics for beginners',
      level: 'Intermediate',
      formats: ['Home'],
      summary: 'Circuits, components and a first working project.',
      outcomes: ['Read a simple circuit diagram', 'Build a working circuit', 'Use a multimeter'],
      prerequisites: 'Basic arithmetic',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'budgeting',
      categorySlug: 'finance',
      title: 'Personal budgeting',
      level: 'Beginner',
      formats: ['Home', 'Online'],
      summary: 'Track money and build a budget that works.',
      outcomes: ['Track income and spending', 'Build a monthly budget', 'Set a savings goal'],
      prerequisites: 'None',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
    {
      id: 'investing-intro',
      categorySlug: 'finance',
      title: 'Introduction to saving and investing',
      level: 'Intermediate',
      formats: ['Online'],
      summary: 'How savings, interest and risk work.',
      outcomes: ['Explain interest and inflation', 'Compare savings options', 'Spot common scams'],
      prerequisites: 'Basic arithmetic',
      durationHoursMin: null,
      durationHoursMax: null,
      syncState: SyncState.DEMO_ONLY,
    },
  ],
};

export const APP_STRINGS = {
  appName: 'SKILLGRAH',
  tagline: 'Skills at your home.',
  launchLocation: 'Launching first in Indore, Madhya Pradesh.',
  logoAlt: 'SKILLGRAH — Skills at your home.',
  emblemAlt: 'SKILLGRAH emblem',
  legalPlaceholder:
    'Placeholder for legal review. This text has not been written or reviewed by a lawyer and must be replaced before launch.',
};
