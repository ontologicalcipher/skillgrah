import React, { useState } from 'react';
import {
  type AuthUser,
  type BookingRecord,
  BookingStatus,
  bookingStatusLabel,
  ConnectionMode,
  UserRole,
} from '../types/models';
import {
  ConnectionStatusBar,
  NoteCallout,
  SkillgrahCard,
  SkillgrahSecondaryButton,
  StatusLabel,
} from '../components/BrandComponents';

interface BookingsScreenProps {
  currentUser: AuthUser | null;
  bookings: BookingRecord[];
  enquiryStatusResult: string | null;
  connectionMode: ConnectionMode;
  pendingOutboxCount: number;
  isBusy: boolean;
  onLookupEnquiryStatus: (reference: string, contact: string) => void;
  onTransitionBooking: (bookingId: number, target: BookingStatus, reason: string) => void;
  onOpenSettings: () => void;
}

export const BookingsScreen: React.FC<BookingsScreenProps> = ({
  currentUser,
  bookings,
  enquiryStatusResult,
  connectionMode,
  pendingOutboxCount,
  isBusy,
  onLookupEnquiryStatus,
  onTransitionBooking,
  onOpenSettings,
}) => {
  const [lookupRef, setLookupRef] = useState('');
  const [lookupContact, setLookupContact] = useState('');
  const [reasonsByBooking, setReasonsByBooking] = useState<Record<number, string>>({});

  return (
    <div className="max-w-4xl mx-auto px-4 md:px-8 py-5 space-y-4">
      <div>
        <h1 className="text-3xl font-semibold text-deep-navy">Bookings & Enquiries</h1>
        <div className="mt-3">
          <ConnectionStatusBar
            mode={connectionMode}
            pendingOutboxCount={pendingOutboxCount}
            onOpenSettings={onOpenSettings}
          />
        </div>
      </div>

      <NoteCallout text="Payment Demo Mode: No card numbers, CVV, or real payments are collected. Every booking is strictly validated on Flask against the mentor's active approved (subject, level) grant." />

      {/* Enquiry status lookup */}
      <SkillgrahCard>
        <h2 className="font-editorial text-xl font-semibold text-deep-navy">
          Check an enquiry status
        </h2>
        <p className="text-xs text-muted-ink mt-1">
          Enter the reference returned by Flask and the matching email or Indian mobile number.
        </p>

        <form
          className="mt-3 space-y-2.5"
          onSubmit={(e) => {
            e.preventDefault();
            onLookupEnquiryStatus(lookupRef, lookupContact);
          }}
        >
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
            <input
              type="text"
              value={lookupRef}
              onChange={(e) => setLookupRef(e.target.value)}
              placeholder="Enquiry reference"
              aria-label="Enquiry reference"
              className="px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
            />
            <input
              type="text"
              value={lookupContact}
              onChange={(e) => setLookupContact(e.target.value)}
              placeholder="Phone or email"
              aria-label="Phone or email"
              className="px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
            />
          </div>
          <SkillgrahSecondaryButton type="submit" disabled={isBusy} className="w-full">
            Check status
          </SkillgrahSecondaryButton>
        </form>

        {enquiryStatusResult && (
          <p className="mt-3 text-sm text-deep-navy font-medium">{enquiryStatusResult}</p>
        )}
      </SkillgrahCard>

      <h2 className="text-2xl font-semibold text-deep-navy pt-2">Your bookings</h2>

      {!currentUser || connectionMode !== ConnectionMode.CONNECTED_LIVE ? (
        <NoteCallout text="Sign in to a live SKILLGRAH Flask server to view or update server-verified bookings." />
      ) : bookings.length === 0 ? (
        <NoteCallout text="No bookings recorded on Flask for your account yet." />
      ) : (
        <div className="space-y-3">
          {bookings.map((booking) => {
            const reasonDraft = reasonsByBooking[booking.id] ?? '';
            return (
              <SkillgrahCard key={booking.id}>
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <div className="text-base font-semibold text-deep-navy">
                      {booking.skillTitle} — {booking.level}
                    </div>
                    <div className="text-xs text-muted-ink mt-0.5 tabular-nums">
                      Ref {booking.reference} · {booking.slotLabel}
                    </div>
                  </div>
                  <StatusLabel label={bookingStatusLabel(booking.status)} tone="purple" />
                </div>

                <div className="mt-2 text-xs text-deep-navy">
                  Mentor: {booking.mentorName} · Learner: {booking.learnerName}
                </div>
                <div className="mt-2">
                  <StatusLabel
                    label={`Payment: ${booking.paymentMode.toUpperCase()} MODE`}
                    tone="gold"
                  />
                </div>

                {booking.history.length > 0 && (
                  <div className="mt-3 pt-2.5 border-t border-border-line space-y-1">
                    <div className="text-xs font-semibold text-muted-ink">Status history</div>
                    {booking.history.map((ev, i) => (
                      <div key={i} className="text-xs text-muted-ink">
                        {ev.createdAt}: {ev.oldStatus ?? 'created'} → {ev.newStatus} ({ev.note})
                      </div>
                    ))}
                  </div>
                )}

                <div className="mt-3 space-y-2">
                  <input
                    type="text"
                    value={reasonDraft}
                    onChange={(e) =>
                      setReasonsByBooking((prev) => ({ ...prev, [booking.id]: e.target.value }))
                    }
                    placeholder="Reason for cancel/reschedule"
                    className="w-full px-3 py-2 text-sm bg-soft-surface border border-strong-line rounded"
                  />
                  <div className="flex flex-wrap gap-2">
                    <SkillgrahSecondaryButton
                      disabled={isBusy}
                      onClick={() => {
                        const target =
                          currentUser.role === UserRole.MENTOR
                            ? BookingStatus.CANCELLED_BY_MENTOR
                            : BookingStatus.CANCELLED_BY_LEARNER;
                        onTransitionBooking(booking.id, target, reasonDraft);
                      }}
                    >
                      Cancel
                    </SkillgrahSecondaryButton>
                    <SkillgrahSecondaryButton
                      disabled={isBusy}
                      onClick={() =>
                        onTransitionBooking(booking.id, BookingStatus.RESCHEDULED, reasonDraft)
                      }
                    >
                      Reschedule
                    </SkillgrahSecondaryButton>
                  </div>
                </div>
              </SkillgrahCard>
            );
          })}
        </div>
      )}
    </div>
  );
};
