import React, { useCallback, useEffect, useState } from 'react';
import {
  BookOpen,
  Calendar,
  ExternalLink,
  FileSpreadsheet,
  FileText,
  FolderPlus,
  HardDrive,
  Link2,
  Loader2,
  LogOut,
  NotebookPen,
  Plus,
  Presentation,
  RefreshCw,
  Trash2,
  Video,
} from 'lucide-react';
import { type User } from 'firebase/auth';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { GoogleSignInButton } from '../components/GoogleSignInButton';
import {
  getAccessToken,
  googleLogout,
  googleSignIn,
  subscribeGoogleAuth,
} from '../lib/firebase';
import {
  type CloudSavedMentor,
  type CloudStudyNote,
  type CloudWorkspaceLink,
  deleteStudyNote,
  deleteWorkspaceLink,
  listSavedMentorsCloud,
  listStudyNotes,
  listWorkspaceLinks,
  saveStudyNote,
  saveWorkspaceLink,
  updateStudyNote,
  upsertUserProfile,
  type WorkspaceServiceKind,
} from '../services/firestoreService';
import {
  addBlankSlide,
  appendGoogleDocText,
  appendSheetRow,
  type CalendarEventItem,
  type ClassroomAnnouncementItem,
  type ClassroomCourseItem,
  createCalendarEvent,
  createCourseAnnouncement,
  createDriveFolder,
  createGoogleDoc,
  createMeetSpace,
  createPresentation,
  createSpreadsheet,
  deleteCalendarEvent,
  deleteDriveFile,
  type DriveFileItem,
  getGoogleDoc,
  getPresentation,
  getSpreadsheetMetadata,
  type GoogleDocSummary,
  listClassroomCourses,
  listCourseAnnouncements,
  listDriveFiles,
  listUpcomingCalendarEvents,
  type MeetSpaceSummary,
  openGooglePicker,
  readSheetValues,
  type SheetMetadata,
  type SlidesSummary,
  WorkspaceAuthError,
} from '../services/workspaceApi';
import { type Skill } from '../types/models';

type WorkspaceTab =
  | 'overview'
  | 'drive'
  | 'docs'
  | 'sheets'
  | 'slides'
  | 'meet'
  | 'calendar'
  | 'classroom'
  | 'notes';

interface PendingConfirmation {
  title: string;
  description: string;
  confirmLabel: string;
  destructive?: boolean;
  action: () => Promise<void>;
}

const SERVICE_TABS: Array<{
  id: WorkspaceTab;
  label: string;
  Icon: React.FC<{ className?: string }>;
}> = [
  { id: 'overview', label: 'Saved Links', Icon: Link2 },
  { id: 'drive', label: 'Drive', Icon: HardDrive },
  { id: 'docs', label: 'Docs', Icon: FileText },
  { id: 'sheets', label: 'Sheets', Icon: FileSpreadsheet },
  { id: 'slides', label: 'Slides', Icon: Presentation },
  { id: 'meet', label: 'Meet', Icon: Video },
  { id: 'calendar', label: 'Calendar', Icon: Calendar },
  { id: 'classroom', label: 'Classroom', Icon: BookOpen },
  { id: 'notes', label: 'Notes', Icon: NotebookPen },
];

const SERVICE_LABELS: Record<WorkspaceServiceKind, string> = {
  drive: 'Drive',
  docs: 'Docs',
  sheets: 'Sheets',
  slides: 'Slides',
  meet: 'Meet',
  calendar: 'Calendar',
  classroom: 'Classroom',
};

