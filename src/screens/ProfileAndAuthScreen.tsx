import React, { useState } from 'react';
import { Bell, RefreshCw, Shield, Trash2 } from 'lucide-react';
import {
  APP_STRINGS,
  type AuthUser,
  ConnectionMode,
  type NotificationItem,
  type PendingOutboxItem,
  type SavedMentorRef,
  UserRole,
  userRoleLabel,
} from '../types/models';
import {
  ConnectionStatusBar,
  NoteCallout,
  SkillgrahCard,
  SkillgrahEmblemBadge,
  SkillgrahPrimaryButton,
  SkillgrahSecondaryButton,
  StatusLabel,
} from '../components/BrandComponents';

interface ProfileAndAuthScreenProps {
  currentUser: AuthUser | null;
  connectionMode: ConnectionMode;
  pendingOutbox: PendingOutboxItem[];
  savedMentors: SavedMentorRef[];
  notifications: NotificationItem[];
  isBusy: boolean;
  onLogin: (email: string, password: string) => void;
  onRegister: (
    email: string,
    password: string,
    name: string,
    role: UserRole,
    isMinor: boolean
  ) => void;
  onLogout: () => void;
  onRequestPasswordReset: (email: string) => void;
  onRequestEmailVerification: () => void;
  onSubmitGuardianConsent: (
    name: string,
    contact: string,
    scope: string,
    confirmed: boolean
  ) => void;
  onSubmitContact: (name: string, email: string, message: string) => void;
  onSubmitSafetyReport: (
    category: string,
    targetType: string,
    targetLabel: string,
    desc: string
  ) => void;
  onFlushOutbox: () => void;
  onDiscardOutbox: (id: number) => void;
  onOpenAdminConsole: () => void;
  onOpenSettings: () => void;
  initialReportTarget?: string;
}

