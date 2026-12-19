import React, { useMemo, useRef, useState } from 'react';
import { Lock, Paperclip, Wallet } from 'lucide-react';
import {
  type AuthUser,
  type AvailabilitySlot,
  type Category,
  ConnectionMode,
  GrantStatus,
  type MentorApplicationRecord,
  type MentorGrantRecord,
} from '../types/models';
import { validateEvidenceFile } from '../utils/validation';
import {
  ConnectionStatusBar,
  GrantStatusBadge,
  NoteCallout,
  SkillgrahCard,
  SkillgrahPrimaryButton,
  SkillgrahSecondaryButton,
  StatusLabel,
} from '../components/BrandComponents';

interface MentorScreenProps {
  currentUser: AuthUser | null;
  categories: Category[];
  myApplications: MentorApplicationRecord[];
  myGrants: MentorGrantRecord[];
  myAvailability: AvailabilitySlot[];
  connectionMode: ConnectionMode;
  pendingOutboxCount: number;
  isBusy: boolean;
  onSubmitApplication: (
    name: string,
    email: string,
    phone: string,
    categoryName: string,
    skillTitle: string,
    level: string,
    experience: string,
    consent: boolean
  ) => void;
  onAddAvailability: (
    skillId: string,
    level: string,
    weekday: string,
    start: string,
    end: string,
    format: string
  ) => void;
  onOpenSettings: () => void;
}