function formatDateTime(isoOrMs: string | number): string {
  if (!isoOrMs) return '';
  const d = new Date(isoOrMs);
  if (Number.isNaN(d.getTime())) return String(isoOrMs);
  return d.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function defaultStartEndLocal(): { start: string; end: string } {
  const startDate = new Date(Date.now() + 60 * 60 * 1000);
  startDate.setMinutes(0, 0, 0);
  const endDate = new Date(startDate.getTime() + 60 * 60 * 1000);
  const toLocalInput = (d: Date) => {
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
  };
  return { start: toLocalInput(startDate), end: toLocalInput(endDate) };
}

interface WorkspaceScreenProps {
  skills: Skill[];
}

export const WorkspaceScreen: React.FC<WorkspaceScreenProps> = ({ skills }) => {
  const [authChecking, setAuthChecking] = useState(true);
  const [googleUser, setGoogleUser] = useState<User | null>(null);
  const [hasToken, setHasToken] = useState(Boolean(getAccessToken()));
  const [activeTab, setActiveTab] = useState<WorkspaceTab>('overview');
  const [isSigningIn, setIsSigningIn] = useState(false);
  const [isBusy, setIsBusy] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [reauthNeeded, setReauthNeeded] = useState(false);
  const [pendingConfirm, setPendingConfirm] = useState<PendingConfirmation | null>(null);

  // Cloud Firestore state
  const [savedLinks, setSavedLinks] = useState<CloudWorkspaceLink[]>([]);
  const [notes, setNotes] = useState<CloudStudyNote[]>([]);
  const [cloudMentors, setCloudMentors] = useState<CloudSavedMentor[]>([]);
  const [noteTitle, setNoteTitle] = useState('');
  const [noteContent, setNoteContent] = useState('');
  const [noteSkillId, setNoteSkillId] = useState('');
  const [editingNoteId, setEditingNoteId] = useState<string | null>(null);

  // Drive state
  const [driveFiles, setDriveFiles] = useState<DriveFileItem[]>([]);
  const [newFolderName, setNewFolderName] = useState('');

  // Docs state
  const [docTitle, setDocTitle] = useState('');
  const [docIdInput, setDocIdInput] = useState('');
  const [activeDoc, setActiveDoc] = useState<GoogleDocSummary | null>(null);
  const [docAppendText, setDocAppendText] = useState('');

  // Sheets state
  const [sheetTitle, setSheetTitle] = useState('');
  const [sheetIdInput, setSheetIdInput] = useState('');
  const [activeSheet, setActiveSheet] = useState<SheetMetadata | null>(null);
  const [selectedSheetTab, setSelectedSheetTab] = useState('');
  const [sheetRows, setSheetRows] = useState<string[][]>([]);
  const [newRowInput, setNewRowInput] = useState('');

  // Slides state
  const [slidesTitle, setSlidesTitle] = useState('');
  const [slidesIdInput, setSlidesIdInput] = useState('');
  const [activeSlides, setActiveSlides] = useState<SlidesSummary | null>(null);

  // Meet state
  const [meetSpaces, setMeetSpaces] = useState<MeetSpaceSummary[]>([]);

  // Calendar state
  const [events, setEvents] = useState<CalendarEventItem[]>([]);
  const defaults = defaultStartEndLocal();
  const [eventSummary, setEventSummary] = useState('');
  const [eventDesc, setEventDesc] = useState('');
  const [eventStart, setEventStart] = useState(defaults.start);
  const [eventEnd, setEventEnd] = useState(defaults.end);

  // Classroom state
  const [courses, setCourses] = useState<ClassroomCourseItem[]>([]);
  const [selectedCourseId, setSelectedCourseId] = useState('');
  const [announcements, setAnnouncements] = useState<ClassroomAnnouncementItem[]>([]);
  const [announcementText, setAnnouncementText] = useState('');

  const clearFeedback = () => {
    setErrorMsg(null);
    setSuccessMsg(null);
  };

  const handleError = useCallback((err: unknown) => {
    if (err instanceof WorkspaceAuthError) {
      setReauthNeeded(true);
      setHasToken(false);
      setErrorMsg(err.message);
      return;
    }
    const raw = err instanceof Error ? err.message : String(err);
    try {
      const parsed = JSON.parse(raw) as { error?: string };
      setErrorMsg(parsed.error || raw);
    } catch {
      setErrorMsg(raw);
    }
  }, []);

  const loadCloudData = useCallback(async () => {
    try {
      await upsertUserProfile();
      const [linksData, notesData, mentorsData] = await Promise.all([
        listWorkspaceLinks(),
        listStudyNotes(),
        listSavedMentorsCloud(),
      ]);
      setSavedLinks(linksData);
      setNotes(notesData);
      setCloudMentors(mentorsData);
    } catch (err) {
      handleError(err);
    }
  }, [handleError]);

  useEffect(() => {
    const unsub = subscribeGoogleAuth((user, token) => {
      setGoogleUser(user);
      setHasToken(Boolean(token));
      setAuthChecking(false);
      if (user) {
        setReauthNeeded(!token);
        void loadCloudData();
      } else {
        setSavedLinks([]);
        setNotes([]);
        setCloudMentors([]);
        setDriveFiles([]);
        setEvents([]);
        setCourses([]);
        setAnnouncements([]);
        setMeetSpaces([]);
      }
    });
    return unsub;
  }, [loadCloudData]);

  const handleSignIn = async () => {
    clearFeedback();
    setIsSigningIn(true);
    try {
      await googleSignIn();
      setReauthNeeded(false);
      setSuccessMsg('Connected to Google Workspace and cloud sync.');
    } catch (err) {
      handleError(err);
    } finally {
      setIsSigningIn(false);
    }
  };

  const handleSignOut = async () => {
    clearFeedback();
    await googleLogout();
    setReauthNeeded(false);
  };

  const requestConfirm = (config: PendingConfirmation) => {
    setPendingConfirm(config);
  };

  const executeConfirmed = async () => {
    if (!pendingConfirm) return;
    setIsBusy(true);
    clearFeedback();
    try {
      await pendingConfirm.action();
      setPendingConfirm(null);
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  };

  const pinToCloud = async (
    workspaceService: WorkspaceServiceKind,
    externalId: string,
    title: string,
    url: string,
    note?: string
  ) => {
    if (!url.startsWith('https://')) {
      setErrorMsg('Cannot save link: URL must use HTTPS.');
      return;
    }
    setIsBusy(true);
    clearFeedback();
    try {
      const saved = await saveWorkspaceLink({
        workspaceService,
        externalId,
        title,
        url,
        note,
      });
      setSavedLinks((prev) => [saved, ...prev]);
      setSuccessMsg(`Saved "${saved.title}" to your synced links.`);
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  };

  // --- Drive actions ---
  const loadDrive = useCallback(async () => {
    if (!getAccessToken()) {
      setReauthNeeded(true);
      return;
    }
    setIsBusy(true);
    clearFeedback();
    try {
      setDriveFiles(await listDriveFiles(25));
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  }, [handleError]);

  const handlePickDriveFile = async () => {
    clearFeedback();
    try {
      await openGooglePicker((file) => {
        void (async () => {
          const safeUrl = file.url.startsWith('https://')
            ? file.url
            : `https://drive.google.com/file/d/${encodeURIComponent(file.id)}/view`;
          let kind: WorkspaceServiceKind = 'drive';
          if (file.mimeType.includes('document')) {
            kind = 'docs';
            setDocIdInput(file.id);
          } else if (file.mimeType.includes('spreadsheet')) {
            kind = 'sheets';
            setSheetIdInput(file.id);
          } else if (file.mimeType.includes('presentation')) {
            kind = 'slides';
            setSlidesIdInput(file.id);
          }
          await pinToCloud(kind, file.id, file.name, safeUrl, 'Selected via Google Picker');
        })();
      });
    } catch (err) {
      handleError(err);
    }
  };

  // --- Sheets actions ---
  const handleLoadSheet = async (id: string) => {
    const cleaned = id.trim();
    if (!cleaned) return;
    setIsBusy(true);
    clearFeedback();
    try {
      const meta = await getSpreadsheetMetadata(cleaned);
      setActiveSheet(meta);
      const firstTab = meta.sheetNames[0] ?? '';
      setSelectedSheetTab(firstTab);
      if (firstTab) {
        setSheetRows(await readSheetValues(meta.spreadsheetId, firstTab));
      } else {
        setSheetRows([]);
      }
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  };

  const handleChangeSheetTab = async (tabName: string) => {
    setSelectedSheetTab(tabName);
    if (!activeSheet || !tabName) return;
    setIsBusy(true);
    clearFeedback();
    try {
      setSheetRows(await readSheetValues(activeSheet.spreadsheetId, tabName));
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  };

  // --- Calendar actions ---
  const loadCalendar = useCallback(async () => {
    if (!getAccessToken()) {
      setReauthNeeded(true);
      return;
    }
    setIsBusy(true);
    clearFeedback();
    try {
      setEvents(await listUpcomingCalendarEvents(15));
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  }, [handleError]);

  // --- Classroom actions ---
  const loadClassroom = useCallback(async () => {
    if (!getAccessToken()) {
      setReauthNeeded(true);
      return;
    }
    setIsBusy(true);
    clearFeedback();
    try {
      const list = await listClassroomCourses(20);
      setCourses(list);
      if (list.length > 0 && !selectedCourseId) {
        setSelectedCourseId(list[0].id);
        setAnnouncements(await listCourseAnnouncements(list[0].id));
      }
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  }, [handleError, selectedCourseId]);

  const handleSelectCourse = async (courseId: string) => {
    setSelectedCourseId(courseId);
    if (!courseId) return;
    setIsBusy(true);
    clearFeedback();
    try {
      setAnnouncements(await listCourseAnnouncements(courseId));
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  };

  // Auto-load live data when switching to Workspace tabs with an active token
  useEffect(() => {
    if (!hasToken) return;
    if (activeTab === 'drive' && driveFiles.length === 0) {
      void loadDrive();
    } else if (activeTab === 'calendar' && events.length === 0) {
      void loadCalendar();
    } else if (activeTab === 'classroom' && courses.length === 0) {
      void loadClassroom();
    }
  }, [activeTab, hasToken, driveFiles.length, events.length, courses.length, loadDrive, loadCalendar, loadClassroom]);

  // --- Notes actions ---
  const handleSaveNote = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!noteTitle.trim() || !noteContent.trim()) {
      setErrorMsg('Enter both a title and content for your note.');
      return;
    }
    setIsBusy(true);
    clearFeedback();
    try {
      if (editingNoteId) {
        await updateStudyNote(editingNoteId, {
          title: noteTitle,
          content: noteContent,
          skillId: noteSkillId || undefined,
        });
        setNotes((prev) =>
          prev.map((n) =>
            n.id === editingNoteId
              ? {
                  ...n,
                  title: noteTitle.trim(),
                  content: noteContent.trim(),
                  skillId: noteSkillId || undefined,
                  updatedAtMs: Date.now(),
                }
              : n
          )
        );
        setSuccessMsg('Study note updated.');
      } else {
        const created = await saveStudyNote({
          title: noteTitle,
          content: noteContent,
          skillId: noteSkillId || undefined,
        });
        setNotes((prev) => [created, ...prev]);
        setSuccessMsg('Study note saved to cloud.');
      }
      setNoteTitle('');
      setNoteContent('');
      setNoteSkillId('');
      setEditingNoteId(null);
    } catch (err) {
      handleError(err);
    } finally {
      setIsBusy(false);
    }
  };

  if (authChecking) {
    return (
      <div className="max-w-5xl mx-auto px-4 md:px-8 py-16 flex items-center justify-center">
        <Loader2 className="w-6 h-6 animate-spin text-brand-purple" />
        <span className="ml-3 text-sm text-muted-ink">Checking Google session...</span>
      </div>
    );
  }

  if (!googleUser) {
    return (
      <div className="max-w-3xl mx-auto px-4 md:px-8 py-10 md:py-16">
        <div className="bg-soft-surface border border-border-line rounded-2xl p-6 md:p-10 space-y-6">
          <div className="space-y-2">
            <h1 className="font-editorial text-3xl font-semibold text-deep-navy">
              Google Workspace & Cloud Sync
            </h1>
            <p className="text-sm md:text-base text-muted-ink leading-relaxed max-w-2xl">
              Connect your Google account to manage learning files, mentoring notes, live sessions,
              and schedules directly inside SKILLGRAH. Your saved links, notes, and bookmarked
              mentors stay synced across devices.
            </p>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {[
              { name: 'Drive & Picker', Icon: HardDrive },
              { name: 'Docs', Icon: FileText },
              { name: 'Sheets', Icon: FileSpreadsheet },
              { name: 'Slides', Icon: Presentation },
              { name: 'Meet', Icon: Video },
              { name: 'Calendar', Icon: Calendar },
              { name: 'Classroom', Icon: BookOpen },
              { name: 'Cloud Notes', Icon: NotebookPen },
            ].map(({ name, Icon }) => (
              <div
                key={name}
                className="flex items-center gap-2.5 p-3 rounded-xl bg-warm-paper border border-border-line text-sm font-medium text-deep-navy"
              >
                <Icon className="w-4 h-4 text-brand-purple shrink-0" />
                <span className="truncate">{name}</span>
              </div>
            ))}
          </div>

          {errorMsg && (
            <div className="p-3 rounded-lg bg-status-danger-bg border border-status-danger/20 text-sm text-status-danger">
              {errorMsg}
            </div>
          )}

          <div className="pt-2 flex flex-wrap items-center gap-4">
            <GoogleSignInButton
              label={isSigningIn ? 'Connecting...' : 'Sign in with Google'}
              onClick={() => void handleSignIn()}
              disabled={isSigningIn}
            />
            <span className="text-xs text-muted-ink">
              Access tokens stay strictly in memory for this tab session.
            </span>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="max-w-6xl mx-auto px-4 md:px-8 py-6 md:py-8 space-y-6">
      {/* Header */}
      <header className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 border-b border-border-line pb-5">
        <div>
          <h1 className="font-editorial text-2xl md:text-3xl font-semibold text-deep-navy">
            Workspace & Cloud Sync
          </h1>
          <p className="mt-1 text-sm text-muted-ink">
            Signed in as <span className="font-medium text-deep-navy">{googleUser.email}</span>
          </p>
        </div>

        <div className="flex items-center gap-2.5 flex-wrap">
          {reauthNeeded && (
            <GoogleSignInButton
              label="Reconnect Google Workspace"
              onClick={() => void handleSignIn()}
              disabled={isSigningIn}
            />
          )}
          <button
            type="button"
            onClick={() => void handleSignOut()}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg border border-border-line bg-soft-surface text-sm font-medium text-deep-navy hover:bg-subtle-surface cursor-pointer"
          >
            <LogOut className="w-4 h-4" />
            <span>Sign out</span>
          </button>
        </div>
      </header>

      {/* Banners */}
      {reauthNeeded && !errorMsg && (
        <div className="p-3.5 rounded-xl bg-status-warning-bg border border-status-warning/25 text-sm text-status-warning flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <span>
            Cloud-synced notes and saved links are available. Reconnect Google Workspace to load
            live Drive, Docs, Sheets, Slides, Meet, Calendar, or Classroom data.
          </span>
          <button
            type="button"
            onClick={() => void handleSignIn()}
            className="px-3.5 py-1.5 rounded-lg bg-brand-purple text-white text-xs font-semibold shrink-0 cursor-pointer"
          >
            Reconnect
          </button>
        </div>
      )}

      {errorMsg && (
        <div className="p-3.5 rounded-xl bg-status-danger-bg border border-status-danger/25 text-sm text-status-danger flex items-center justify-between gap-3">
          <span>{errorMsg}</span>
          <button
            type="button"
            onClick={() => setErrorMsg(null)}
            className="text-xs underline shrink-0 cursor-pointer"
          >
            Dismiss
          </button>
        </div>
      )}

      {successMsg && (
        <div className="p-3.5 rounded-xl bg-status-success-bg border border-status-success/25 text-sm text-status-success flex items-center justify-between gap-3">
          <span>{successMsg}</span>
          <button
            type="button"
            onClick={() => setSuccessMsg(null)}
            className="text-xs underline shrink-0 cursor-pointer"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Service Tabs */}
      <nav
        aria-label="Workspace services"
        className="flex items-center gap-1.5 overflow-x-auto no-scrollbar pb-1 border-b border-border-line"
      >
        {SERVICE_TABS.map(({ id, label, Icon }) => {
          const active = activeTab === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => {
                clearFeedback();
                setActiveTab(id);
              }}
              className={`inline-flex items-center gap-1.5 px-3.5 py-2 rounded-t-lg text-sm font-medium whitespace-nowrap border-b-2 transition-colors cursor-pointer ${
                active
                  ? 'border-brand-purple text-brand-purple bg-brand-purple-soft/50'
                  : 'border-transparent text-muted-ink hover:text-deep-navy hover:bg-subtle-surface/70'
              }`}
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span>{label}</span>
            </button>
          );
        })}
      </nav>

      {/* --- Tab: Overview / Saved Links --- */}
      {activeTab === 'overview' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div className="bg-soft-surface border border-border-line rounded-xl p-4">
              <p className="text-xs font-medium text-muted-ink uppercase tracking-wide">
                Saved Workspace Links
              </p>
              <p className="mt-1 font-editorial text-2xl font-semibold text-deep-navy">
                {savedLinks.length}
              </p>
            </div>
            <div className="bg-soft-surface border border-border-line rounded-xl p-4">
              <p className="text-xs font-medium text-muted-ink uppercase tracking-wide">
                Synced Study Notes
              </p>
              <p className="mt-1 font-editorial text-2xl font-semibold text-deep-navy">
                {notes.length}
              </p>
            </div>
            <div className="bg-soft-surface border border-border-line rounded-xl p-4">
              <p className="text-xs font-medium text-muted-ink uppercase tracking-wide">
                Cloud-Saved Mentors
              </p>
              <p className="mt-1 font-editorial text-2xl font-semibold text-deep-navy">
                {cloudMentors.length}
              </p>
            </div>
          </div>

          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <div className="flex items-center justify-between gap-3">
              <h2 className="font-editorial text-xl font-semibold text-deep-navy">
                Pinned Google Workspace Resources
              </h2>
              <button
                type="button"
                onClick={() => void loadCloudData()}
                className="inline-flex items-center gap-1.5 text-xs font-medium text-brand-purple hover:underline cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                Refresh
              </button>
            </div>

            {savedLinks.length === 0 ? (
              <p className="text-sm text-muted-ink py-6 text-center">
                No resources pinned yet. Pick a file from Drive or create a Doc, Sheet, Slides deck,
                Meet room, or Calendar event and pin it here.
              </p>
            ) : (
              <ul className="divide-y divide-border-line">
                {savedLinks.map((item) => (
                  <li
                    key={item.id}
                    className="py-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2"
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-2">
                        <span className="text-xs font-semibold uppercase tracking-wide text-brand-purple">
                          {SERVICE_LABELS[item.workspaceService]}
                        </span>
                        <a
                          href={item.url}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="font-medium text-sm text-deep-navy hover:text-brand-purple truncate inline-flex items-center gap-1"
                        >
                          <span className="truncate">{item.title}</span>
                          <ExternalLink className="w-3.5 h-3.5 shrink-0" />
                        </a>
                      </div>
                      {item.note && (
                        <p className="text-xs text-muted-ink mt-0.5 truncate">{item.note}</p>
                      )}
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        requestConfirm({
                          title: 'Remove saved link?',
                          description: `Remove "${item.title}" from your synced SKILLGRAH links. The original file in Google Workspace will not be deleted.`,
                          confirmLabel: 'Remove link',
                          destructive: true,
                          action: async () => {
                            await deleteWorkspaceLink(item.id);
                            setSavedLinks((prev) => prev.filter((l) => l.id !== item.id));
                            setSuccessMsg('Removed link from cloud sync.');
                          },
                        })
                      }
                      className="p-1.5 rounded text-muted-ink hover:text-status-danger hover:bg-status-danger-bg self-end sm:self-center cursor-pointer"
                      aria-label={`Remove ${item.title}`}
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      )}

      {/* --- Tab: Drive & Picker --- */}
      {activeTab === 'drive' && (
        <div className="space-y-5">
          <div className="bg-soft-surface border border-border-line rounded-xl p-5 flex flex-col md:flex-row md:items-center md:justify-between gap-4">
            <div className="flex flex-wrap items-center gap-2.5">
              <button
                type="button"
                onClick={() => void handlePickDriveFile()}
                disabled={isBusy || !hasToken}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold hover:bg-brand-purple-pressed cursor-pointer disabled:opacity-60"
              >
                <HardDrive className="w-4 h-4" />
                Pick from Google Drive
              </button>
              <button
                type="button"
                onClick={() => void loadDrive()}
                disabled={isBusy || !hasToken}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg border border-border-line text-sm font-medium text-deep-navy hover:bg-subtle-surface cursor-pointer disabled:opacity-60"
              >
                <RefreshCw className="w-4 h-4" />
                Refresh
              </button>
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!newFolderName.trim()) return;
                const folderName = newFolderName.trim();
                requestConfirm({
                  title: 'Create Drive folder?',
                  description: `Create a new folder named "${folderName}" in your Google Drive.`,
                  confirmLabel: 'Create folder',
                  action: async () => {
                    const created = await createDriveFolder(folderName);
                    setDriveFiles((prev) => [created, ...prev]);
                    setNewFolderName('');
                    setSuccessMsg(`Created folder "${created.name}".`);
                  },
                });
              }}
              className="flex items-center gap-2"
            >
              <input
                type="text"
                value={newFolderName}
                onChange={(e) => setNewFolderName(e.target.value)}
                placeholder="New folder name"
                className="px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm text-deep-navy focus:outline-none focus:border-brand-purple"
              />
              <button
                type="submit"
                disabled={isBusy || !hasToken || !newFolderName.trim()}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-deep-navy text-white text-sm font-medium hover:bg-deep-navy-soft cursor-pointer disabled:opacity-60"
              >
                <FolderPlus className="w-4 h-4" />
                Create
              </button>
            </form>
          </div>

          <section className="bg-soft-surface border border-border-line rounded-xl p-5">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy mb-3">
              Recent Drive Files
            </h2>
            {isBusy && driveFiles.length === 0 ? (
              <div className="py-8 flex justify-center text-sm text-muted-ink">
                <Loader2 className="w-5 h-5 animate-spin mr-2" /> Loading Drive files...
              </div>
            ) : driveFiles.length === 0 ? (
              <p className="py-6 text-sm text-muted-ink text-center">
                No files loaded yet. Click Refresh or pick a file using Google Picker.
              </p>
            ) : (
              <ul className="divide-y divide-border-line">
                {driveFiles.map((file) => {
                  const link =
                    file.webViewLink ??
                    `https://drive.google.com/file/d/${encodeURIComponent(file.id)}/view`;
                  return (
                    <li
                      key={file.id}
                      className="py-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2"
                    >
                      <div className="min-w-0">
                        <a
                          href={link}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="text-sm font-medium text-deep-navy hover:text-brand-purple inline-flex items-center gap-1.5 truncate"
                        >
                          <span className="truncate">{file.name}</span>
                          <ExternalLink className="w-3.5 h-3.5 shrink-0" />
                        </a>
                        <p className="text-xs text-muted-ink mt-0.5">
                          {file.mimeType.replace('application/vnd.google-apps.', 'Google ')}
                          {file.modifiedTime ? ` · Modified ${formatDateTime(file.modifiedTime)}` : ''}
                        </p>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() => void pinToCloud('drive', file.id, file.name, link)}
                          className="px-2.5 py-1 rounded border border-border-line text-xs font-medium text-deep-navy hover:bg-subtle-surface cursor-pointer"
                        >
                          Pin link
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            requestConfirm({
                              title: 'Delete Drive file?',
                              description: `Permanently delete "${file.name}" from Google Drive? This action cannot be undone.`,
                              confirmLabel: 'Delete file',
                              destructive: true,
                              action: async () => {
                                await deleteDriveFile(file.id);
                                setDriveFiles((prev) => prev.filter((f) => f.id !== file.id));
                                setSuccessMsg(`Deleted "${file.name}".`);
                              },
                            })
                          }
                          className="p-1.5 rounded text-muted-ink hover:text-status-danger hover:bg-status-danger-bg cursor-pointer"
                          aria-label={`Delete ${file.name}`}
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>
        </div>
      )}

      {/* --- Tab: Docs --- */}
      {activeTab === 'docs' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">Create Google Doc</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!docTitle.trim()) return;
                const title = docTitle.trim();
                requestConfirm({
                  title: 'Create Google Doc?',
                  description: `Create a new Google Doc titled "${title}" in your Drive.`,
                  confirmLabel: 'Create Doc',
                  action: async () => {
                    const doc = await createGoogleDoc(title);
                    setActiveDoc(doc);
                    setDocIdInput(doc.documentId);
                    setDocTitle('');
                    setSuccessMsg(`Created Doc "${doc.title}".`);
                  },
                });
              }}
              className="flex gap-2"
            >
              <input
                type="text"
                value={docTitle}
                onChange={(e) => setDocTitle(e.target.value)}
                placeholder="Document title"
                className="flex-1 px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
              />
              <button
                type="submit"
                disabled={isBusy || !hasToken || !docTitle.trim()}
                className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
              >
                Create
              </button>
            </form>

            <div className="pt-3 border-t border-border-line space-y-2">
              <label className="text-xs font-medium text-muted-ink">Open existing Doc by ID</label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={docIdInput}
                  onChange={(e) => setDocIdInput(e.target.value)}
                  placeholder="Paste Google Doc ID"
                  className="flex-1 px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
                />
                <button
                  type="button"
                  disabled={isBusy || !hasToken || !docIdInput.trim()}
                  onClick={() =>
                    void (async () => {
                      setIsBusy(true);
                      clearFeedback();
                      try {
                        setActiveDoc(await getGoogleDoc(docIdInput.trim()));
                      } catch (err) {
                        handleError(err);
                      } finally {
                        setIsBusy(false);
                      }
                    })()
                  }
                  className="px-4 py-2 rounded-lg bg-deep-navy text-white text-sm font-medium cursor-pointer disabled:opacity-60"
                >
                  Load
                </button>
              </div>
            </div>
          </section>

          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">Active Document</h2>
            {!activeDoc ? (
              <p className="text-sm text-muted-ink">
                Create or load a Google Doc to preview its content and append notes.
              </p>
            ) : (
              <>
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="font-semibold text-deep-navy">{activeDoc.title}</p>
                    <a
                      href={activeDoc.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-xs text-brand-purple inline-flex items-center gap-1 hover:underline"
                    >
                      Open in Google Docs <ExternalLink className="w-3 h-3" />
                    </a>
                  </div>
                  <button
                    type="button"
                    onClick={() =>
                      void pinToCloud('docs', activeDoc.documentId, activeDoc.title, activeDoc.url)
                    }
                    className="px-2.5 py-1 rounded border border-border-line text-xs font-medium hover:bg-subtle-surface cursor-pointer"
                  >
                    Pin link
                  </button>
                </div>

                <pre className="p-3 rounded-lg bg-warm-paper border border-border-line text-xs text-deep-navy whitespace-pre-wrap max-h-40 overflow-auto font-sans">
                  {activeDoc.previewText.trim() || '(Document is currently empty)'}
                </pre>

                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (!docAppendText.trim()) return;
                    const text = docAppendText.trim();
                    requestConfirm({
                      title: 'Append text to Google Doc?',
                      description: `Insert your text at the end of "${activeDoc.title}".`,
                      confirmLabel: 'Append text',
                      action: async () => {
                        await appendGoogleDocText(activeDoc.documentId, text);
                        setActiveDoc(await getGoogleDoc(activeDoc.documentId));
                        setDocAppendText('');
                        setSuccessMsg('Appended text to Google Doc.');
                      },
                    });
                  }}
                  className="space-y-2"
                >
                  <textarea
                    value={docAppendText}
                    onChange={(e) => setDocAppendText(e.target.value)}
                    rows={3}
                    placeholder="Write text to append to this document..."
                    className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
                  />
                  <button
                    type="submit"
                    disabled={isBusy || !docAppendText.trim()}
                    className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
                  >
                    Append text
                  </button>
                </form>
              </>
            )}
          </section>
        </div>
      )}

      {/* --- Tab: Sheets --- */}
      {activeTab === 'sheets' && (
        <div className="space-y-5">
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
            <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-3">
              <h2 className="font-editorial text-xl font-semibold text-deep-navy">
                Create Spreadsheet
              </h2>
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  if (!sheetTitle.trim()) return;
                  const title = sheetTitle.trim();
                  requestConfirm({
                    title: 'Create Google Sheet?',
                    description: `Create a new spreadsheet titled "${title}" in your Google Drive.`,
                    confirmLabel: 'Create Sheet',
                    action: async () => {
                      const created = await createSpreadsheet(title);
                      setActiveSheet(created);
                      setSheetIdInput(created.spreadsheetId);
                      setSelectedSheetTab(created.sheetNames[0] ?? '');
                      setSheetRows([]);
                      setSheetTitle('');
                      setSuccessMsg(`Created Sheet "${created.title}".`);
                    },
                  });
                }}
                className="flex gap-2"
              >
                <input
                  type="text"
                  value={sheetTitle}
                  onChange={(e) => setSheetTitle(e.target.value)}
                  placeholder="Spreadsheet title"
                  className="flex-1 px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
                />
                <button
                  type="submit"
                  disabled={isBusy || !hasToken || !sheetTitle.trim()}
                  className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
                >
                  Create
                </button>
              </form>
            </section>

            <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-3">
              <h2 className="font-editorial text-xl font-semibold text-deep-navy">
                Load Spreadsheet by ID
              </h2>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={sheetIdInput}
                  onChange={(e) => setSheetIdInput(e.target.value)}
                  placeholder="Paste Spreadsheet ID"
                  className="flex-1 px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
                />
                <button
                  type="button"
                  disabled={isBusy || !hasToken || !sheetIdInput.trim()}
                  onClick={() => void handleLoadSheet(sheetIdInput)}
                  className="px-4 py-2 rounded-lg bg-deep-navy text-white text-sm font-medium cursor-pointer disabled:opacity-60"
                >
                  Load
                </button>
              </div>
            </section>
          </div>

          {activeSheet && (
            <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h3 className="font-editorial text-lg font-semibold text-deep-navy">
                    {activeSheet.title}
                  </h3>
                  <a
                    href={activeSheet.spreadsheetUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="text-xs text-brand-purple inline-flex items-center gap-1 hover:underline"
                  >
                    Open in Google Sheets <ExternalLink className="w-3 h-3" />
                  </a>
                </div>
                <div className="flex items-center gap-2">
                  <select
                    value={selectedSheetTab}
                    onChange={(e) => void handleChangeSheetTab(e.target.value)}
                    className="px-3 py-1.5 rounded-lg border border-border-line bg-warm-paper text-sm"
                  >
                    {activeSheet.sheetNames.map((name) => (
                      <option key={name} value={name}>
                        {name}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    onClick={() =>
                      void pinToCloud(
                        'sheets',
                        activeSheet.spreadsheetId,
                        activeSheet.title,
                        activeSheet.spreadsheetUrl
                      )
                    }
                    className="px-2.5 py-1.5 rounded border border-border-line text-xs font-medium hover:bg-subtle-surface cursor-pointer"
                  >
                    Pin link
                  </button>
                </div>
              </div>

              {sheetRows.length === 0 ? (
                <p className="text-sm text-muted-ink">No rows in "{selectedSheetTab}" yet.</p>
              ) : (
                <div className="overflow-x-auto border border-border-line rounded-lg">
                  <table className="w-full text-xs text-left">
                    <tbody className="divide-y divide-border-line">
                      {sheetRows.map((row, idx) => (
                        <tr key={idx} className={idx === 0 ? 'bg-subtle-surface font-semibold' : ''}>
                          {row.map((cell, cIdx) => (
                            <td key={cIdx} className="px-3 py-2 whitespace-nowrap">
                              {cell}
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  if (!newRowInput.trim() || !selectedSheetTab) return;
                  const values = newRowInput.split(',').map((s) => s.trim());
                  requestConfirm({
                    title: 'Append row to Sheet?',
                    description: `Append ${values.length} cell(s) to tab "${selectedSheetTab}" in "${activeSheet.title}".`,
                    confirmLabel: 'Append row',
                    action: async () => {
                      await appendSheetRow(activeSheet.spreadsheetId, selectedSheetTab, values);
                      setSheetRows(await readSheetValues(activeSheet.spreadsheetId, selectedSheetTab));
                      setNewRowInput('');
                      setSuccessMsg('Appended row to spreadsheet.');
                    },
                  });
                }}
                className="flex flex-col sm:flex-row gap-2"
              >
                <input
                  type="text"
                  value={newRowInput}
                  onChange={(e) => setNewRowInput(e.target.value)}
                  placeholder="Comma-separated values (e.g. Date, Topic, Status)"
                  className="flex-1 px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
                />
                <button
                  type="submit"
                  disabled={isBusy || !newRowInput.trim() || !selectedSheetTab}
                  className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
                >
                  Append row
                </button>
              </form>
            </section>
          )}
        </div>
      )}

      {/* --- Tab: Slides --- */}
      {activeTab === 'slides' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">
              Create Presentation
            </h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!slidesTitle.trim()) return;
                const title = slidesTitle.trim();
                requestConfirm({
                  title: 'Create Google Slides deck?',
                  description: `Create a new presentation titled "${title}" in your Drive.`,
                  confirmLabel: 'Create Deck',
                  action: async () => {
                    const created = await createPresentation(title);
                    setActiveSlides(created);
                    setSlidesIdInput(created.presentationId);
                    setSlidesTitle('');
                    setSuccessMsg(`Created presentation "${created.title}".`);
                  },
                });
              }}
              className="flex gap-2"
            >
              <input
                type="text"
                value={slidesTitle}
                onChange={(e) => setSlidesTitle(e.target.value)}
                placeholder="Presentation title"
                className="flex-1 px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
              />
              <button
                type="submit"
                disabled={isBusy || !hasToken || !slidesTitle.trim()}
                className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
              >
                Create
              </button>
            </form>

            <div className="pt-3 border-t border-border-line space-y-2">
              <label className="text-xs font-medium text-muted-ink">Load presentation by ID</label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={slidesIdInput}
                  onChange={(e) => setSlidesIdInput(e.target.value)}
                  placeholder="Paste Presentation ID"
                  className="flex-1 px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
                />
                <button
                  type="button"
                  disabled={isBusy || !hasToken || !slidesIdInput.trim()}
                  onClick={() =>
                    void (async () => {
                      setIsBusy(true);
                      clearFeedback();
                      try {
                        setActiveSlides(await getPresentation(slidesIdInput.trim()));
                      } catch (err) {
                        handleError(err);
                      } finally {
                        setIsBusy(false);
                      }
                    })()
                  }
                  className="px-4 py-2 rounded-lg bg-deep-navy text-white text-sm font-medium cursor-pointer disabled:opacity-60"
                >
                  Load
                </button>
              </div>
            </div>
          </section>

          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">
              Active Presentation
            </h2>
            {!activeSlides ? (
              <p className="text-sm text-muted-ink">
                Create or load a presentation to view its slide count and add slides.
              </p>
            ) : (
              <div className="space-y-4">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="font-semibold text-deep-navy">{activeSlides.title}</p>
                    <p className="text-xs text-muted-ink mt-0.5">
                      {activeSlides.slideCount} slide(s)
                    </p>
                    <a
                      href={activeSlides.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-xs text-brand-purple inline-flex items-center gap-1 hover:underline mt-1"
                    >
                      Open in Google Slides <ExternalLink className="w-3 h-3" />
                    </a>
                  </div>
                  <button
                    type="button"
                    onClick={() =>
                      void pinToCloud(
                        'slides',
                        activeSlides.presentationId,
                        activeSlides.title,
                        activeSlides.url
                      )
                    }
                    className="px-2.5 py-1 rounded border border-border-line text-xs font-medium hover:bg-subtle-surface cursor-pointer"
                  >
                    Pin link
                  </button>
                </div>

                <button
                  type="button"
                  disabled={isBusy}
                  onClick={() =>
                    requestConfirm({
                      title: 'Add a new slide?',
                      description: `Append a new Title & Body slide to "${activeSlides.title}".`,
                      confirmLabel: 'Add slide',
                      action: async () => {
                        await addBlankSlide(activeSlides.presentationId);
                        setActiveSlides(await getPresentation(activeSlides.presentationId));
                        setSuccessMsg('Added new slide to presentation.');
                      },
                    })
                  }
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
                >
                  <Plus className="w-4 h-4" /> Add slide
                </button>
              </div>
            )}
          </section>
        </div>
      )}

      {/* --- Tab: Meet --- */}
      {activeTab === 'meet' && (
        <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-5">
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div>
              <h2 className="font-editorial text-xl font-semibold text-deep-navy">
                Google Meet Spaces
              </h2>
              <p className="text-sm text-muted-ink mt-0.5">
                Spin up a real Google Meet room for mentoring or review sessions.
              </p>
            </div>
            <button
              type="button"
              disabled={isBusy || !hasToken}
              onClick={() =>
                requestConfirm({
                  title: 'Create Google Meet space?',
                  description: 'Create a new Google Meet room linked to your Google account.',
                  confirmLabel: 'Create Meet',
                  action: async () => {
                    const space = await createMeetSpace();
                    setMeetSpaces((prev) => [space, ...prev]);
                    setSuccessMsg(`Created Meet room ${space.meetingCode || ''}.`.trim());
                  },
                })
              }
              className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60 shrink-0"
            >
              <Video className="w-4 h-4" /> New Meet space
            </button>
          </div>

          {meetSpaces.length === 0 ? (
            <p className="text-sm text-muted-ink py-6 text-center">
              No Meet spaces created during this session yet.
            </p>
          ) : (
            <ul className="divide-y divide-border-line">
              {meetSpaces.map((space) => (
                <li
                  key={space.name || space.meetingUri}
                  className="py-3 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2"
                >
                  <div>
                    <p className="font-medium text-sm text-deep-navy">
                      Code: {space.meetingCode || 'Ready'}
                    </p>
                    <a
                      href={space.meetingUri}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-xs text-brand-purple inline-flex items-center gap-1 hover:underline"
                    >
                      {space.meetingUri} <ExternalLink className="w-3 h-3" />
                    </a>
                  </div>
                  {space.meetingUri.startsWith('https://') && (
                    <button
                      type="button"
                      onClick={() =>
                        void pinToCloud(
                          'meet',
                          space.meetingCode || space.name || `meet_${Date.now()}`,
                          `Meet ${space.meetingCode || 'Session'}`,
                          space.meetingUri
                        )
                      }
                      className="px-2.5 py-1 rounded border border-border-line text-xs font-medium hover:bg-subtle-surface cursor-pointer self-start sm:self-center"
                    >
                      Pin link
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>
      )}

      {/* --- Tab: Calendar --- */}
      {activeTab === 'calendar' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">
              Schedule Calendar Event
            </h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!eventSummary.trim() || !eventStart || !eventEnd) return;
                const startIso = new Date(eventStart).toISOString();
                const endIso = new Date(eventEnd).toISOString();
                if (new Date(endIso) <= new Date(startIso)) {
                  setErrorMsg('End time must be after start time.');
                  return;
                }
                requestConfirm({
                  title: 'Add event to Google Calendar?',
                  description: `Create "${eventSummary.trim()}" on your primary Google Calendar.`,
                  confirmLabel: 'Create event',
                  action: async () => {
                    const created = await createCalendarEvent({
                      summary: eventSummary,
                      description: eventDesc,
                      startIso,
                      endIso,
                    });
                    setEvents((prev) =>
                      [...prev, created].sort((a, b) => a.start.localeCompare(b.start))
                    );
                    setEventSummary('');
                    setEventDesc('');
                    setSuccessMsg(`Scheduled "${created.summary}".`);
                  },
                });
              }}
              className="space-y-3"
            >
              <input
                type="text"
                value={eventSummary}
                onChange={(e) => setEventSummary(e.target.value)}
                placeholder="Event title"
                className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
              />
              <textarea
                value={eventDesc}
                onChange={(e) => setEventDesc(e.target.value)}
                rows={2}
                placeholder="Optional description or mentoring goal"
                className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
              />
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                <div>
                  <label className="text-xs text-muted-ink">Start</label>
                  <input
                    type="datetime-local"
                    value={eventStart}
                    onChange={(e) => setEventStart(e.target.value)}
                    className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm"
                  />
                </div>
                <div>
                  <label className="text-xs text-muted-ink">End</label>
                  <input
                    type="datetime-local"
                    value={eventEnd}
                    onChange={(e) => setEventEnd(e.target.value)}
                    className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm"
                  />
                </div>
              </div>
              <button
                type="submit"
                disabled={isBusy || !hasToken || !eventSummary.trim()}
                className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
              >
                Create event
              </button>
            </form>
          </section>

          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <div className="flex items-center justify-between gap-2">
              <h2 className="font-editorial text-xl font-semibold text-deep-navy">
                Upcoming Events
              </h2>
              <button
                type="button"
                onClick={() => void loadCalendar()}
                disabled={isBusy || !hasToken}
                className="inline-flex items-center gap-1 text-xs font-medium text-brand-purple hover:underline cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5" /> Refresh
              </button>
            </div>
            {events.length === 0 ? (
              <p className="text-sm text-muted-ink py-6 text-center">No upcoming events found.</p>
            ) : (
              <ul className="divide-y divide-border-line">
                {events.map((ev) => (
                  <li key={ev.id} className="py-3 flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="text-sm font-medium text-deep-navy truncate">{ev.summary}</p>
                      <p className="text-xs text-muted-ink">{formatDateTime(ev.start)}</p>
                      {ev.htmlLink && (
                        <a
                          href={ev.htmlLink}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="text-xs text-brand-purple inline-flex items-center gap-1 hover:underline"
                        >
                          Open <ExternalLink className="w-3 h-3" />
                        </a>
                      )}
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        requestConfirm({
                          title: 'Delete calendar event?',
                          description: `Remove "${ev.summary}" from your primary Google Calendar?`,
                          confirmLabel: 'Delete event',
                          destructive: true,
                          action: async () => {
                            await deleteCalendarEvent(ev.id);
                            setEvents((prev) => prev.filter((e) => e.id !== ev.id));
                            setSuccessMsg(`Deleted "${ev.summary}".`);
                          },
                        })
                      }
                      className="p-1.5 rounded text-muted-ink hover:text-status-danger hover:bg-status-danger-bg cursor-pointer"
                      aria-label={`Delete ${ev.summary}`}
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      )}

      {/* --- Tab: Classroom --- */}
      {activeTab === 'classroom' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-editorial text-xl font-semibold text-deep-navy">Courses</h2>
              <button
                type="button"
                onClick={() => void loadClassroom()}
                disabled={isBusy || !hasToken}
                className="inline-flex items-center gap-1 text-xs font-medium text-brand-purple hover:underline cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5" /> Refresh
              </button>
            </div>
            {courses.length === 0 ? (
              <p className="text-sm text-muted-ink py-6 text-center">
                No Google Classroom courses found for this account.
              </p>
            ) : (
              <ul className="space-y-2">
                {courses.map((course) => {
                  const selected = selectedCourseId === course.id;
                  return (
                    <li key={course.id}>
                      <button
                        type="button"
                        onClick={() => void handleSelectCourse(course.id)}
                        className={`w-full text-left p-3 rounded-xl border transition-colors cursor-pointer ${
                          selected
                            ? 'bg-brand-purple-soft border-brand-purple/40'
                            : 'bg-warm-paper border-border-line hover:bg-subtle-surface'
                        }`}
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-medium text-sm text-deep-navy truncate">
                            {course.name}
                          </span>
                          {course.alternateLink && (
                            <a
                              href={course.alternateLink}
                              target="_blank"
                              rel="noopener noreferrer"
                              onClick={(e) => e.stopPropagation()}
                              className="text-brand-purple shrink-0"
                              aria-label={`Open ${course.name}`}
                            >
                              <ExternalLink className="w-3.5 h-3.5" />
                            </a>
                          )}
                        </div>
                        {course.section && (
                          <p className="text-xs text-muted-ink mt-0.5">{course.section}</p>
                        )}
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>

          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">Announcements</h2>
            {!selectedCourseId ? (
              <p className="text-sm text-muted-ink">Select a course to view announcements.</p>
            ) : (
              <>
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (!announcementText.trim()) return;
                    const text = announcementText.trim();
                    const courseName =
                      courses.find((c) => c.id === selectedCourseId)?.name ?? 'selected course';
                    requestConfirm({
                      title: 'Post Classroom announcement?',
                      description: `Publish this announcement to everyone enrolled in "${courseName}".`,
                      confirmLabel: 'Post announcement',
                      action: async () => {
                        const created = await createCourseAnnouncement(selectedCourseId, text);
                        setAnnouncements((prev) => [created, ...prev]);
                        setAnnouncementText('');
                        setSuccessMsg('Announcement posted to Google Classroom.');
                      },
                    });
                  }}
                  className="space-y-2"
                >
                  <textarea
                    value={announcementText}
                    onChange={(e) => setAnnouncementText(e.target.value)}
                    rows={3}
                    placeholder="Write an announcement for this course..."
                    className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
                  />
                  <button
                    type="submit"
                    disabled={isBusy || !announcementText.trim()}
                    className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
                  >
                    Post announcement
                  </button>
                </form>

                {announcements.length === 0 ? (
                  <p className="text-sm text-muted-ink pt-2">No announcements yet.</p>
                ) : (
                  <ul className="divide-y divide-border-line pt-2">
                    {announcements.map((a) => (
                      <li key={a.id} className="py-2.5 text-sm text-deep-navy space-y-1">
                        <p className="whitespace-pre-wrap">{a.text}</p>
                        {a.creationTime && (
                          <p className="text-xs text-muted-ink">
                            {formatDateTime(a.creationTime)}
                          </p>
                        )}
                      </li>
                    ))}
                  </ul>
                )}
              </>
            )}
          </section>
        </div>
      )}

      {/* --- Tab: Cloud Study Notes --- */}
      {activeTab === 'notes' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">
              {editingNoteId ? 'Edit Study Note' : 'New Study Note'}
            </h2>
            <form onSubmit={(e) => void handleSaveNote(e)} className="space-y-3">
              <input
                type="text"
                value={noteTitle}
                onChange={(e) => setNoteTitle(e.target.value)}
                maxLength={160}
                placeholder="Note title"
                className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
              />
              <select
                value={noteSkillId}
                onChange={(e) => setNoteSkillId(e.target.value)}
                className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm text-deep-navy"
              >
                <option value="">Optional: link to a skill</option>
                {skills.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.title}
                  </option>
                ))}
              </select>
              <textarea
                value={noteContent}
                onChange={(e) => setNoteContent(e.target.value)}
                maxLength={5000}
                rows={5}
                placeholder="Session takeaways, practice tasks, or questions for your mentor..."
                className="w-full px-3 py-2 rounded-lg border border-border-line bg-warm-paper text-sm focus:outline-none focus:border-brand-purple"
              />
              <div className="flex items-center gap-2">
                <button
                  type="submit"
                  disabled={isBusy || !noteTitle.trim() || !noteContent.trim()}
                  className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-semibold cursor-pointer disabled:opacity-60"
                >
                  {editingNoteId ? 'Update note' : 'Save note'}
                </button>
                {editingNoteId && (
                  <button
                    type="button"
                    onClick={() => {
                      setEditingNoteId(null);
                      setNoteTitle('');
                      setNoteContent('');
                      setNoteSkillId('');
                    }}
                    className="px-3.5 py-2 rounded-lg border border-border-line text-sm text-deep-navy cursor-pointer"
                  >
                    Cancel
                  </button>
                )}
              </div>
            </form>
          </section>

          <section className="bg-soft-surface border border-border-line rounded-xl p-5 space-y-4">
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">Saved Notes</h2>
            {notes.length === 0 ? (
              <p className="text-sm text-muted-ink py-6 text-center">
                No study notes saved yet. Your notes are private to your Google account.
              </p>
            ) : (
              <ul className="divide-y divide-border-line">
                {notes.map((n) => (
                  <li key={n.id} className="py-3 space-y-1.5">
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="font-semibold text-sm text-deep-navy">{n.title}</p>
                        <p className="text-xs text-muted-ink">
                          {n.skillId ? `${n.skillId} · ` : ''}
                          {formatDateTime(n.updatedAtMs)}
                        </p>
                      </div>
                      <div className="flex items-center gap-1.5 shrink-0">
                        <button
                          type="button"
                          onClick={() => {
                            setEditingNoteId(n.id);
                            setNoteTitle(n.title);
                            setNoteContent(n.content);
                            setNoteSkillId(n.skillId ?? '');
                          }}
                          className="text-xs font-medium text-brand-purple hover:underline cursor-pointer"
                        >
                          Edit
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            requestConfirm({
                              title: 'Delete study note?',
                              description: `Permanently delete "${n.title}" from your synced notes?`,
                              confirmLabel: 'Delete note',
                              destructive: true,
                              action: async () => {
                                await deleteStudyNote(n.id);
                                setNotes((prev) => prev.filter((item) => item.id !== n.id));
                                setSuccessMsg('Deleted study note.');
                              },
                            })
                          }
                          className="p-1 rounded text-muted-ink hover:text-status-danger cursor-pointer"
                          aria-label={`Delete ${n.title}`}
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </div>
                    <p className="text-sm text-deep-navy/90 whitespace-pre-wrap">{n.content}</p>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      )}

      <ConfirmDialog
        open={pendingConfirm !== null}
        title={pendingConfirm?.title ?? ''}
        description={pendingConfirm?.description ?? ''}
        confirmLabel={pendingConfirm?.confirmLabel}
        destructive={pendingConfirm?.destructive}
        isBusy={isBusy}
        onConfirm={() => void executeConfirmed()}
        onCancel={() => {
          if (!isBusy) setPendingConfirm(null);
        }}
      />
    </div>
  );
};
