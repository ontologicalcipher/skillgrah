import { clearAccessToken, getAccessToken } from '../lib/firebase';

export class WorkspaceAuthError extends Error {
  status: number;
  constructor(message: string, status = 401) {
    super(message);
    this.name = 'WorkspaceAuthError';
    this.status = status;
  }
}

async function workspaceFetch<T>(url: string, init: RequestInit = {}): Promise<T> {
  const token = getAccessToken();
  if (!token) {
    throw new WorkspaceAuthError('Your Google session expired. Please sign in again.', 401);
  }
  const headers = new Headers(init.headers);
  headers.set('Authorization', `Bearer ${token}`);
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  const res = await fetch(url, { ...init, headers });
  if (res.status === 401) {
    clearAccessToken();
    throw new WorkspaceAuthError('Google access token expired. Sign in again to continue.', 401);
  }
  if (!res.ok) {
    let detail = `Google API request failed (${res.status}).`;
    try {
      const errBody = await res.json();
      if (errBody?.error?.message) {
        detail = String(errBody.error.message);
      }
    } catch {
      // ignore non-JSON error body
    }
    throw new Error(detail);
  }
  if (res.status === 204) {
    return undefined as T;
  }
  return (await res.json()) as T;
}

// --- Google Drive ---

export interface DriveFileItem {
  id: string;
  name: string;
  mimeType: string;
  modifiedTime?: string;
  webViewLink?: string;
  size?: string;
}

export async function listDriveFiles(pageSize = 20): Promise<DriveFileItem[]> {
  const params = new URLSearchParams({
    pageSize: String(pageSize),
    orderBy: 'modifiedTime desc',
    fields: 'files(id,name,mimeType,modifiedTime,webViewLink,size)',
    q: 'trashed = false',
  });
  const data = await workspaceFetch<{ files?: DriveFileItem[] }>(
    `https://www.googleapis.com/drive/v3/files?${params.toString()}`
  );
  return data.files ?? [];
}

export async function createDriveFolder(name: string): Promise<DriveFileItem> {
  return workspaceFetch<DriveFileItem>(
    'https://www.googleapis.com/drive/v3/files?fields=id,name,mimeType,webViewLink,modifiedTime',
    {
      method: 'POST',
      body: JSON.stringify({
        name: name.trim(),
        mimeType: 'application/vnd.google-apps.folder',
      }),
    }
  );
}

export async function deleteDriveFile(fileId: string): Promise<void> {
  await workspaceFetch<void>(
    `https://www.googleapis.com/drive/v3/files/${encodeURIComponent(fileId)}`,
    { method: 'DELETE' }
  );
}

// --- Google Picker ---

export interface PickedDriveFile {
  id: string;
  name: string;
  mimeType: string;
  url: string;
}

interface GapiWindow {
  gapi?: {
    load: (api: string, callback: () => void) => void;
  };
  google?: {
    picker?: {
      ViewId: { DOCS: string };
      Action: { PICKED: string };
      Response: { DOCUMENTS: string };
      Document: { ID: string; NAME: string; MIME_TYPE: string; URL: string };
      DocsView: new (viewId: string) => {
        setIncludeFolders: (flag: boolean) => unknown;
      };
      PickerBuilder: new () => {
        addView: (view: unknown) => unknown;
        setOAuthToken: (token: string) => unknown;
        setOrigin: (origin: string) => unknown;
        setCallback: (cb: (data: Record<string, unknown>) => void) => unknown;
        build: () => { setVisible: (visible: boolean) => void };
      };
    };
  };
}

function getPickerOrigin(): string {
  const origins = window.location.ancestorOrigins;
  if (origins && origins.length > 0) {
    return origins[origins.length - 1];
  }
  return window.location.origin;
}

function ensurePickerScriptLoaded(): Promise<void> {
  return new Promise((resolve, reject) => {
    const win = window as unknown as GapiWindow;
    if (win.google?.picker) {
      resolve();
      return;
    }
    const loadPicker = () => {
      const w = window as unknown as GapiWindow;
      if (!w.gapi) {
        reject(new Error('Google Picker script did not initialize.'));
        return;
      }
      w.gapi.load('picker', () => resolve());
    };
    if (win.gapi) {
      loadPicker();
      return;
    }
    const existing = document.querySelector<HTMLScriptElement>('script[src*="apis.google.com/js/api.js"]');
    if (existing) {
      existing.addEventListener('load', loadPicker, { once: true });
      existing.addEventListener('error', () => reject(new Error('Failed to load Google Picker.')), {
        once: true,
      });
      return;
    }
    const script = document.createElement('script');
    script.src = 'https://apis.google.com/js/api.js';
    script.async = true;
    script.defer = true;
    script.onload = loadPicker;
    script.onerror = () => reject(new Error('Failed to load Google Picker script.'));
    document.head.appendChild(script);
  });
}

