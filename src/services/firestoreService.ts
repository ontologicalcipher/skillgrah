import {
  collection,
  deleteDoc,
  doc,
  getDocs,
  limit,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  where,
} from 'firebase/firestore';
import { auth, db, handleFirestoreError, OperationType } from '../lib/firebase';

export type WorkspaceServiceKind =
  | 'drive'
  | 'sheets'
  | 'docs'
  | 'slides'
  | 'meet'
  | 'calendar'
  | 'classroom';

export interface CloudWorkspaceLink {
  id: string;
  ownerId: string;
  workspaceService: WorkspaceServiceKind;
  externalId: string;
  title: string;
  url: string;
  skillId?: string;
  note?: string;
  createdAtMs: number;
  updatedAtMs: number;
}

export interface CloudStudyNote {
  id: string;
  ownerId: string;
  title: string;
  content: string;
  skillId?: string;
  createdAtMs: number;
  updatedAtMs: number;
}

export interface CloudSavedMentor {
  ownerId: string;
  mentorId: string;
  displayName: string;
  city: string;
  createdAtMs: number;
}

const VALID_ID_REGEX = /^[a-zA-Z0-9_-]+$/;
const HTTPS_URL_REGEX = /^https:\/\//;
const VALID_SERVICES: WorkspaceServiceKind[] = [
  'drive',
  'sheets',
  'docs',
  'slides',
  'meet',
  'calendar',
  'classroom',
];

function sanitizeDocId(raw: string): string {
  const cleaned = raw.trim().replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 64);
  if (cleaned.length >= 1 && VALID_ID_REGEX.test(cleaned)) {
    return cleaned;
  }
  return `item_${Date.now()}`;
}

function generateId(prefix: string): string {
  const rand = Math.random().toString(36).slice(2, 10);
  return `${prefix}_${Date.now()}_${rand}`.slice(0, 64);
}

function toMs(value: unknown): number {
  if (value instanceof Timestamp) return value.toMillis();
  if (typeof value === 'number') return value;
  return Date.now();
}

function requireUid(): string {
  const uid = auth.currentUser?.uid;
  if (!uid || !VALID_ID_REGEX.test(uid)) {
    throw new Error('Sign in with Google before accessing cloud-synced data.');
  }
  return uid;
}

