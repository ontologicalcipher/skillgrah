import React, { useState } from 'react';
import { ArrowLeft, Lock } from 'lucide-react';
import {
  type AdminOverview,
  type AuditLogEntry,
  type AuthUser,
  ConnectionMode,
  type EnquiryRecord,
  GrantStatus,
  type InterviewRubric,
  type MentorApplicationRecord,
  type MentorGrantRecord,
  type SafetyReportRecord,
  UserRole,
} from '../types/models';
import {
  GrantStatusBadge,
  SkillgrahCard,
  SkillgrahPrimaryButton,
  SkillgrahSecondaryButton,
  StatusLabel,
} from '../components/BrandComponents';

interface AdminConsoleScreenProps {
  currentUser: AuthUser | null;
  connectionMode: ConnectionMode;
  overview: AdminOverview | null;
  applications: MentorApplicationRecord[];
  grants: MentorGrantRecord[];
  enquiries: EnquiryRecord[];
  safetyReports: SafetyReportRecord[];
  auditLogs: AuditLogEntry[];
  isBusy: boolean;
  onBack: () => void;
  onRefresh: () => void;
  onScheduleInterview: (appId: number, utc: string, note: string) => void;
  onEvaluateInterview: (interviewId: number, rubric: InterviewRubric) => void;
  onUpdateGrantDecision: (grantId: number, status: GrantStatus, reason: string) => void;
  onUpdateEnquiryStatus: (enquiryId: number, status: string, note: string) => void;
}

const SECTIONS = ['Overview', 'Applications', 'Grants', 'Enquiries', 'Reports', 'Audit Log'] as const;

const RubricRange: React.FC<{
  label: string;
  value: number;
  onChange: (v: number) => void;
}> = ({ label, value, onChange }) => (
  <div>
    <div className="flex items-center justify-between text-xs mb-1">
      <span className="text-deep-navy">{label}</span>
      <span className="font-semibold text-brand-purple tabular-nums">{value} / 5</span>
    </div>
    <input
      type="range"
      min={1}
      max={5}
      step={1}
      value={value}
      onChange={(e) => onChange(Number(e.target.value))}
      className="w-full accent-brand-purple cursor-pointer"
    />
  </div>
);