export async function openGooglePicker(onPick: (file: PickedDriveFile) => void): Promise<void> {
  const token = getAccessToken();
  if (!token) {
    throw new WorkspaceAuthError('Sign in with Google to open the Drive file picker.', 401);
  }
  await ensurePickerScriptLoaded();
  const pickerApi = (window as unknown as GapiWindow).google?.picker;
  if (!pickerApi) {
    throw new Error('Google Picker library is unavailable.');
  }
  const view = new pickerApi.DocsView(pickerApi.ViewId.DOCS);
  view.setIncludeFolders(true);

  const builder = new pickerApi.PickerBuilder();
  builder.addView(view);
  builder.setOAuthToken(token);
  builder.setOrigin(getPickerOrigin());
  builder.setCallback((data: Record<string, unknown>) => {
    if (data.action === pickerApi.Action.PICKED) {
      const docs = data[pickerApi.Response.DOCUMENTS] as Array<Record<string, unknown>> | undefined;
      const first = docs?.[0];
      if (first) {
        onPick({
          id: String(first[pickerApi.Document.ID] ?? ''),
          name: String(first[pickerApi.Document.NAME] ?? 'Untitled file'),
          mimeType: String(first[pickerApi.Document.MIME_TYPE] ?? ''),
          url: String(first[pickerApi.Document.URL] ?? ''),
        });
      }
    }
  });
  const picker = builder.build();
  picker.setVisible(true);
}

// --- Google Sheets ---

export interface SheetMetadata {
  spreadsheetId: string;
  title: string;
  spreadsheetUrl: string;
  sheetNames: string[];
}

export async function createSpreadsheet(title: string): Promise<SheetMetadata> {
  const data = await workspaceFetch<{
    spreadsheetId: string;
    properties?: { title?: string };
    spreadsheetUrl?: string;
    sheets?: Array<{ properties?: { title?: string } }>;
  }>('https://sheets.googleapis.com/v4/spreadsheets', {
    method: 'POST',
    body: JSON.stringify({ properties: { title: title.trim() } }),
  });
  return {
    spreadsheetId: data.spreadsheetId,
    title: data.properties?.title ?? title,
    spreadsheetUrl:
      data.spreadsheetUrl ?? `https://docs.google.com/spreadsheets/d/${data.spreadsheetId}`,
    sheetNames: (data.sheets ?? []).map((s) => s.properties?.title ?? 'Sheet'),
  };
}

export async function getSpreadsheetMetadata(spreadsheetId: string): Promise<SheetMetadata> {
  const params = new URLSearchParams({
    fields: 'spreadsheetId,spreadsheetUrl,properties.title,sheets.properties.title',
  });
  const data = await workspaceFetch<{
    spreadsheetId: string;
    spreadsheetUrl?: string;
    properties?: { title?: string };
    sheets?: Array<{ properties?: { title?: string } }>;
  }>(
    `https://sheets.googleapis.com/v4/spreadsheets/${encodeURIComponent(spreadsheetId)}?${params.toString()}`
  );
  return {
    spreadsheetId: data.spreadsheetId,
    title: data.properties?.title ?? 'Untitled Spreadsheet',
    spreadsheetUrl:
      data.spreadsheetUrl ?? `https://docs.google.com/spreadsheets/d/${data.spreadsheetId}`,
    sheetNames: (data.sheets ?? []).map((s) => s.properties?.title ?? '').filter(Boolean),
  };
}

export async function readSheetValues(
  spreadsheetId: string,
  sheetName: string
): Promise<string[][]> {
  const safeRange = `${sheetName}!A1:H25`;
  const data = await workspaceFetch<{ values?: string[][] }>(
    `https://sheets.googleapis.com/v4/spreadsheets/${encodeURIComponent(spreadsheetId)}/values/${encodeURIComponent(safeRange)}`
  );
  return data.values ?? [];
}

