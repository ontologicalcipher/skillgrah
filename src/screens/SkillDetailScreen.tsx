import React, { useMemo, useState } from 'react';
import {
  ArrowLeft,
  Bookmark,
  BookmarkCheck,
  CheckCircle2,
  Flag,
  ShieldCheck,
} from 'lucide-react';
import {
  type AuthUser,
  ConnectionMode,
  formatSkillDuration,
  mentorIsApprovedFor,
  type PublicMentor,
  type Skill,
} from '../types/models';
import {
  NoteCallout,
  SkillgrahCard,
  SkillgrahPrimaryButton,
  SkillgrahSecondaryButton,
  StatusLabel,
} from '../components/BrandComponents';

interface SkillDetailScreenProps {
  skill: Skill;
  publicMentors: PublicMentor[];
  savedMentorIds: Set<number>;
  currentUser: AuthUser | null;
  connectionMode: ConnectionMode;
  isBusy: boolean;
  onBack: () => void;
  onToggleSaveMentor: (mentor: PublicMentor) => void;
  onSubmitEnquiry: (
    name: string,
    contact: string,
    format: string,
    location: string,
    message: string
  ) => void;
  onCreateBooking: (mentorId: number, format: string, slotLabel: string, note: string) => void;
  onReportTarget: (label: string) => void;
}

