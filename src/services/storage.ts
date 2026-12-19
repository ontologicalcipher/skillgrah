import type {
  Category,
  PendingOutboxItem,
  PublicMentor,
  SavedMentorRef,
  Skill,
} from '../types/models';

const KEYS = {
  token: 'skillgrah_session_token',
  baseUrl: 'skillgrah_flask_base_url',
  lastSyncMs: 'skillgrah_last_catalog_sync_ms',
  categories: 'skillgrah_cache_categories',
  skills: 'skillgrah_cache_skills',
  mentors: 'skillgrah_cache_mentors',
  savedMentors: 'skillgrah_saved_mentors',
  outbox: 'skillgrah_pending_outbox',
};

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function writeJson<T>(key: string, value: T): void {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Ignore storage quota errors in restricted sandboxes
  }
}

export const storage = {
  getToken(): string | null {
    try {
      return localStorage.getItem(KEYS.token);
    } catch {
      return null;
    }
  },
  saveToken(token: string): void {
    try {
      localStorage.setItem(KEYS.token, token);
    } catch {
      // Ignore
    }
  },
  clearToken(): void {
    try {
      localStorage.removeItem(KEYS.token);
    } catch {
      // Ignore
    }
  },

  getServerBaseUrl(): string {
    try {
      return (localStorage.getItem(KEYS.baseUrl) ?? '').trim().replace(/\/+$/, '');
    } catch {
      return '';
    }
  },
  saveServerBaseUrl(url: string): void {
    try {
      localStorage.setItem(KEYS.baseUrl, url.trim().replace(/\/+$/, ''));
    } catch {
      // Ignore
    }
  },

  getLastCatalogSyncMs(): number {
    try {
      const raw = localStorage.getItem(KEYS.lastSyncMs);
      return raw ? Number(raw) || 0 : 0;
    } catch {
      return 0;
    }
  },
  saveLastCatalogSyncMs(ts: number): void {
    try {
      localStorage.setItem(KEYS.lastSyncMs, String(ts));
    } catch {
      // Ignore
    }
  },

  getCachedCategories(): Category[] {
    return readJson<Category[]>(KEYS.categories, []);
  },
  saveCachedCategories(cats: Category[]): void {
    writeJson(KEYS.categories, cats);
  },

  getCachedSkills(): Skill[] {
    return readJson<Skill[]>(KEYS.skills, []);
  },
  saveCachedSkills(skills: Skill[]): void {
    writeJson(KEYS.skills, skills);
  },

  getCachedMentors(): PublicMentor[] {
    return readJson<PublicMentor[]>(KEYS.mentors, []);
  },
  saveCachedMentors(mentors: PublicMentor[]): void {
    writeJson(KEYS.mentors, mentors);
  },

  getSavedMentors(): SavedMentorRef[] {
    return readJson<SavedMentorRef[]>(KEYS.savedMentors, []);
  },
  saveSavedMentors(refs: SavedMentorRef[]): void {
    writeJson(KEYS.savedMentors, refs);
  },

  getOutbox(): PendingOutboxItem[] {
    return readJson<PendingOutboxItem[]>(KEYS.outbox, []);
  },
  saveOutbox(items: PendingOutboxItem[]): void {
    writeJson(KEYS.outbox, items);
  },
};