export const ProfileAndAuthScreen: React.FC<ProfileAndAuthScreenProps> = ({
  currentUser,
  connectionMode,
  pendingOutbox,
  savedMentors,
  notifications,
  isBusy,
  onLogin,
  onRegister,
  onLogout,
  onRequestPasswordReset,
  onRequestEmailVerification,
  onSubmitGuardianConsent,
  onSubmitContact,
  onSubmitSafetyReport,
  onFlushOutbox,
  onDiscardOutbox,
  onOpenAdminConsole,
  onOpenSettings,
  initialReportTarget = '',
}) => {
  const [selectedTab, setSelectedTab] = useState<0 | 1 | 2>(0); // 0=Login, 1=Register, 2=Reset
  const [loginEmail, setLoginEmail] = useState('');
  const [loginPass, setLoginPass] = useState('');
  const [regName, setRegName] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regPass, setRegPass] = useState('');
  // Strictly Learner or Mentor ONLY — never Admin
  const [regRole, setRegRole] = useState<UserRole>(UserRole.LEARNER);
  const [regIsMinor, setRegIsMinor] = useState(false);
  const [resetEmail, setResetEmail] = useState('');

  // Guardian consent
  const [gName, setGName] = useState('');
  const [gContact, setGContact] = useState('');
  const [gScope, setGScope] = useState('Supervised learning sessions and platform enquiries');
  const [gConfirmed, setGConfirmed] = useState(false);

  // Contact & support
  const [cName, setCName] = useState(currentUser?.displayName ?? '');
  const [cEmail, setCEmail] = useState(currentUser?.email ?? '');
  const [cMsg, setCMsg] = useState('');

  // Safety report
  const [sCategory, setSCategory] = useState('Conduct or safety');
  const [sTarget, setSTarget] = useState(initialReportTarget);
  const [sDesc, setSDesc] = useState('');

  return (
    <div className="max-w-4xl mx-auto px-4 md:px-8 py-5 space-y-4">
      {/* Header */}
      <div>
        <div className="flex items-center gap-3">
          <SkillgrahEmblemBadge sizeClass="w-11 h-11" />
          <div>
            <h1 className="text-2xl font-semibold text-deep-navy">
              {currentUser ? currentUser.displayName : 'Account & Safety'}
            </h1>
            <p className="text-xs text-muted-ink">
              {currentUser
                ? `${userRoleLabel(currentUser.role)} · ${currentUser.email}`
                : 'Flask-authoritative sign-in & guardian safety'}
            </p>
          </div>
        </div>
        <div className="mt-3">
          <ConnectionStatusBar
            mode={connectionMode}
            pendingOutboxCount={pendingOutbox.length}
            onOpenSettings={onOpenSettings}
          />
        </div>
      </div>

      {/* Auth card or Signed-in overview */}
      {!currentUser ? (
        <SkillgrahCard>
          <div className="flex border-b border-border-line mb-4">
            {(['Sign in', 'Register', 'Reset'] as const).map((label, idx) => (
              <button
                key={label}
                type="button"
                onClick={() => setSelectedTab(idx as 0 | 1 | 2)}
                className={`flex-1 py-2.5 text-sm font-semibold border-b-2 transition-colors cursor-pointer ${
                  selectedTab === idx
                    ? 'border-brand-purple text-brand-purple'
                    : 'border-transparent text-muted-ink hover:text-deep-navy'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          {connectionMode !== ConnectionMode.CONNECTED_LIVE && (
            <NoteCallout
              accent="warning"
              text="Sign-in and registration require a connected SKILLGRAH Flask server. No local passwords, fake accounts, or hardcoded admin logins exist in this app."
              className="mb-4"
            />
          )}

          {selectedTab === 0 && (
            <form
              className="space-y-3"
              onSubmit={(e) => {
                e.preventDefault();
                onLogin(loginEmail, loginPass);
              }}
            >
              <div>
                <label className="block text-xs font-semibold text-deep-navy mb-1">Email</label>
                <input
                  type="email"
                  value={loginEmail}
                  onChange={(e) => setLoginEmail(e.target.value)}
                  className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-deep-navy mb-1">Password</label>
                <input
                  type="password"
                  value={loginPass}
                  onChange={(e) => setLoginPass(e.target.value)}
                  className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                />
              </div>
              <SkillgrahPrimaryButton
                type="submit"
                disabled={isBusy || connectionMode !== ConnectionMode.CONNECTED_LIVE}
                className="w-full"
              >
                Sign in via Flask
              </SkillgrahPrimaryButton>
            </form>
          )}

          {selectedTab === 1 && (
            <form
              className="space-y-3"
              onSubmit={(e) => {
                e.preventDefault();
                onRegister(regEmail, regPass, regName, regRole, regIsMinor);
              }}
            >
              <div>
                <span className="block text-xs font-semibold text-muted-ink mb-1.5">
                  Account type (Admin cannot self-register)
                </span>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() => setRegRole(UserRole.LEARNER)}
                    className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                      regRole === UserRole.LEARNER
                        ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
                        : 'bg-soft-surface text-deep-navy border-border-line'
                    }`}
                  >
                    Learner
                  </button>
                  <button
                    type="button"
                    onClick={() => setRegRole(UserRole.MENTOR)}
                    className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                      regRole === UserRole.MENTOR
                        ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
                        : 'bg-soft-surface text-deep-navy border-border-line'
                    }`}
                  >
                    Mentor Applicant
                  </button>
                </div>
              </div>

              <input
                type="text"
                value={regName}
                onChange={(e) => setRegName(e.target.value)}
                placeholder="Full name"
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
              <input
                type="email"
                value={regEmail}
                onChange={(e) => setRegEmail(e.target.value)}
                placeholder="Email"
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
              <input
                type="password"
                value={regPass}
                onChange={(e) => setRegPass(e.target.value)}
                placeholder="Password (min 12 characters)"
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />

              {regRole === UserRole.LEARNER && (
                <label className="flex items-start gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={regIsMinor}
                    onChange={(e) => setRegIsMinor(e.target.checked)}
                    className="mt-0.5 accent-brand-purple"
                  />
                  <span className="text-xs text-deep-navy">
                    Learner is under 18 (requires guardian consent; contact stays private)
                  </span>
                </label>
              )}

              <SkillgrahPrimaryButton
                type="submit"
                disabled={isBusy || connectionMode !== ConnectionMode.CONNECTED_LIVE}
                className="w-full"
              >
                Create Account on Flask
              </SkillgrahPrimaryButton>
            </form>
          )}

          {selectedTab === 2 && (
            <form
              className="space-y-3"
              onSubmit={(e) => {
                e.preventDefault();
                onRequestPasswordReset(resetEmail);
              }}
            >
              <input
                type="email"
                value={resetEmail}
                onChange={(e) => setResetEmail(e.target.value)}
                placeholder="Registered email"
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
              <SkillgrahSecondaryButton
                type="submit"
                disabled={isBusy || connectionMode !== ConnectionMode.CONNECTED_LIVE}
                className="w-full"
              >
                Request password reset
              </SkillgrahSecondaryButton>
            </form>
          )}
        </SkillgrahCard>
      ) : (
        <>
          <SkillgrahCard>
            <div className="flex flex-wrap gap-2">
              <StatusLabel label={userRoleLabel(currentUser.role)} tone="purple" />
              <StatusLabel
                label={currentUser.emailVerified ? 'Email verified' : 'Email unverified'}
                tone={currentUser.emailVerified ? 'success' : 'warning'}
              />
              {currentUser.isMinor && (
                <StatusLabel
                  label={
                    currentUser.guardianConsentVerified
                      ? 'Minor · Guardian consent recorded'
                      : 'Minor · Guardian consent needed'
                  }
                  tone={currentUser.guardianConsentVerified ? 'success' : 'danger'}
                />
              )}
            </div>
            <div className="mt-4 flex flex-wrap gap-2.5">
              {!currentUser.emailVerified && (
                <SkillgrahSecondaryButton disabled={isBusy} onClick={onRequestEmailVerification}>
                  Verify email
                </SkillgrahSecondaryButton>
              )}
              <SkillgrahPrimaryButton disabled={isBusy} onClick={onLogout}>
                Log out
              </SkillgrahPrimaryButton>
            </div>
            {currentUser.role === UserRole.ADMIN && (
              <div className="mt-3">
                <SkillgrahPrimaryButton useGold className="w-full" onClick={onOpenAdminConsole}>
                  Open Admin Console
                </SkillgrahPrimaryButton>
              </div>
            )}
          </SkillgrahCard>

          <SkillgrahCard>
            <div className="flex items-center gap-2 mb-2">
              <Bell className="w-5 h-5 text-brand-purple" />
              <h2 className="font-editorial text-xl font-semibold text-deep-navy">Notifications</h2>
            </div>
            {notifications.length === 0 ? (
              <p className="text-xs text-muted-ink">No notifications from Flask yet.</p>
            ) : (
              <div className="space-y-2">
                {notifications.map((n) => (
                  <div key={n.id} className="text-sm">
                    <div className="font-semibold text-deep-navy">{n.title}</div>
                    <div className="text-xs text-muted-ink">
                      {n.message} · {n.createdAt}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </SkillgrahCard>
        </>
      )}

      {/* Guardian consent */}
      <SkillgrahCard>
        <div className="flex items-center gap-2 mb-1.5">
          <Shield className="w-5 h-5 text-brand-purple" />
          <h2 className="font-editorial text-xl font-semibold text-deep-navy">
            Guardian Consent & Minor Safety
          </h2>
        </div>
        <p className="text-xs text-muted-ink leading-relaxed mb-3">
          Minors&apos; phone numbers, emails, and exact addresses are never exposed publicly. Consent records require live Flask acknowledgement and legal policy review.
        </p>
        <form
          className="space-y-2.5"
          onSubmit={(e) => {
            e.preventDefault();
            onSubmitGuardianConsent(gName, gContact, gScope, gConfirmed);
          }}
        >
          <input
            type="text"
            value={gName}
            onChange={(e) => setGName(e.target.value)}
            placeholder="Parent / Guardian full name"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <input
            type="text"
            value={gContact}
            onChange={(e) => setGContact(e.target.value)}
            placeholder="Guardian email or Indian mobile"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <input
            type="text"
            value={gScope}
            onChange={(e) => setGScope(e.target.value)}
            placeholder="Consent scope"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <label className="flex items-start gap-2 cursor-pointer">
            <input
              type="checkbox"
              checked={gConfirmed}
              onChange={(e) => setGConfirmed(e.target.checked)}
              className="mt-0.5 accent-brand-purple"
            />
            <span className="text-xs text-deep-navy">
              I am the legal parent/guardian and consent to supervised participation.
            </span>
          </label>
          <SkillgrahSecondaryButton
            type="submit"
            disabled={isBusy || !currentUser || connectionMode !== ConnectionMode.CONNECTED_LIVE}
            className="w-full"
          >
            Submit Guardian Consent
          </SkillgrahSecondaryButton>
        </form>
      </SkillgrahCard>

      {/* Pending Outbox */}
      <SkillgrahCard>
        <div className="flex items-center justify-between gap-3 mb-2">
          <h2 className="font-editorial text-xl font-semibold text-deep-navy tabular-nums">
            Pending Outbox ({pendingOutbox.length})
          </h2>
          <button
            type="button"
            onClick={onFlushOutbox}
            disabled={isBusy || pendingOutbox.length === 0}
            aria-label="Retry sync"
            className="p-2 rounded hover:bg-subtle-surface text-brand-purple disabled:opacity-35 cursor-pointer"
          >
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>

        {pendingOutbox.length === 0 ? (
          <p className="text-xs text-muted-ink">No queued offline drafts.</p>
        ) : (
          <div className="divide-y divide-border-line">
            {pendingOutbox.map((item) => (
              <div key={item.id} className="py-2.5 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <StatusLabel label="Pending sync" tone="gold" />
                  <div className="text-sm text-deep-navy mt-1">{item.summary}</div>
                  {item.lastError && (
                    <div className="text-xs text-status-danger mt-0.5">{item.lastError}</div>
                  )}
                </div>
                <button
                  type="button"
                  onClick={() => onDiscardOutbox(item.id)}
                  aria-label="Discard draft"
                  className="p-2 rounded hover:bg-status-danger-bg text-status-danger cursor-pointer shrink-0"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            ))}
          </div>
        )}
      </SkillgrahCard>

      {/* Saved mentors */}
      {savedMentors.length > 0 && (
        <SkillgrahCard>
          <h2 className="font-editorial text-xl font-semibold text-deep-navy mb-2">
            Saved Mentors (Bookmarks)
          </h2>
          <div className="space-y-1.5">
            {savedMentors.map((m) => (
              <div key={m.mentorId} className="text-sm text-deep-navy">
                {m.displayName} · <span className="text-muted-ink">{m.city}</span>
              </div>
            ))}
          </div>
        </SkillgrahCard>
      )}

      {/* Safety report */}
      <SkillgrahCard>
        <h2 className="font-editorial text-xl font-semibold text-deep-navy mb-2">
          Report a Safety or Policy Concern
        </h2>
        <div className="flex flex-wrap gap-2 mb-3">
          {['Conduct or safety', 'Unapproved teaching', 'Privacy'].map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setSCategory(cat)}
              className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                sCategory === cat
                  ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
                  : 'bg-soft-surface text-deep-navy border-border-line'
              }`}
            >
              {cat}
            </button>
          ))}
        </div>
        <form
          className="space-y-2.5"
          onSubmit={(e) => {
            e.preventDefault();
            onSubmitSafetyReport(sCategory, 'general', sTarget, sDesc);
            setSDesc('');
          }}
        >
          <input
            type="text"
            value={sTarget}
            onChange={(e) => setSTarget(e.target.value)}
            placeholder="Person, skill, or booking ref"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <textarea
            rows={3}
            value={sDesc}
            onChange={(e) => setSDesc(e.target.value)}
            placeholder="What happened? (min 10 chars)"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <SkillgrahPrimaryButton type="submit" disabled={isBusy} className="w-full">
            {connectionMode === ConnectionMode.CONNECTED_LIVE
              ? 'Submit Report to Team'
              : 'Queue Safety Report Draft'}
          </SkillgrahPrimaryButton>
        </form>
      </SkillgrahCard>

      {/* Contact & Support */}
      <SkillgrahCard>
        <h2 className="font-editorial text-xl font-semibold text-deep-navy mb-2">
          Contact & Support
        </h2>
        <form
          className="space-y-2.5"
          onSubmit={(e) => {
            e.preventDefault();
            onSubmitContact(cName, cEmail, cMsg);
            setCMsg('');
          }}
        >
          <input
            type="text"
            value={cName}
            onChange={(e) => setCName(e.target.value)}
            placeholder="Name"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <input
            type="email"
            value={cEmail}
            onChange={(e) => setCEmail(e.target.value)}
            placeholder="Email"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <textarea
            rows={2}
            value={cMsg}
            onChange={(e) => setCMsg(e.target.value)}
            placeholder="Message"
            className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
          />
          <SkillgrahSecondaryButton type="submit" disabled={isBusy} className="w-full">
            Send message
          </SkillgrahSecondaryButton>
        </form>
      </SkillgrahCard>

      <NoteCallout accent="purple" text={`Privacy Policy & Terms: ${APP_STRINGS.legalPlaceholder}`} />
    </div>
  );
};
