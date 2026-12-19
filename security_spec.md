# SKILLGRAH Firestore Security Specification

## 1. Data Invariants

1. **Identity Isolation**: Every document under `/users/{userId}/*` is strictly owned by `userId`. Only a signed-in, email-verified user whose `request.auth.uid == userId` may access their documents.
2. **PII Split Collection**: Personal data (`email`, `displayName`) lives exclusively under `/users/{userId}/private/profile` and is never exposed to other users or blanket queries.
3. **Immutable Ownership & Timestamps**: `ownerId`, `uid`, and `createdAt` cannot be modified after creation. All `createdAt`/`updatedAt` fields must equal `request.time`.
4. **Strict Field Allowlisting**: Every create enforces `keys().hasAll(...)` and `keys().hasOnly(...)`; every update validates via `isValid<Entity>(incoming())` AND restricts modified fields via `incoming().diff(existing()).affectedKeys().hasOnly(...)`.
5. **URL Scheme Guard**: Every `WorkspaceLink.url` must start with `https://` and stay within `1000` characters (blocks `javascript:`, `data:`, `vbscript:` injection).
6. **Privilege Escalation Prevention**: `/admins/{adminUid}` is strictly non-writable from clients. No client-supplied `role` or `isAdmin` field is accepted on any user document.
7. **Default Deny**: Top-level catch-all denies all reads and writes to unmatched paths, including `/test/connection`.

## 2. The "Dirty Dozen" Attack Payloads

All 12 payloads below MUST yield `PERMISSION_DENIED`:

1. **Cross-User Profile Read**: User `alice` reads `/users/bob/private/profile`.
2. **Spoofed UID on Profile Create**: User `alice` writes `{ uid: "bob", email: "a@b.com", displayName: "A", updatedAt: serverTimestamp }` to `/users/alice/private/profile`.
3. **Shadow Field Injection on Profile**: User `alice` writes `{ ..., role: "admin" }` to `/users/alice/private/profile`.
4. **Unverified Email Write**: User with `email_verified: false` attempts to create a `WorkspaceLink`.
5. **Invalid Service Enum**: Writing `service: "gmail_hack"` to `/users/alice/workspaceLinks/l1`.
6. **XSS URL Injection**: Writing `url: "javascript:alert(1)"` to `/users/alice/workspaceLinks/l1`.
7. **Client Timestamp Forgery**: Writing `createdAt: "2020-01-01T00:00:00Z"` instead of `request.time`.
8. **Immutable Field Tampering**: Updating `ownerId` or `createdAt` on an existing `WorkspaceLink`.
9. **ID Poisoning**: Creating a `StudyNote` with document ID exceeding 128 characters or containing spaces/`$`.
10. **Oversized Content DoW**: Creating a `StudyNote` with `content` > 5000 characters.
11. **Admin Self-Promotion**: User `alice` writes `{ enabled: true }` to `/admins/alice`.
12. **Blanket List Query**: User `alice` queries `/users/bob/workspaceLinks` without owning `bob`.