export async function appendSheetRow(
  spreadsheetId: string,
  sheetName: string,
  rowValues: string[]
): Promise<void> {
  const safeRange = `${sheetName}!A1`;
  await workspaceFetch<unknown>(
    `https://sheets.googleapis.com/v4/spreadsheets/${encodeURIComponent(spreadsheetId)}/values/${encodeURIComponent(safeRange)}:append?valueInputOption=USER_ENTERED`,
    {
      method: 'POST',
      body: JSON.stringify({ values: [rowValues] }),
    }
  );
}

// --- Google Docs ---

export interface GoogleDocSummary {
  documentId: string;
  title: string;
  url: string;
  previewText: string;
}

export async function createGoogleDoc(title: string): Promise<GoogleDocSummary> {
  const data = await workspaceFetch<{ documentId: string; title: string }>(
    'https://docs.googleapis.com/v1/documents',
    {
      method: 'POST',
      body: JSON.stringify({ title: title.trim() }),
    }
  );
  return {
    documentId: data.documentId,
    title: data.title,
    url: `https://docs.google.com/document/d/${data.documentId}`,
    previewText: '',
  };
}

export async function getGoogleDoc(documentId: string): Promise<GoogleDocSummary> {
  const data = await workspaceFetch<{
    documentId: string;
    title: string;
    body?: {
      content?: Array<{
        paragraph?: {
          elements?: Array<{ textRun?: { content?: string } }>;
        };
      }>;
    };
  }>(`https://docs.googleapis.com/v1/documents/${encodeURIComponent(documentId)}`);

  const textParts: string[] = [];
  for (const block of data.body?.content ?? []) {
    for (const el of block.paragraph?.elements ?? []) {
      if (el.textRun?.content) textParts.push(el.textRun.content);
    }
  }
  return {
    documentId: data.documentId,
    title: data.title,
    url: `https://docs.google.com/document/d/${data.documentId}`,
    previewText: textParts.join('').slice(0, 1200),
  };
}

export async function appendGoogleDocText(documentId: string, text: string): Promise<void> {
  await workspaceFetch<unknown>(
    `https://docs.googleapis.com/v1/documents/${encodeURIComponent(documentId)}:batchUpdate`,
    {
      method: 'POST',
      body: JSON.stringify({
        requests: [
          {
            insertText: {
              endOfSegmentLocation: { segmentId: '' },
              text: `\n${text.trim()}\n`,
            },
          },
        ],
      }),
    }
  );
}

// --- Google Slides ---

export interface SlidesSummary {
  presentationId: string;
  title: string;
  url: string;
  slideCount: number;
}

export async function createPresentation(title: string): Promise<SlidesSummary> {
  const data = await workspaceFetch<{
    presentationId: string;
    title: string;
    slides?: unknown[];
  }>('https://slides.googleapis.com/v1/presentations', {
    method: 'POST',
    body: JSON.stringify({ title: title.trim() }),
  });
  return {
    presentationId: data.presentationId,
    title: data.title,
    url: `https://docs.google.com/presentation/d/${data.presentationId}`,
    slideCount: data.slides?.length ?? 0,
  };
}

export async function getPresentation(presentationId: string): Promise<SlidesSummary> {
  const data = await workspaceFetch<{
    presentationId: string;
    title: string;
    slides?: unknown[];
  }>(`https://slides.googleapis.com/v1/presentations/${encodeURIComponent(presentationId)}`);
  return {
    presentationId: data.presentationId,
    title: data.title,
    url: `https://docs.google.com/presentation/d/${data.presentationId}`,
    slideCount: data.slides?.length ?? 0,
  };
}

export async function addBlankSlide(presentationId: string): Promise<void> {
  await workspaceFetch<unknown>(
    `https://slides.googleapis.com/v1/presentations/${encodeURIComponent(presentationId)}:batchUpdate`,
    {
      method: 'POST',
      body: JSON.stringify({
        requests: [
          {
            createSlide: {
              slideLayoutReference: { predefinedLayout: 'TITLE_AND_BODY' },
            },
          },
        ],
      }),
    }
  );
}

// --- Google Meet ---

export interface MeetSpaceSummary {
  name: string;
  meetingUri: string;
  meetingCode: string;
}

