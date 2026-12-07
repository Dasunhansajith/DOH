import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  CalendarCheck2,
  CalendarPlus2,
  CheckCircle2,
  Lock,
  Save,
  Sparkles,
} from 'lucide-react';
import {
  previewEventDateChangeImpact,
  type AdminTimeSlotOverview,
  type EventDateChangeImpact,
  type SaveSlotConfigDraftPayload,
} from '@/features/admin/slotAndNotificationApi';
import { cn } from '@/utils/cn';

interface SlotConfigPanelProps {
  overview: AdminTimeSlotOverview;
  busyAction: string | null;
  onSaveDraft: (payload: SaveSlotConfigDraftPayload) => Promise<void>;
  onGenerateSlots: () => Promise<void>;
  onConfirmSchedule: (openRegistrationToo?: boolean) => Promise<void>;
  onToggleRegistration: (open: boolean) => Promise<void>;
}

export function SlotConfigPanel({
  overview,
  busyAction,
  onSaveDraft,
  onGenerateSlots,
  onConfirmSchedule,
  onToggleRegistration,
}: SlotConfigPanelProps) {
  const [eventDate, setEventDate] = useState(overview.eventDate || '');
  const [venue, setVenue] = useState(overview.venue || '');
  const [venueAddress, setVenueAddress] = useState(overview.venueAddress || '');
  const [startTime, setStartTime] = useState((overview.startTime || '09:00').slice(0, 5));
  const [endTime, setEndTime] = useState((overview.endTime || '17:00').slice(0, 5));
  const [defaultCapacity, setDefaultCapacity] = useState(
    String(overview.defaultSlotCapacity || 20),
  );
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [openRegistrationOnConfirm, setOpenRegistrationOnConfirm] = useState(true);
  const [dateChangeImpact, setDateChangeImpact] = useState<EventDateChangeImpact | null>(null);
  const [pendingDatePayload, setPendingDatePayload] =
    useState<SaveSlotConfigDraftPayload | null>(null);
  const [impactLoading, setImpactLoading] = useState(false);

  useEffect(() => {
    setEventDate(overview.eventDate || '');
    setVenue(overview.venue || '');
    setVenueAddress(overview.venueAddress || '');
    setStartTime((overview.startTime || '09:00').slice(0, 5));
    setEndTime((overview.endTime || '17:00').slice(0, 5));
    setDefaultCapacity(String(overview.defaultSlotCapacity || 20));
  }, [overview]);

  const isConfirmed = overview.scheduleStatus === 'CONFIRMED';
  const hasSlots = overview.slots.length > 0;
  const parsedCapacity = Number.parseInt(defaultCapacity, 10);

  const buildPayload = (): SaveSlotConfigDraftPayload => ({
    eventName: overview.eventName || 'Drops of Hope 2027',
    eventDate,
    venue: venue.trim(),
    venueAddress: venueAddress.trim(),
    startTime,
    endTime,
    timeZone: overview.timeZone || 'Asia/Colombo',
    slotDurationMinutes: overview.slotDurationMinutes || 30,
    defaultSlotCapacity: Number.isNaN(parsedCapacity) ? 20 : parsedCapacity,
  });

  const handleSubmitDraft = async (e: React.FormEvent) => {
    e.preventDefault();
    const payload = buildPayload();
    const confirmedDateChanged =
      isConfirmed && Boolean(eventDate) && eventDate !== (overview.eventDate || '');

    if (confirmedDateChanged) {
      setImpactLoading(true);
      setPendingDatePayload(payload);
      try {
        const impact = await previewEventDateChangeImpact(eventDate);
        setDateChangeImpact(impact);
      } catch {
        setDateChangeImpact({
          previousEventDate: overview.eventDate,
          newEventDate: eventDate,
          assignedDonorsAffected: overview.assignedDonors,
          previouslyNotifiedDonors: overview.previouslyNotifiedDonors,
        });
      } finally {
        setImpactLoading(false);
      }
      return;
    }

    await onSaveDraft(payload);
  };

  return (
    <section className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
      <div className="flex flex-wrap items-start justify-between gap-4 border-b border-[#171717]/8 pb-5">
        <div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h2 className="font-display text-lg font-extrabold text-[#171717]">
              Event Schedule &amp; Slot Configuration
            </h2>
            <span
              className={cn(
                'inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-[11px] font-bold tracking-[0.14em] uppercase',
                isConfirmed
                  ? 'bg-emerald-50 text-emerald-700 ring-1 ring-emerald-600/20'
                  : 'bg-amber-50 text-amber-800 ring-1 ring-amber-600/25',
              )}
            >
              {isConfirmed ? (
                <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
              ) : (
                <Lock className="h-3.5 w-3.5" aria-hidden="true" />
              )}
              {overview.scheduleStatus}
            </span>
          </div>
          <p className="mt-1 text-xs text-[#666666]">
            Timezone: <span className="font-semibold text-[#171717]">{overview.timeZone}</span> ·
            Fixed window duration:{' '}
            <span className="font-semibold text-[#171717]">
              {overview.slotDurationMinutes} minutes
            </span>
            . Confirming activates automatic FCFS assignment for new donors (never sends emails or
            SMS automatically).
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <button
            type="button"
            disabled={busyAction !== null}
            onClick={() => void onGenerateSlots()}
            className="inline-flex min-h-11 items-center gap-2 rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-4 py-2 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E] disabled:opacity-50"
          >
            <CalendarPlus2 className="h-4 w-4 text-[#C8102E]" aria-hidden="true" />
            <span>
              {busyAction === 'generate'
                ? 'Generating...'
                : hasSlots
                  ? 'Regenerate Unassigned Slots'
                  : 'Generate 30-Min Slots'}
            </span>
          </button>

          {!isConfirmed ? (
            <button
              type="button"
              disabled={busyAction !== null || !hasSlots}
              onClick={() => setConfirmOpen(true)}
              className="inline-flex min-h-11 items-center gap-2 rounded-xl bg-[#C8102E] px-4 py-2 text-xs font-bold text-white shadow-xs transition hover:bg-[#a60d26] disabled:cursor-not-allowed disabled:opacity-50"
            >
              <CalendarCheck2 className="h-4 w-4" aria-hidden="true" />
              <span>Confirm Event Schedule</span>
            </button>
          ) : null}
        </div>
      </div>

      <form onSubmit={(e) => void handleSubmitDraft(e)} className="mt-5 space-y-4">
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-4">
          <div>
            <label
              htmlFor="slot-event-date"
              className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
            >
              Event Date
            </label>
            <input
              id="slot-event-date"
              type="date"
              required
              value={eventDate}
              onChange={(e) => setEventDate(e.target.value)}
              className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label
              htmlFor="slot-start-time"
              className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
            >
              Start Time (Asia/Colombo)
            </label>
            <input
              id="slot-start-time"
              type="time"
              required
              value={startTime}
              onChange={(e) => setStartTime(e.target.value)}
              className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label
              htmlFor="slot-end-time"
              className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
            >
              End Time (Asia/Colombo)
            </label>
            <input
              id="slot-end-time"
              type="time"
              required
              value={endTime}
              onChange={(e) => setEndTime(e.target.value)}
              className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label
              htmlFor="slot-default-capacity"
              className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
            >
              Default Capacity / Slot
            </label>
            <input
              id="slot-default-capacity"
              type="number"
              min={1}
              max={500}
              required
              value={defaultCapacity}
              onChange={(e) => setDefaultCapacity(e.target.value)}
              className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <div>
            <label
              htmlFor="slot-venue"
              className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
            >
              Confirmed Venue Name
            </label>
            <input
              id="slot-venue"
              type="text"
              required
              maxLength={255}
              placeholder="e.g. SLIIT Main Auditorium"
              value={venue}
              onChange={(e) => setVenue(e.target.value)}
              className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label
              htmlFor="slot-venue-address"
              className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
            >
              Venue Address
            </label>
            <input
              id="slot-venue-address"
              type="text"
              required
              maxLength={400}
              placeholder="e.g. New Kandy Rd, Malabe"
              value={venueAddress}
              onChange={(e) => setVenueAddress(e.target.value)}
              className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
            />
          </div>
        </div>

        <div className="flex flex-col-reverse gap-3 border-t border-[#171717]/8 pt-4 sm:flex-row sm:flex-wrap sm:items-center sm:justify-between">
          <div className="flex flex-wrap items-center gap-3">
            <span className="text-xs font-semibold text-[#666666]">
              Registration Status:{' '}
              <strong
                className={overview.registrationOpen ? 'text-emerald-700' : 'text-[#C8102E]'}
              >
                {overview.registrationOpen ? 'Open to Public' : 'Closed'}
              </strong>
            </span>

            {overview.registrationOpen ? (
              <button
                type="button"
                disabled={busyAction !== null}
                onClick={() => void onToggleRegistration(false)}
                className="inline-flex min-h-9 items-center rounded-full border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E] hover:text-[#C8102E] disabled:opacity-50"
              >
                {busyAction === 'registration' ? 'Updating...' : 'Close Registration'}
              </button>
            ) : (
              <button
                type="button"
                disabled={busyAction !== null || !isConfirmed || !hasSlots}
                title={
                  !isConfirmed || !hasSlots
                    ? 'Configure event details, generate slots, and confirm schedule first.'
                    : 'Open public donor registration'
                }
                onClick={() => void onToggleRegistration(true)}
                className="inline-flex min-h-9 items-center rounded-full bg-emerald-700 px-3.5 text-xs font-bold text-white transition hover:bg-emerald-800 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {busyAction === 'registration' ? 'Opening...' : 'Open Registration'}
              </button>
            )}
          </div>

          <button
            type="submit"
            disabled={busyAction !== null || impactLoading}
            className="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-xl bg-[#171717] px-5 py-2 text-xs font-bold text-white transition hover:bg-[#C8102E] disabled:opacity-50 sm:w-auto"
          >
            <Save className="h-4 w-4" aria-hidden="true" />
            <span>
              {busyAction === 'saveDraft'
                ? 'Saving...'
                : impactLoading
                  ? 'Checking Impact...'
                  : 'Save Configuration'}
            </span>
          </button>
        </div>
      </form>

      {dateChangeImpact && pendingDatePayload ? (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
        >
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-2xl sm:p-6">
            <div className="flex items-center gap-2.5 text-[#C8102E]">
              <AlertTriangle className="h-5 w-5 shrink-0" aria-hidden="true" />
              <h3 className="font-display text-base font-extrabold text-[#171717]">
                Confirm Event Date Change
              </h3>
            </div>
            <p className="mt-3 text-xs leading-relaxed text-[#4A4A4A]">
              You are changing the confirmed event date. All existing donor appointments will use
              the new event date. Assigned time slots and donor registration details will remain
              unchanged.
            </p>

            <div className="mt-4 grid grid-cols-2 gap-3 rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-4 text-xs">
              <div>
                <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                  Previous Event Date
                </p>
                <p className="mt-1 font-bold text-[#171717]">
                  {dateChangeImpact.previousEventDate || 'Unset'}
                </p>
              </div>
              <div>
                <p className="text-[10px] font-bold tracking-wider text-[#C8102E] uppercase">
                  New Event Date
                </p>
                <p className="mt-1 font-bold text-[#C8102E]">
                  {dateChangeImpact.newEventDate}
                </p>
              </div>
              <div>
                <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                  Assigned Donors Affected
                </p>
                <p className="mt-1 font-display text-base font-extrabold text-[#171717]">
                  {dateChangeImpact.assignedDonorsAffected}
                </p>
              </div>
              <div>
                <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                  Previously Notified
                </p>
                <p className="mt-1 font-display text-base font-extrabold text-[#171717]">
                  {dateChangeImpact.previouslyNotifiedDonors}
                </p>
              </div>
            </div>

            <div className="mt-3 rounded-xl border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
              No Emails or SMS messages will be sent automatically. After confirming this date
              change, use the separate <strong>Send Email</strong> or <strong>Send SMS</strong>{' '}
              controls to notify affected donors with the updated date.
            </div>

            <div className="mt-5 flex justify-end gap-2.5">
              <button
                type="button"
                onClick={() => {
                  setDateChangeImpact(null);
                  setPendingDatePayload(null);
                }}
                className="min-h-10 rounded-xl border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={busyAction !== null}
                onClick={() => {
                  const payload = pendingDatePayload;
                  setDateChangeImpact(null);
                  setPendingDatePayload(null);
                  void onSaveDraft(payload);
                }}
                className="min-h-10 rounded-xl bg-[#C8102E] px-4 text-xs font-bold text-white hover:bg-[#a60d26] disabled:opacity-50"
              >
                Confirm Date Change
              </button>
            </div>
          </div>
        </div>
      ) : null}

      {confirmOpen ? (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
        >
          <div className="max-h-[90dvh] w-full max-w-md overflow-y-auto rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-xl sm:p-6">
            <div className="flex items-center gap-2.5 text-[#C8102E]">
              <Sparkles className="h-5 w-5" aria-hidden="true" />
              <h3 className="font-display text-base font-extrabold text-[#171717]">
                Confirm Event Schedule?
              </h3>
            </div>
            <p className="mt-3 text-xs leading-relaxed text-[#4A4A4A]">
              Confirming sets <strong>{overview.eventDate}</strong> at{' '}
              <strong>{overview.venue}</strong> ({overview.venueAddress}) with{' '}
              <strong>{overview.slots.length} time slots</strong>. New public registrations will
              begin auto-allocating seats in chronological order. Existing{' '}
              <strong>PENDING_SLOT</strong> donors wait until you trigger batch assignment, and no
              emails or SMS messages are sent automatically.
            </p>
            {!overview.registrationOpen ? (
              <label className="mt-4 flex cursor-pointer items-start gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50/80 p-3 text-xs text-emerald-950">
                <input
                  type="checkbox"
                  checked={openRegistrationOnConfirm}
                  onChange={(e) => setOpenRegistrationOnConfirm(e.target.checked)}
                  className="mt-0.5 h-4 w-4 rounded border-emerald-400 accent-emerald-700"
                />
                <span>
                  <strong>Open public donor registration immediately</strong> after confirming this
                  schedule and active slots.
                </span>
              </label>
            ) : null}
            <div className="mt-5 flex justify-end gap-2.5">
              <button
                type="button"
                onClick={() => setConfirmOpen(false)}
                className="min-h-10 rounded-xl border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={busyAction !== null}
                onClick={() => {
                  setConfirmOpen(false);
                  void onConfirmSchedule(!overview.registrationOpen && openRegistrationOnConfirm);
                }}
                className="min-h-10 rounded-xl bg-[#C8102E] px-4 text-xs font-bold text-white hover:bg-[#a60d26] disabled:opacity-50"
              >
                Confirm Schedule
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </section>
  );
}
