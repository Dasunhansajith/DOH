import { useEffect, useState } from 'react';
import { AlertCircle, AlertTriangle, ArrowRight, CalendarClock, Loader2, X } from 'lucide-react';
import {
  fetchTimeSlotOverview,
  reassignDonorTimeSlot,
  type AdminTimeSlotOverview,
  type ReassignDonorSlotResult,
  type TimeSlotView,
} from '@/features/admin/slotAndNotificationApi';
import { cn } from '@/utils/cn';

export interface ChangeSlotDonorTarget {
  registrationId: string;
  registrationReference: string;
  fullName: string;
  currentSlotId: string | null;
  currentSlotLabel: string | null;
  eventDate: string | null;
  previouslyNotified?: boolean;
}

interface ChangeTimeSlotModalProps {
  donor: ChangeSlotDonorTarget | null;
  onClose: () => void;
  onReassigned: (result: ReassignDonorSlotResult) => Promise<void> | void;
}

export function ChangeTimeSlotModal({
  donor,
  onClose,
  onReassigned,
}: ChangeTimeSlotModalProps) {
  const [overview, setOverview] = useState<AdminTimeSlotOverview | null>(null);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [selectedSlotId, setSelectedSlotId] = useState<string>('');
  const [reason, setReason] = useState('');
  const [confirmStep, setConfirmStep] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);

  useEffect(() => {
    if (!donor) return;
    setSelectedSlotId('');
    setReason('');
    setConfirmStep(false);
    setSubmitError(null);

    const controller = new AbortController();
    setLoadingSlots(true);
    setLoadError(null);
    void fetchTimeSlotOverview(controller.signal)
      .then((res) => setOverview(res))
      .catch((err) => {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setLoadError(err instanceof Error ? err.message : 'Unable to load available time slots.');
      })
      .finally(() => setLoadingSlots(false));

    return () => controller.abort();
  }, [donor]);

  if (!donor) return null;

  const selectedSlot: TimeSlotView | undefined = overview?.slots.find(
    (s) => s.slotId === selectedSlotId,
  );
  const effectiveEventDate = overview?.eventDate || donor.eventDate || 'TBA';
  const currentSlotText = donor.currentSlotLabel || 'Current Slot';

  const handleConfirmReassign = async () => {
    if (!selectedSlot) return;
    setSubmitting(true);
    setSubmitError(null);
    try {
      const result = await reassignDonorTimeSlot(donor.registrationId, {
        newSlotId: selectedSlot.slotId,
        reason: reason.trim() || null,
      });
      await onReassigned(result);
    } catch (err) {
      setSubmitError(
        err instanceof Error ? err.message : 'Failed to update donor time slot assignment.',
      );
      setConfirmStep(false);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={confirmStep ? 'Confirm Time Slot Change' : 'Change Donor Time Slot'}
      className="fixed inset-0 z-[60] flex items-center justify-center bg-black/55 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
    >
      <div className="flex max-h-[90dvh] w-full max-w-2xl flex-col overflow-hidden rounded-3xl border border-[#171717]/10 bg-white shadow-2xl">
        <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 px-5 py-4 sm:px-6">
          <div className="flex items-center gap-2.5">
            <CalendarClock className="h-5 w-5 text-[#C8102E]" aria-hidden="true" />
            <div>
              <p className="text-[11px] font-bold tracking-[0.16em] text-[#C8102E] uppercase">
                Manual Slot Reassignment
              </p>
              <h3 className="font-display text-base font-extrabold text-[#171717]">
                {confirmStep ? 'Confirm Time Slot Change' : 'Change Donor Time Slot'}
              </h3>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close slot change modal"
            className="rounded-xl p-1.5 text-[#666666] hover:bg-[#FAF9F7] hover:text-[#171717]"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="flex-1 space-y-4 overflow-y-auto p-6 text-xs">
          {/* Donor & Current Appointment Context */}
          <div className="grid grid-cols-1 gap-3 rounded-2xl border border-[#171717]/8 bg-[#FAF9F7] p-4 sm:grid-cols-2">
            <div>
              <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">Donor</p>
              <p className="mt-0.5 text-sm font-extrabold text-[#171717]">{donor.fullName}</p>
              <p className="font-mono text-[11px] text-[#666666]">{donor.registrationReference}</p>
            </div>
            <div>
              <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                Event Date &amp; Current Slot
              </p>
              <p className="mt-0.5 font-bold text-[#171717]">{effectiveEventDate}</p>
              <p className="text-[#4A4A4A]">{currentSlotText}</p>
            </div>
          </div>

          {submitError ? (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-xl border border-[#C8102E]/25 bg-[#C8102E]/8 p-3.5 font-semibold text-[#991B1B]"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
              <span>{submitError}</span>
            </div>
          ) : null}

          {confirmStep && selectedSlot ? (
            <div className="space-y-4">
              <div className="flex flex-col gap-3 rounded-2xl border border-[#171717]/10 bg-white p-4 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                    Current Time Slot
                  </p>
                  <p className="mt-1 font-bold text-[#171717]">{currentSlotText}</p>
                </div>
                <ArrowRight className="hidden h-4 w-4 shrink-0 text-[#C8102E] sm:block" />
                <div>
                  <p className="text-[10px] font-bold tracking-wider text-[#C8102E] uppercase">
                    New Time Slot
                  </p>
                  <p className="mt-1 font-bold text-[#C8102E]">
                    {selectedSlot.slotLabel || 'Selected Window'}
                  </p>
                  <p className="text-[11px] text-[#666666]">
                    {selectedSlot.allocatedCount + 1} / {selectedSlot.capacity} seats after update
                  </p>
                </div>
              </div>

              {reason.trim() ? (
                <div className="rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-3.5">
                  <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                    Audit Reason
                  </p>
                  <p className="mt-1 text-[#171717]">{reason.trim()}</p>
                </div>
              ) : null}

              {donor.previouslyNotified ? (
                <div className="flex items-start gap-2.5 rounded-xl border border-amber-300 bg-amber-50 p-3.5 text-amber-900">
                  <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>
                    This donor was previously sent appointment notifications for their older slot.
                    No Email or SMS will be sent automatically — please use{' '}
                    <strong>Send Updated Email</strong> or <strong>Send Updated SMS</strong> after
                    confirming.
                  </span>
                </div>
              ) : (
                <div className="rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-3 text-[#4A4A4A]">
                  The donor&apos;s existing registration reference and QR ticket remain valid; the
                  previous slot will gain 1 open seat immediately.
                </div>
              )}
            </div>
          ) : loadingSlots ? (
            <div className="flex items-center justify-center gap-2 py-8 text-[#666666]">
              <Loader2 className="h-5 w-5 animate-spin text-[#C8102E]" aria-hidden="true" />
              <span>Loading destination time slots...</span>
            </div>
          ) : loadError ? (
            <p className="rounded-xl bg-[#C8102E]/8 p-4 font-semibold text-[#991B1B]">
              {loadError}
            </p>
          ) : (
            <>
              <div>
                <p className="mb-2 font-bold text-[#171717]">
                  Select Destination Time Slot
                </p>
                <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                  {(overview?.slots || []).map((slot) => {
                    const isCurrent = donor.currentSlotId === slot.slotId;
                    const isSelectable =
                      slot.active && slot.availableSeats > 0 && !isCurrent;
                    const isSelected = selectedSlotId === slot.slotId;

                    return (
                      <button
                        key={slot.slotId}
                        type="button"
                        disabled={!isSelectable}
                        onClick={() => setSelectedSlotId(slot.slotId)}
                        className={cn(
                          'flex flex-col rounded-xl border p-3.5 text-left transition',
                          isSelected
                            ? 'border-[#C8102E] bg-[#C8102E]/6 ring-2 ring-[#C8102E]/20'
                            : isSelectable
                              ? 'border-[#171717]/12 bg-white hover:border-[#C8102E]/40'
                              : 'cursor-not-allowed border-[#171717]/8 bg-[#FAF9F7] opacity-60',
                        )}
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-bold text-[#171717]">
                            {slot.slotLabel || 'Slot Window'}
                          </span>
                          <span
                            className={cn(
                              'rounded-full px-2 py-0.5 text-[10px] font-bold uppercase',
                              isCurrent
                                ? 'bg-[#171717] text-white'
                                : !slot.active
                                  ? 'bg-neutral-200 text-neutral-700'
                                  : slot.availableSeats <= 0
                                    ? 'bg-[#C8102E]/12 text-[#C8102E]'
                                    : 'bg-emerald-50 text-emerald-700',
                            )}
                          >
                            {isCurrent
                              ? 'Current'
                              : !slot.active
                                ? 'Inactive'
                                : slot.availableSeats <= 0
                                  ? 'Full'
                                  : `${slot.availableSeats} free`}
                          </span>
                        </div>
                        <span className="mt-1 text-[11px] text-[#666666]">
                          Occupancy: {slot.allocatedCount} / {slot.capacity}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <label
                  htmlFor="slot-change-reason"
                  className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
                >
                  Reason for Change (Optional Audit Note)
                </label>
                <input
                  id="slot-change-reason"
                  type="text"
                  maxLength={500}
                  placeholder="e.g. Donor requested a later morning appointment"
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-base text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                />
              </div>
            </>
          )}
        </div>

        <div className="flex flex-col-reverse gap-2 border-t border-[#171717]/8 px-5 py-4 sm:flex-row sm:items-center sm:justify-end sm:gap-2.5 sm:px-6">
          {confirmStep ? (
            <>
              <button
                type="button"
                disabled={submitting}
                onClick={() => setConfirmStep(false)}
                className="min-h-10 rounded-xl border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={submitting}
                onClick={() => void handleConfirmReassign()}
                className="min-h-10 rounded-xl bg-[#C8102E] px-5 text-xs font-bold text-white hover:bg-[#a60d26] disabled:opacity-50"
              >
                {submitting ? 'Updating Slot...' : 'Confirm Slot Change'}
              </button>
            </>
          ) : (
            <>
              <button
                type="button"
                onClick={onClose}
                className="min-h-10 rounded-xl border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={!selectedSlot || loadingSlots}
                onClick={() => setConfirmStep(true)}
                className="min-h-10 rounded-xl bg-[#171717] px-5 text-xs font-bold text-white hover:bg-[#C8102E] disabled:cursor-not-allowed disabled:opacity-45"
              >
                Continue to Confirm
              </button>
            </>
          )}
        </div>
      </div>
    </div>
  );
}