export async function createMeetSpace(): Promise<MeetSpaceSummary> {
  const data = await workspaceFetch<{
    name?: string;
    meetingUri?: string;
    meetingCode?: string;
  }>('https://meet.googleapis.com/v2/spaces', {
    method: 'POST',
    body: JSON.stringify({}),
  });
  return {
    name: data.name ?? '',
    meetingUri: data.meetingUri ?? '',
    meetingCode: data.meetingCode ?? '',
  };
}

// --- Google Calendar ---

export interface CalendarEventItem {
  id: string;
  summary: string;
  description?: string;
  start: string;
  end: string;
  htmlLink?: string;
}

export async function listUpcomingCalendarEvents(maxResults = 15): Promise<CalendarEventItem[]> {
  const params = new URLSearchParams({
    timeMin: new Date().toISOString(),
    singleEvents: 'true',
    orderBy: 'startTime',
    maxResults: String(maxResults),
  });
  const data = await workspaceFetch<{
    items?: Array<{
      id: string;
      summary?: string;
      description?: string;
      start?: { dateTime?: string; date?: string };
      end?: { dateTime?: string; date?: string };
      htmlLink?: string;
    }>;
  }>(`https://www.googleapis.com/calendar/v3/calendars/primary/events?${params.toString()}`);

  return (data.items ?? []).map((item) => ({
    id: item.id,
    summary: item.summary ?? '(Untitled event)',
    description: item.description,
    start: item.start?.dateTime ?? item.start?.date ?? '',
    end: item.end?.dateTime ?? item.end?.date ?? '',
    htmlLink: item.htmlLink,
  }));
}

export async function createCalendarEvent(input: {
  summary: string;
  description?: string;
  startIso: string;
  endIso: string;
}): Promise<CalendarEventItem> {
  const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
  const data = await workspaceFetch<{
    id: string;
    summary?: string;
    description?: string;
    start?: { dateTime?: string };
    end?: { dateTime?: string };
    htmlLink?: string;
  }>('https://www.googleapis.com/calendar/v3/calendars/primary/events', {
    method: 'POST',
    body: JSON.stringify({
      summary: input.summary.trim(),
      description: input.description?.trim() || undefined,
      start: { dateTime: input.startIso, timeZone: tz },
      end: { dateTime: input.endIso, timeZone: tz },
    }),
  });
  return {
    id: data.id,
    summary: data.summary ?? input.summary,
    description: data.description,
    start: data.start?.dateTime ?? input.startIso,
    end: data.end?.dateTime ?? input.endIso,
    htmlLink: data.htmlLink,
  };
}

export async function deleteCalendarEvent(eventId: string): Promise<void> {
  await workspaceFetch<void>(
    `https://www.googleapis.com/calendar/v3/calendars/primary/events/${encodeURIComponent(eventId)}`,
    { method: 'DELETE' }
  );
}

// --- Google Classroom ---

export interface ClassroomCourseItem {
  id: string;
  name: string;
  section?: string;
  alternateLink?: string;
  courseState?: string;
}

export interface ClassroomAnnouncementItem {
  id: string;
  text: string;
  alternateLink?: string;
  creationTime?: string;
}

export async function listClassroomCourses(pageSize = 20): Promise<ClassroomCourseItem[]> {
  const params = new URLSearchParams({
    pageSize: String(pageSize),
  });
  const data = await workspaceFetch<{ courses?: ClassroomCourseItem[] }>(
    `https://classroom.googleapis.com/v1/courses?${params.toString()}`
  );
  return data.courses ?? [];
}

export async function listCourseAnnouncements(
  courseId: string
): Promise<ClassroomAnnouncementItem[]> {
  const data = await workspaceFetch<{ announcements?: ClassroomAnnouncementItem[] }>(
    `https://classroom.googleapis.com/v1/courses/${encodeURIComponent(courseId)}/announcements?pageSize=10`
  );
  return data.announcements ?? [];
}

export async function createCourseAnnouncement(
  courseId: string,
  text: string
): Promise<ClassroomAnnouncementItem> {
  return workspaceFetch<ClassroomAnnouncementItem>(
    `https://classroom.googleapis.com/v1/courses/${encodeURIComponent(courseId)}/announcements`,
    {
      method: 'POST',
      body: JSON.stringify({ text: text.trim() }),
    }
  );
}