export async function upsertUserProfile(): Promise<void> {
  const user = auth.currentUser;
  if (!user || !user.email) return;
  const uid = user.uid;
  const path = `users/${uid}/private/profile`;
  try {
    const email = user.email.trim().slice(0, 254);
    const displayName = (user.displayName?.trim() || email.split('@')[0] || 'User').slice(0, 100);
    await setDoc(
      doc(db, 'users', uid, 'private', 'profile'),
      {
        uid,
        email,
        displayName,
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

// --- Workspace Links ---

export async function listWorkspaceLinks(): Promise<CloudWorkspaceLink[]> {
  const uid = requireUid();
  const path = `users/${uid}/workspaceLinks`;
  try {
    const q = query(
      collection(db, 'users', uid, 'workspaceLinks'),
      where('ownerId', '==', uid),
      limit(50)
    );
    const snap = await getDocs(q);
    return snap.docs
      .map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId ?? uid),
          workspaceService: (VALID_SERVICES.includes(data.workspaceService)
            ? data.workspaceService
            : 'drive') as WorkspaceServiceKind,
          externalId: String(data.externalId ?? ''),
          title: String(data.title ?? ''),
          url: String(data.url ?? ''),
          skillId: typeof data.skillId === 'string' ? data.skillId : undefined,
          note: typeof data.note === 'string' ? data.note : undefined,
          createdAtMs: toMs(data.createdAt),
          updatedAtMs: toMs(data.updatedAt),
        };
      })
      .sort((a, b) => b.updatedAtMs - a.updatedAtMs);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveWorkspaceLink(input: {
  workspaceService: WorkspaceServiceKind;
  externalId: string;
  title: string;
  url: string;
  skillId?: string;
  note?: string;
}): Promise<CloudWorkspaceLink> {
  const uid = requireUid();
  if (!VALID_SERVICES.includes(input.workspaceService)) {
    throw new Error('Invalid Workspace service type.');
  }
  const externalId = input.externalId.trim().slice(0, 256);
  const title = input.title.trim().slice(0, 200);
  const url = input.url.trim().slice(0, 1000);
  if (externalId.length < 1) throw new Error('Resource ID is required.');
  if (title.length < 1) throw new Error('Title is required.');
  if (url.length < 8 || !HTTPS_URL_REGEX.test(url)) {
    throw new Error('Resource URL must start with https://');
  }

  const id = generateId(input.workspaceService);
  const path = `users/${uid}/workspaceLinks/${id}`;
  const payload: Record<string, unknown> = {
    ownerId: uid,
    workspaceService: input.workspaceService,
    externalId,
    title,
    url,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  if (input.skillId?.trim()) payload.skillId = input.skillId.trim().slice(0, 80);
  if (input.note?.trim()) payload.note = input.note.trim().slice(0, 500);

  try {
    await setDoc(doc(db, 'users', uid, 'workspaceLinks', id), payload);
    const now = Date.now();
    return {
      id,
      ownerId: uid,
      workspaceService: input.workspaceService,
      externalId,
      title,
      url,
      skillId: payload.skillId as string | undefined,
      note: payload.note as string | undefined,
      createdAtMs: now,
      updatedAtMs: now,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function updateWorkspaceLinkNote(id: string, note: string): Promise<void> {
  const uid = requireUid();
  const safeId = sanitizeDocId(id);
  const path = `users/${uid}/workspaceLinks/${safeId}`;
  try {
    await updateDoc(doc(db, 'users', uid, 'workspaceLinks', safeId), {
      note: note.trim().slice(0, 500),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function deleteWorkspaceLink(id: string): Promise<void> {
  const uid = requireUid();
  const safeId = sanitizeDocId(id);
  const path = `users/${uid}/workspaceLinks/${safeId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'workspaceLinks', safeId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

// --- Study Notes ---

export async function listStudyNotes(): Promise<CloudStudyNote[]> {
  const uid = requireUid();
  const path = `users/${uid}/studyNotes`;
  try {
    const q = query(
      collection(db, 'users', uid, 'studyNotes'),
      where('ownerId', '==', uid),
      limit(50)
    );
    const snap = await getDocs(q);
    return snap.docs
      .map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId ?? uid),
          title: String(data.title ?? ''),
          content: String(data.content ?? ''),
          skillId: typeof data.skillId === 'string' ? data.skillId : undefined,
          createdAtMs: toMs(data.createdAt),
          updatedAtMs: toMs(data.updatedAt),
        };
      })
      .sort((a, b) => b.updatedAtMs - a.updatedAtMs);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveStudyNote(input: {
  title: string;
  content: string;
  skillId?: string;
}): Promise<CloudStudyNote> {
  const uid = requireUid();
  const title = input.title.trim().slice(0, 160);
  const content = input.content.trim().slice(0, 5000);
  if (title.length < 1) throw new Error('Note title is required.');
  if (content.length < 1) throw new Error('Note content is required.');

  const id = generateId('note');
  const path = `users/${uid}/studyNotes/${id}`;
  const payload: Record<string, unknown> = {
    ownerId: uid,
    title,
    content,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  if (input.skillId?.trim()) payload.skillId = input.skillId.trim().slice(0, 80);

  try {
    await setDoc(doc(db, 'users', uid, 'studyNotes', id), payload);
    const now = Date.now();
    return {
      id,
      ownerId: uid,
      title,
      content,
      skillId: payload.skillId as string | undefined,
      createdAtMs: now,
      updatedAtMs: now,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function updateStudyNote(
  id: string,
  input: { title: string; content: string; skillId?: string }
): Promise<void> {
  const uid = requireUid();
  const safeId = sanitizeDocId(id);
  const title = input.title.trim().slice(0, 160);
  const content = input.content.trim().slice(0, 5000);
  if (title.length < 1 || content.length < 1) {
    throw new Error('Title and content are required.');
  }
  const path = `users/${uid}/studyNotes/${safeId}`;
  const patch: Record<string, unknown> = {
    title,
    content,
    updatedAt: serverTimestamp(),
  };
  if (input.skillId !== undefined && input.skillId.trim()) {
    patch.skillId = input.skillId.trim().slice(0, 80);
  }
  try {
    await updateDoc(doc(db, 'users', uid, 'studyNotes', safeId), patch);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function deleteStudyNote(id: string): Promise<void> {
  const uid = requireUid();
  const safeId = sanitizeDocId(id);
  const path = `users/${uid}/studyNotes/${safeId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'studyNotes', safeId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

// --- Saved Mentors ---

export async function listSavedMentorsCloud(): Promise<CloudSavedMentor[]> {
  const uid = requireUid();
  const path = `users/${uid}/savedMentors`;
  try {
    const q = query(
      collection(db, 'users', uid, 'savedMentors'),
      where('ownerId', '==', uid),
      limit(50)
    );
    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        ownerId: String(data.ownerId ?? uid),
        mentorId: String(data.mentorId ?? d.id),
        displayName: String(data.displayName ?? ''),
        city: String(data.city ?? ''),
        createdAtMs: toMs(data.createdAt),
      };
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveMentorCloud(mentor: {
  mentorId: number | string;
  displayName: string;
  city: string;
}): Promise<void> {
  const uid = requireUid();
  const mentorId = sanitizeDocId(String(mentor.mentorId));
  const path = `users/${uid}/savedMentors/${mentorId}`;
  try {
    await setDoc(doc(db, 'users', uid, 'savedMentors', mentorId), {
      ownerId: uid,
      mentorId,
      displayName: mentor.displayName.trim().slice(0, 120) || 'Mentor',
      city: mentor.city.trim().slice(0, 100),
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function deleteSavedMentorCloud(mentorId: number | string): Promise<void> {
  const uid = requireUid();
  const safeMentorId = sanitizeDocId(String(mentorId));
  const path = `users/${uid}/savedMentors/${safeMentorId}`;
  try {
    await deleteDoc(doc(db, 'users', uid, 'savedMentors', safeMentorId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}