export const MentorScreen: React.FC<MentorScreenProps> = ({
  currentUser,
  categories,
  myApplications,
  myGrants,
  myAvailability,
  connectionMode,
  pendingOutboxCount,
  isBusy,
  onSubmitApplication,
  onAddAvailability,
  onOpenSettings,
}) => {
  const [name, setName] = useState(currentUser?.displayName ?? '');
  const [email, setEmail] = useState(currentUser?.email ?? '');
  const [phone, setPhone] = useState('');
  const [selectedCategory, setSelectedCategory] = useState(categories[0]?.name ?? '');
  const [skillTitle, setSkillTitle] = useState('');
  const [selectedLevel, setSelectedLevel] = useState('Beginner');
  const [experience, setExperience] = useState('');
  const [consent, setConsent] = useState(false);

  const fileInputRef = useRef<HTMLInputElement>(null);
  const [evidenceStatus, setEvidenceStatus] = useState<string | null>(null);
  const [evidenceIsError, setEvidenceIsError] = useState(false);

  const approvedGrants = useMemo(
    () => myGrants.filter((g) => g.status === GrantStatus.APPROVED),
    [myGrants]
  );
  const [selectedGrantIdx, setSelectedGrantIdx] = useState(0);
  const [avWeekday, setAvWeekday] = useState('Saturday');
  const [avStart, setAvStart] = useState('10:00');
  const [avEnd, setAvEnd] = useState('11:30');
  const [avFormat, setAvFormat] = useState('at_home');

  const handleEvidenceChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const err = validateEvidenceFile(file.type, file.size);
    if (err) {
      setEvidenceIsError(true);
      setEvidenceStatus(err);
    } else {
      setEvidenceIsError(false);
      setEvidenceStatus(
        `Validated: ${file.name} (${Math.round(file.size / 1024)} KB). Upload sends to Flask /evidence endpoint once connected.`
      );
    }
  };

  const safeIdx = approvedGrants.length > 0 ? Math.min(selectedGrantIdx, approvedGrants.length - 1) : 0;
  const chosenGrant = approvedGrants[safeIdx];

  return (
    <div className="max-w-4xl mx-auto px-4 md:px-8 py-5 space-y-4">
      <div>
        <h1 className="text-3xl font-semibold text-deep-navy">Teach on SKILLGRAH</h1>
        <p className="text-sm text-muted-ink mt-1.5 leading-relaxed">
          No formal degree is mandatory—anyone with demonstrated skill can apply. Approval is strictly human-reviewed for each exact subject and level.
        </p>
        <div className="mt-3">
          <ConnectionStatusBar
            mode={connectionMode}
            pendingOutboxCount={pendingOutboxCount}
            onOpenSettings={onOpenSettings}
          />
        </div>
      </div>

      <NoteCallout
        accent="purple"
        text="Subject + Level rule: Approval for Python — Beginner does NOT approve Python — Intermediate or Graphic Design — Beginner. Every subject and level requires its own application and manual interview."
      />

      {/* My grants */}
      <SkillgrahCard>
        <h2 className="font-editorial text-xl font-semibold text-deep-navy">
          My Subject + Level Grants
        </h2>
        <div className="mt-2.5">
          {myGrants.length === 0 ? (
            <p className="text-xs text-muted-ink leading-relaxed">
              {connectionMode === ConnectionMode.CONNECTED_LIVE && currentUser
                ? 'No server-recorded grants for your account yet.'
                : 'Sign in against the live Flask server to inspect verified grants. Local mode never issues approvals.'}
            </p>
          ) : (
            <div className="divide-y divide-border-line">
              {myGrants.map((grant) => (
                <div key={grant.id} className="py-2.5 flex items-center justify-between gap-3">
                  <div className="min-w-0">
                    <div className="text-sm font-semibold text-deep-navy">
                      {grant.skillTitle} — {grant.level}
                    </div>
                    {grant.rationale && (
                      <div className="text-xs text-muted-ink mt-0.5">Reason: {grant.rationale}</div>
                    )}
                  </div>
                  <GrantStatusBadge status={grant.status} />
                </div>
              ))}
            </div>
          )}
        </div>
      </SkillgrahCard>

      {/* Applications timeline */}
      {myApplications.length > 0 && (
        <section className="space-y-3">
          <h2 className="text-2xl font-semibold text-deep-navy">Applications & Interviews</h2>
          {myApplications.map((app) => (
            <SkillgrahCard key={app.id}>
              <div className="flex items-center justify-between gap-3">
                <div>
                  <div className="text-base font-semibold text-deep-navy">
                    {app.skillTitle} — {app.level}
                  </div>
                  <div className="text-xs text-muted-ink mt-0.5">Updated {app.updatedAt}</div>
                </div>
                <GrantStatusBadge status={app.status} />
              </div>
              {app.interviewScheduledAt && (
                <div className="mt-2">
                  <StatusLabel label={`Interview: ${app.interviewScheduledAt}`} tone="purple" />
                </div>
              )}
              {app.decisionRationale && (
                <p className="mt-2 text-xs text-deep-navy">
                  <span className="font-semibold">Reviewer rationale:</span> {app.decisionRationale}
                </p>
              )}
            </SkillgrahCard>
          ))}
        </section>
      )}

      {/* Availability manager */}
      <SkillgrahCard>
        <div className="flex items-center gap-2">
          {approvedGrants.length === 0 && <Lock className="w-4 h-4 text-status-warning shrink-0" />}
          <h2 className="font-editorial text-xl font-semibold text-deep-navy">Availability Slots</h2>
        </div>

        {approvedGrants.length === 0 || connectionMode !== ConnectionMode.CONNECTED_LIVE ? (
          <p className="text-xs text-status-warning mt-2 leading-relaxed">
            Locked: You can publish availability only for a subject and level with an active server-approved grant from Flask.
          </p>
        ) : (
          <div className="mt-3 space-y-3">
            <div className="flex flex-wrap gap-2">
              {approvedGrants.map((g, idx) => (
                <button
                  key={g.id}
                  type="button"
                  onClick={() => setSelectedGrantIdx(idx)}
                  className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                    idx === safeIdx
                      ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
                      : 'bg-soft-surface text-deep-navy border-border-line'
                  }`}
                >
                  {g.skillTitle} ({g.level})
                </button>
              ))}
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
              <input
                type="text"
                value={avWeekday}
                onChange={(e) => setAvWeekday(e.target.value)}
                placeholder="Weekday"
                aria-label="Weekday"
                className="px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
              <input
                type="text"
                value={avStart}
                onChange={(e) => setAvStart(e.target.value)}
                placeholder="Start (e.g. 10:00)"
                aria-label="Start time"
                className="px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
              <input
                type="text"
                value={avEnd}
                onChange={(e) => setAvEnd(e.target.value)}
                placeholder="End (e.g. 11:30)"
                aria-label="End time"
                className="px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
            </div>
            <div className="flex flex-wrap gap-2">
              {['at_home', 'trainer_location', 'online'].map((fmt) => (
                <button
                  key={fmt}
                  type="button"
                  onClick={() => setAvFormat(fmt)}
                  className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                    avFormat === fmt
                      ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
                      : 'bg-soft-surface text-deep-navy border-border-line'
                  }`}
                >
                  {fmt.replace(/_/g, ' ')}
                </button>
              ))}
            </div>
            {chosenGrant && (
              <SkillgrahPrimaryButton
                disabled={isBusy}
                className="w-full"
                onClick={() =>
                  onAddAvailability(
                    chosenGrant.skillId,
                    chosenGrant.level,
                    avWeekday,
                    avStart,
                    avEnd,
                    avFormat
                  )
                }
              >
                Add Slot for {chosenGrant.level}
              </SkillgrahPrimaryButton>
            )}
          </div>
        )}

        {myAvailability.length > 0 && (
          <div className="mt-3 pt-3 border-t border-border-line space-y-1">
            {myAvailability.map((slot) => (
              <div key={slot.id} className="text-xs text-deep-navy tabular-nums">
                {slot.skillTitle} ({slot.level}) · {slot.weekdayLabel} {slot.startTime}–{slot.endTime} ·{' '}
                {slot.format}
              </div>
            ))}
          </div>
        )}
      </SkillgrahCard>

      {/* Apply to teach form */}
      <SkillgrahCard>
        <h2 className="text-2xl font-semibold text-deep-navy">Apply to teach a skill & level</h2>
        <p className="text-xs text-muted-ink mt-1">
          Each application covers one exact subject and level. Reviewed manually by an administrator.
        </p>

        <form
          className="mt-4 space-y-3"
          onSubmit={(e) => {
            e.preventDefault();
            const catName = selectedCategory || categories[0]?.name || '';
            onSubmitApplication(name, email, phone, catName, skillTitle, selectedLevel, experience, consent);
          }}
        >
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-deep-navy mb-1">Full name</label>
              <input
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-deep-navy mb-1">Email</label>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-deep-navy mb-1">
                Indian mobile number
              </label>
              <input
                type="tel"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="+91 9876543210"
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-deep-navy mb-1">Category</label>
              <select
                value={selectedCategory || categories[0]?.name || ''}
                onChange={(e) => setSelectedCategory(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              >
                {categories.map((cat) => (
                  <option key={cat.slug} value={cat.name}>
                    {cat.name}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-deep-navy mb-1">
              Exact skill you want to teach
            </label>
            <input
              type="text"
              value={skillTitle}
              onChange={(e) => setSkillTitle(e.target.value)}
              placeholder="e.g. Introduction to Python"
              className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
            />
          </div>

          <div>
            <span className="block text-xs font-semibold text-deep-navy mb-1.5">Requested level</span>
            <div className="flex flex-wrap gap-2">
              {['Beginner', 'Intermediate', 'Advanced'].map((lvl) => (
                <button
                  key={lvl}
                  type="button"
                  onClick={() => setSelectedLevel(lvl)}
                  className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                    selectedLevel === lvl
                      ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
                      : 'bg-soft-surface text-deep-navy border-border-line'
                  }`}
                >
                  {lvl}
                </button>
              ))}
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-deep-navy mb-1">
              Demonstrated experience & examples
            </label>
            <textarea
              rows={3}
              value={experience}
              onChange={(e) => setExperience(e.target.value)}
              className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
            />
          </div>

          <div>
            <input
              ref={fileInputRef}
              type="file"
              accept="image/jpeg,image/png,image/webp,application/pdf"
              className="hidden"
              onChange={handleEvidenceChange}
            />
            <SkillgrahSecondaryButton
              className="w-full"
              onClick={() => fileInputRef.current?.click()}
            >
              <Paperclip className="w-4 h-4" />
              Attach portfolio image or PDF
            </SkillgrahSecondaryButton>
            {evidenceStatus && (
              <p
                className={`mt-1.5 text-xs ${
                  evidenceIsError ? 'text-status-danger' : 'text-status-success'
                }`}
              >
                {evidenceStatus}
              </p>
            )}
          </div>

          <label className="flex items-start gap-2.5 cursor-pointer pt-1">
            <input
              type="checkbox"
              checked={consent}
              onChange={(e) => setConsent(e.target.checked)}
              className="mt-0.5 accent-brand-purple"
            />
            <span className="text-xs text-deep-navy leading-relaxed">
              I confirm my details are accurate and understand approval is manual and never automatic.
            </span>
          </label>

          <SkillgrahPrimaryButton
            type="submit"
            useGold
            disabled={isBusy || connectionMode !== ConnectionMode.CONNECTED_LIVE}
            className="w-full"
          >
            Submit Application to Flask
          </SkillgrahPrimaryButton>
          {connectionMode !== ConnectionMode.CONNECTED_LIVE && (
            <p className="text-xs text-status-warning">
              Connect to the live Flask server to submit an application for human review.
            </p>
          )}
        </form>
      </SkillgrahCard>

      {/* Disabled Earnings card */}
      <SkillgrahCard>
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Wallet className="w-5 h-5 text-muted-ink" />
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">Mentor Earnings</h2>
          </div>
          <StatusLabel label="Disabled" tone="neutral" />
        </div>
        <p className="text-xs text-muted-ink mt-2 leading-relaxed">
          Payouts and earnings remain disabled until SKILLGRAH payment gateway rules and pricing are formally configured.
        </p>
      </SkillgrahCard>
    </div>
  );
};