export const SkillDetailScreen: React.FC<SkillDetailScreenProps> = ({
  skill,
  publicMentors,
  savedMentorIds,
  currentUser,
  connectionMode,
  isBusy,
  onBack,
  onToggleSaveMentor,
  onSubmitEnquiry,
  onCreateBooking,
  onReportTarget,
}) => {
  // STRICT enforcement: only display mentors actively approved for THIS exact (skill.id, skill.level)
  const eligibleMentors = useMemo(
    () => publicMentors.filter((m) => mentorIsApprovedFor(m, skill.id, skill.level)),
    [publicMentors, skill]
  );

  const [enqName, setEnqName] = useState(currentUser?.displayName ?? '');
  const [enqContact, setEnqContact] = useState(currentUser?.email ?? '');
  const [enqFormat, setEnqFormat] = useState('either');
  const [enqLocation, setEnqLocation] = useState('Indore');
  const [enqMessage, setEnqMessage] = useState('');

  const [selectedMentor, setSelectedMentor] = useState<PublicMentor | null>(null);
  const [bookingSlot, setBookingSlot] = useState('Sat 10:00–11:00');
  const [bookingNote, setBookingNote] = useState('');

  return (
    <div className="max-w-4xl mx-auto px-4 md:px-8 py-5 space-y-5">
      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={onBack}
          className="p-2 rounded hover:bg-subtle-surface text-deep-navy cursor-pointer"
          aria-label="Back to Explore"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
        <span className="text-base font-semibold text-deep-navy">Skill details</span>
      </div>

      {/* Overview card */}
      <SkillgrahCard>
        <div className="flex flex-wrap items-center gap-1.5 mb-2.5">
          <StatusLabel label={skill.level} tone="purple" />
          {skill.formats.map((fmt) => (
            <StatusLabel key={fmt} label={fmt} tone="neutral" />
          ))}
        </div>
        <h1 className="text-2xl md:text-3xl font-semibold text-deep-navy">{skill.title}</h1>
        <p className="text-base text-muted-ink mt-2 leading-relaxed">{skill.summary}</p>

        <h2 className="font-sans text-base font-semibold text-deep-navy mt-5 mb-2">
          Learning outcomes
        </h2>
        <ul className="space-y-1.5">
          {skill.outcomes.map((outcome) => (
            <li key={outcome} className="flex items-start gap-2 text-sm text-deep-navy">
              <CheckCircle2 className="w-4 h-4 text-status-success shrink-0 mt-0.5" />
              <span>{outcome}</span>
            </li>
          ))}
        </ul>

        <div className="mt-4 pt-3 border-t border-border-line space-y-1">
          <div className="text-sm text-deep-navy">
            <span className="font-semibold">Prerequisites:</span> {skill.prerequisites}
          </div>
          <div className="text-xs text-muted-ink">{formatSkillDuration(skill)}</div>
        </div>
      </SkillgrahCard>

      {/* Approved mentors */}
      <section className="space-y-3">
        <h2 className="text-2xl font-semibold text-deep-navy">
          Approved mentors ({skill.level})
        </h2>
        {eligibleMentors.length === 0 ? (
          <NoteCallout
            text={
              connectionMode === ConnectionMode.DEMO_PREVIEW
                ? `No live mentors are shown in Demo Preview. Connect the Flask backend to view mentors verified for ${skill.title} — ${skill.level}.`
                : `No mentors currently hold an active server-approved grant for ${skill.title} — ${skill.level}. Grants for other skills or levels do not qualify.`
            }
          />
        ) : (
          <div className="space-y-3">
            {eligibleMentors.map((mentor) => {
              const isSaved = savedMentorIds.has(mentor.id);
              const grant = mentor.grants.find(
                (g) => g.skillId === skill.id && g.level.toLowerCase() === skill.level.toLowerCase()
              );
              return (
                <SkillgrahCard key={mentor.id}>
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <div className="flex items-center gap-1.5">
                        <ShieldCheck className="w-4 h-4 text-status-success shrink-0" />
                        <h3 className="font-editorial text-lg font-semibold text-deep-navy">
                          {mentor.displayName}
                        </h3>
                      </div>
                      <div className="text-xs text-muted-ink mt-0.5">{mentor.city}</div>
                    </div>
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => onToggleSaveMentor(mentor)}
                        aria-label={isSaved ? 'Remove saved mentor' : 'Save mentor'}
                        className="p-2 rounded hover:bg-subtle-surface text-brand-purple cursor-pointer"
                      >
                        {isSaved ? <BookmarkCheck className="w-4 h-4" /> : <Bookmark className="w-4 h-4" />}
                      </button>
                      <button
                        type="button"
                        onClick={() => onReportTarget(`Mentor: ${mentor.displayName}`)}
                        aria-label="Report mentor"
                        className="p-2 rounded hover:bg-subtle-surface text-muted-ink cursor-pointer"
                      >
                        <Flag className="w-4 h-4" />
                      </button>
                    </div>
                  </div>
                  <p className="text-sm text-deep-navy mt-2">{mentor.bio}</p>
                  {grant && (
                    <div className="mt-2.5 flex flex-wrap gap-1.5">
                      <StatusLabel label={`Approved: ${grant.level}`} tone="success" />
                      {grant.formats.map((f) => (
                        <StatusLabel key={f} label={f.replace(/_/g, ' ')} tone="neutral" />
                      ))}
                    </div>
                  )}
                  <div className="mt-3.5">
                    <SkillgrahPrimaryButton
                      useGold
                      disabled={connectionMode !== ConnectionMode.CONNECTED_LIVE || !currentUser}
                      onClick={() => setSelectedMentor(mentor)}
                    >
                      Request Booking (Demo Payment)
                    </SkillgrahPrimaryButton>
                    {(connectionMode !== ConnectionMode.CONNECTED_LIVE || !currentUser) && (
                      <p className="text-xs text-status-warning mt-1.5">
                        Requires live Flask connection and signed-in learner account.
                      </p>
                    )}
                  </div>
                </SkillgrahCard>
              );
            })}
          </div>
        )}
      </section>

      {/* Booking request card */}
      {selectedMentor && (
        <SkillgrahCard className="!bg-brand-gold-soft/45">
          <h3 className="font-editorial text-lg font-semibold text-deep-navy">
            Request session with {selectedMentor.displayName}
          </h3>
          <p className="text-xs text-status-warning mt-1">
            Payment is in Demo Mode only. No card numbers or CVV are collected.
          </p>
          <div className="mt-3 space-y-2.5">
            <div>
              <label className="block text-xs font-semibold text-deep-navy mb-1">Preferred slot</label>
              <input
                type="text"
                value={bookingSlot}
                onChange={(e) => setBookingSlot(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-deep-navy mb-1">
                Learning goal (optional)
              </label>
              <input
                type="text"
                value={bookingNote}
                onChange={(e) => setBookingNote(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
              />
            </div>
            <div className="flex items-center gap-2.5 pt-1">
              <SkillgrahPrimaryButton
                disabled={isBusy}
                onClick={() => {
                  onCreateBooking(selectedMentor.id, enqFormat, bookingSlot, bookingNote);
                  setSelectedMentor(null);
                }}
              >
                Confirm Demo Request
              </SkillgrahPrimaryButton>
              <SkillgrahSecondaryButton onClick={() => setSelectedMentor(null)}>
                Cancel
              </SkillgrahSecondaryButton>
            </div>
          </div>
        </SkillgrahCard>
      )}

      {/* Send Enquiry form */}
      <SkillgrahCard>
        <h2 className="text-2xl font-semibold text-deep-navy">Send an enquiry</h2>
        <p className="text-xs text-muted-ink mt-1 leading-relaxed">
          {connectionMode === ConnectionMode.CONNECTED_LIVE
            ? 'An enquiry returns a trackable reference code from Flask. It is not a confirmed booking.'
            : 'While offline/unconnected, enquiries save to your Pending Outbox (no reference is issued until synced to Flask).'}
        </p>

        <form
          className="mt-4 space-y-3"
          onSubmit={(e) => {
            e.preventDefault();
            onSubmitEnquiry(enqName, enqContact, enqFormat, enqLocation, enqMessage);
          }}
        >
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div>
              <label htmlFor="enq-name" className="block text-xs font-semibold text-deep-navy mb-1">
                Name
              </label>
              <input
                id="enq-name"
                type="text"
                value={enqName}
                onChange={(e) => setEnqName(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded focus:outline-2 focus:outline-brand-purple"
              />
            </div>
            <div>
              <label htmlFor="enq-contact" className="block text-xs font-semibold text-deep-navy mb-1">
                Phone or email
              </label>
              <input
                id="enq-contact"
                type="text"
                value={enqContact}
                onChange={(e) => setEnqContact(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded focus:outline-2 focus:outline-brand-purple"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div>
              <label htmlFor="enq-format" className="block text-xs font-semibold text-deep-navy mb-1">
                Preferred format
              </label>
              <select
                id="enq-format"
                value={enqFormat}
                onChange={(e) => setEnqFormat(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded focus:outline-2 focus:outline-brand-purple"
              >
                <option value="either">Either</option>
                <option value="home">Home</option>
                <option value="online">Online</option>
              </select>
            </div>
            <div>
              <label htmlFor="enq-location" className="block text-xs font-semibold text-deep-navy mb-1">
                Area (optional)
              </label>
              <input
                id="enq-location"
                type="text"
                value={enqLocation}
                onChange={(e) => setEnqLocation(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded focus:outline-2 focus:outline-brand-purple"
              />
            </div>
          </div>

          <div>
            <label htmlFor="enq-message" className="block text-xs font-semibold text-deep-navy mb-1">
              Message (optional)
            </label>
            <textarea
              id="enq-message"
              rows={2}
              value={enqMessage}
              onChange={(e) => setEnqMessage(e.target.value)}
              className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded focus:outline-2 focus:outline-brand-purple"
            />
          </div>

          <SkillgrahPrimaryButton type="submit" useGold disabled={isBusy} className="w-full">
            {connectionMode === ConnectionMode.CONNECTED_LIVE ? 'Send enquiry' : 'Queue enquiry draft'}
          </SkillgrahPrimaryButton>
        </form>
      </SkillgrahCard>
    </div>
  );
};