export const AdminConsoleScreen: React.FC<AdminConsoleScreenProps> = ({
  currentUser,
  connectionMode,
  overview,
  applications,
  grants,
  enquiries,
  safetyReports,
  auditLogs,
  isBusy,
  onBack,
  onRefresh,
  onScheduleInterview,
  onEvaluateInterview,
  onUpdateGrantDecision,
  onUpdateEnquiryStatus,
}) => {
  // Defense-in-depth UI check (authoritative enforcement ALWAYS happens on Flask)
  const authorized =
    currentUser?.role === UserRole.ADMIN && connectionMode === ConnectionMode.CONNECTED_LIVE;

  const [activeSection, setActiveSection] = useState(0);
  const [interviewUtc, setInterviewUtc] = useState('2026-12-22T10:00Z');
  const [interviewNote, setInterviewNote] = useState('');
  const [grantReason, setGrantReason] = useState('');

  const [rubricPractical, setRubricPractical] = useState(4);
  const [rubricSubject, setRubricSubject] = useState(4);
  const [rubricComm, setRubricComm] = useState(4);
  const [rubricTeach, setRubricTeach] = useState(4);
  const [rubricSafety, setRubricSafety] = useState(4);
  const [rubricEvidence, setRubricEvidence] = useState('');
  const [rubricRationale, setRubricRationale] = useState('');
  const [rubricOutcome, setRubricOutcome] = useState<GrantStatus>(GrantStatus.APPROVED);

  return (
    <div className="max-w-5xl mx-auto px-4 md:px-8 py-5 space-y-4">
      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={onBack}
          aria-label="Back to Account"
          className="p-2 rounded hover:bg-subtle-surface text-deep-navy cursor-pointer"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
        <h1 className="text-2xl md:text-3xl font-semibold text-deep-navy">Admin Console</h1>
      </div>

      {!authorized ? (
        <SkillgrahCard>
          <div className="flex items-center gap-2 mb-2">
            <Lock className="w-5 h-5 text-status-danger shrink-0" />
            <h2 className="font-editorial text-xl font-semibold text-deep-navy">
              Protected Administrator Area
            </h2>
          </div>
          <p className="text-sm text-muted-ink leading-relaxed">
            Server-verified administrator sign-in via the live Flask backend is required. Admin accounts cannot be self-registered and no credentials are embedded in this app.
          </p>
        </SkillgrahCard>
      ) : (
        <>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2 overflow-x-auto no-scrollbar pb-1">
              {SECTIONS.map((label, idx) => (
                <button
                  key={label}
                  type="button"
                  onClick={() => setActiveSection(idx)}
                  className={`px-3 py-1.5 text-xs font-medium rounded border whitespace-nowrap shrink-0 cursor-pointer ${
                    activeSection === idx
                      ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
                      : 'bg-soft-surface text-deep-navy border-border-line'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>
            <SkillgrahSecondaryButton disabled={isBusy} onClick={onRefresh}>
              Refresh from Flask
            </SkillgrahSecondaryButton>
          </div>

          {activeSection === 0 && (
            <div className="grid grid-cols-2 md:grid-cols-3 gap-3.5">
              {[
                ['New enquiries', overview?.newEnquiries ?? 0],
                ['Pending applications', overview?.pendingApplications ?? 0],
                ['Published skills', overview?.publishedSkills ?? 0],
                ['Active mentors', overview?.activeMentors ?? 0],
                ['Open safety reports', overview?.openSafetyReports ?? 0],
                ['Contact messages', overview?.contactMessages ?? 0],
              ].map(([label, count]) => (
                <SkillgrahCard key={String(label)}>
                  <div className="text-3xl font-semibold text-deep-navy tabular-nums">{count}</div>
                  <div className="text-xs text-muted-ink mt-1">{label}</div>
                </SkillgrahCard>
              ))}
            </div>
          )}

          {activeSection === 1 && (
            <div className="space-y-4">
              {applications.length === 0 ? (
                <SkillgrahCard>
                  <p className="text-sm text-muted-ink">No applications loaded from Flask.</p>
                </SkillgrahCard>
              ) : (
                applications.map((app) => (
                  <SkillgrahCard key={app.id} className="space-y-3">
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <h3 className="font-editorial text-lg font-semibold text-deep-navy">
                          {app.applicantName}
                        </h3>
                        <div className="text-sm text-brand-purple">
                          {app.skillTitle} — {app.level}
                        </div>
                      </div>
                      <GrantStatusBadge status={app.status} />
                    </div>
                    <p className="text-xs text-muted-ink">{app.experience}</p>

                    <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5 pt-2 border-t border-border-line">
                      <input
                        type="text"
                        value={interviewUtc}
                        onChange={(e) => setInterviewUtc(e.target.value)}
                        placeholder="Interview UTC (ISO-8601)"
                        className="px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                      />
                      <input
                        type="text"
                        value={interviewNote}
                        onChange={(e) => setInterviewNote(e.target.value)}
                        placeholder="Schedule note"
                        className="px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                      />
                    </div>
                    <SkillgrahSecondaryButton
                      disabled={isBusy}
                      className="w-full"
                      onClick={() => onScheduleInterview(app.id, interviewUtc, interviewNote)}
                    >
                      Schedule manual interview
                    </SkillgrahSecondaryButton>

                    <div className="pt-3 border-t border-border-line space-y-2.5">
                      <h4 className="text-sm font-semibold text-deep-navy">
                        Manual Interview Rubric (1–5)
                      </h4>
                      <RubricRange
                        label="Practical competence"
                        value={rubricPractical}
                        onChange={setRubricPractical}
                      />
                      <RubricRange
                        label="Subject understanding"
                        value={rubricSubject}
                        onChange={setRubricSubject}
                      />
                      <RubricRange
                        label="Communication"
                        value={rubricComm}
                        onChange={setRubricComm}
                      />
                      <RubricRange
                        label="Teaching ability"
                        value={rubricTeach}
                        onChange={setRubricTeach}
                      />
                      <RubricRange
                        label="Safety & suitability"
                        value={rubricSafety}
                        onChange={setRubricSafety}
                      />
                      <input
                        type="text"
                        value={rubricEvidence}
                        onChange={(e) => setRubricEvidence(e.target.value)}
                        placeholder="Evidence summary"
                        className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                      />
                      <textarea
                        rows={2}
                        value={rubricRationale}
                        onChange={(e) => setRubricRationale(e.target.value)}
                        placeholder="Mandatory decision rationale (min 10 chars)"
                        className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                      />
                      <div className="flex flex-wrap gap-2">
                        <button
                          type="button"
                          onClick={() => setRubricOutcome(GrantStatus.APPROVED)}
                          className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                            rubricOutcome === GrantStatus.APPROVED
                              ? 'bg-status-success-bg text-status-success border-status-success/40 font-semibold'
                              : 'bg-soft-surface text-deep-navy border-border-line'
                          }`}
                        >
                          Approve exact grant
                        </button>
                        <button
                          type="button"
                          onClick={() => setRubricOutcome(GrantStatus.REJECTED)}
                          className={`px-3 py-1.5 text-xs font-medium rounded border cursor-pointer ${
                            rubricOutcome === GrantStatus.REJECTED
                              ? 'bg-status-danger-bg text-status-danger border-status-danger/40 font-semibold'
                              : 'bg-soft-surface text-deep-navy border-border-line'
                          }`}
                        >
                          Reject
                        </button>
                      </div>
                      <SkillgrahPrimaryButton
                        useGold
                        disabled={isBusy}
                        className="w-full"
                        onClick={() =>
                          onEvaluateInterview(app.id, {
                            practicalCompetence: rubricPractical,
                            subjectUnderstanding: rubricSubject,
                            communication: rubricComm,
                            teachingAbility: rubricTeach,
                            safetyAndSuitability: rubricSafety,
                            evidenceSummary: rubricEvidence,
                            rationale: rubricRationale,
                            outcome: rubricOutcome,
                          })
                        }
                      >
                        Record Interview Decision
                      </SkillgrahPrimaryButton>
                    </div>
                  </SkillgrahCard>
                ))
              )}
            </div>
          )}

          {activeSection === 2 && (
            <div className="space-y-3">
              {grants.map((g) => (
                <SkillgrahCard key={g.id} className="space-y-2.5">
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <div className="text-base font-semibold text-deep-navy">{g.mentorName}</div>
                      <div className="text-sm text-brand-purple">
                        {g.skillTitle} — {g.level}
                      </div>
                    </div>
                    <GrantStatusBadge status={g.status} />
                  </div>
                  <p className="text-xs text-muted-ink">Current rationale: {g.rationale}</p>
                  <input
                    type="text"
                    value={grantReason}
                    onChange={(e) => setGrantReason(e.target.value)}
                    placeholder="Reason for change (mandatory)"
                    className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                  />
                  <div className="flex flex-wrap gap-2">
                    <SkillgrahSecondaryButton
                      disabled={isBusy}
                      onClick={() => onUpdateGrantDecision(g.id, GrantStatus.APPROVED, grantReason)}
                    >
                      Approve
                    </SkillgrahSecondaryButton>
                    <SkillgrahSecondaryButton
                      disabled={isBusy}
                      onClick={() =>
                        onUpdateGrantDecision(g.id, GrantStatus.SUSPENDED, grantReason)
                      }
                    >
                      Suspend
                    </SkillgrahSecondaryButton>
                    <SkillgrahSecondaryButton
                      disabled={isBusy}
                      onClick={() => onUpdateGrantDecision(g.id, GrantStatus.REVOKED, grantReason)}
                    >
                      Revoke
                    </SkillgrahSecondaryButton>
                  </div>
                </SkillgrahCard>
              ))}
            </div>
          )}

          {activeSection === 3 && (
            <div className="space-y-3">
              {enquiries.map((e) => (
                <SkillgrahCard key={e.id} className="space-y-2">
                  <div className="text-base font-semibold text-deep-navy">
                    {e.skillTitle} · {e.learnerName}
                  </div>
                  <div className="text-xs text-muted-ink tabular-nums">
                    Ref {e.reference} · {e.format} · {e.status}
                  </div>
                  <div className="flex flex-wrap gap-2 pt-1">
                    {(['contacted', 'matched', 'closed'] as const).map((st) => (
                      <SkillgrahSecondaryButton
                        key={st}
                        disabled={isBusy}
                        onClick={() =>
                          onUpdateEnquiryStatus(e.id, st, 'Updated via SKILLGRAH Admin Console')
                        }
                      >
                        {st}
                      </SkillgrahSecondaryButton>
                    ))}
                  </div>
                </SkillgrahCard>
              ))}
            </div>
          )}

          {activeSection === 4 && (
            <div className="space-y-3">
              {safetyReports.map((r) => (
                <SkillgrahCard key={r.id} className="space-y-1.5">
                  <div className="flex items-center justify-between gap-3">
                    <div className="text-base font-semibold text-deep-navy">{r.category}</div>
                    <StatusLabel label={r.status} tone="danger" />
                  </div>
                  <div className="text-xs text-muted-ink">Target: {r.targetLabel}</div>
                  <p className="text-sm text-deep-navy">{r.description}</p>
                </SkillgrahCard>
              ))}
            </div>
          )}

          {activeSection === 5 && (
            <div className="space-y-3">
              {auditLogs.map((log) => (
                <SkillgrahCard key={log.id} className="space-y-1">
                  <div className="text-sm font-semibold text-deep-navy">
                    {log.action} · {log.targetLabel}
                  </div>
                  <div className="text-xs text-brand-purple">
                    {log.oldState ?? 'none'} → {log.newState ?? 'none'} · by {log.actorEmail}
                  </div>
                  <div className="text-xs text-deep-navy">Reason: {log.reason}</div>
                  <div className="text-xs text-muted-ink tabular-nums">{log.createdAt}</div>
                </SkillgrahCard>
              ))}
            </div>
          )}
        </>
      )}
    </div>
  );
};
