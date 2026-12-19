/**
 * Mirrors SKILLGRAH Flask backend input rules (app/services/__init__.py) for responsive UX.
 * Note: Client validation never replaces authoritative Flask server-side validation.
 */

const EMAIL_REGEX = /^[^@\s]{1,64}@[^@\s]+\.[^@\s]+$/;
const PHONE_ALLOWED_REGEX = /^\+?[\d\-\s()]+$/;
const MARKUP_SCHEME_REGEX = /(?:javascript|data|vbscript):\S+/i;

export const ALLOWED_EVIDENCE_MIME_TYPES = new Set([
  'image/jpeg',
  'image/png',
  'image/webp',
  'application/pdf',
]);

export const MAX_EVIDENCE_BYTES = 5 * 1024 * 1024; // 5 MB limit

export function isValidEmail(raw: string): boolean {
  return EMAIL_REGEX.test(raw.trim());
}

/**
 * Exact parity with Flask contact_key(): returns lowercase email or canonical +91XXXXXXXXXX.
 */
export function normalizeContactKey(raw: string): string | null {
  const value = raw.trim();
  if (!value) return null;
  if (EMAIL_REGEX.test(value)) return value.toLowerCase();
  if (!PHONE_ALLOWED_REGEX.test(value)) return null;
  let digits = value.replace(/\D/g, '');
  if (digits.length === 11 && digits.startsWith('0')) digits = digits.slice(1);
  if (digits.length === 12 && digits.startsWith('91')) digits = digits.slice(2);
  if (digits.length === 10 && '6789'.includes(digits[0])) {
    return `+91${digits}`;
  }
  return null;
}

export function hasUnsafeMarkup(value: string): boolean {
  return value.includes('<') || value.includes('>') || MARKUP_SCHEME_REGEX.test(value);
}

export function validateField(
  raw: string,
  label: string,
  minLen = 1,
  maxLen = 200,
  required = true,
  rejectMarkup = false
): string | null {
  const v = raw.trim();
  if (!v) return required ? `${label} is required.` : null;
  if (v.length < minLen || v.length > maxLen) {
    return `${label} must be ${minLen} to ${maxLen} characters.`;
  }
  if (rejectMarkup && hasUnsafeMarkup(v)) {
    return `${label} contains invalid markup.`;
  }
  return null;
}

export function validatePassword(raw: string): string | null {
  return raw.length < 12 ? 'Password must be at least 12 characters.' : null;
}

/** Public registration strictly allows only 'learner' or 'trainer' (mentor), never 'admin'. */
export function isAllowedPublicRegistrationRole(apiRole: string): boolean {
  return apiRole === 'learner' || apiRole === 'trainer';
}

export function validateEvidenceFile(mimeType: string | null | undefined, sizeBytes: number): string | null {
  if (!mimeType || !ALLOWED_EVIDENCE_MIME_TYPES.has(mimeType)) {
    return 'Only JPG, PNG, WebP, or PDF files are accepted.';
  }
  if (sizeBytes <= 0) return 'Selected file appears empty.';
  if (sizeBytes > MAX_EVIDENCE_BYTES) return 'File exceeds the 5 MB limit.';
  return null;
}

export function isValidServerUrl(raw: string): boolean {
  const trimmed = raw.trim().replace(/\/+$/, '');
  if (!trimmed) return true; // Empty explicitly selects Demo Preview mode
  const lower = trimmed.toLowerCase();
  const isHttps = lower.startsWith('https://');
  const isLoopbackHttp =
    lower.startsWith('http://10.0.2.2') ||
    lower.startsWith('http://localhost') ||
    lower.startsWith('http://127.0.0.1');
  return (isHttps || isLoopbackHttp) && !trimmed.includes(' ');
}
