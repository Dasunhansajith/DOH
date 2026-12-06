import { CalendarClock, Clock, Megaphone } from 'lucide-react';
import { REGISTRATION_STATUS_CONFIG } from '@/data/registrationConfig';
import { usePublicEvent } from '@/features/public/PublicEventContext';

function formatDeadline(iso: string | null, timeZone: string): string | null {
  if (!iso) return null;
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return iso;
  try {
    return new Intl.DateTimeFormat('en-US', {
      dateStyle: 'medium',
      timeStyle: 'short',
      timeZone: timeZone || 'Asia/Colombo',
    }).format(parsed);
  } catch {
    return parsed.toLocaleString();
  }
}

/**
 * Live editorial status banner synchronized with backend {@code /api/public/event}:
 * displays closed state, registration deadline, and optional organizer announcement.
 */
export function RegistrationStatusNotice() {
  const { event, loading, error } = usePublicEvent();

  if (loading && !event) {
    return null;
  }

  const isOpen = event ? event.registrationCurrentlyOpen : REGISTRATION_STATUS_CONFIG.isOpen;
  const announcement = event?.registrationAnnouncement?.trim() || null;
  const deadlineFormatted = event?.registrationDeadline
    ? formatDeadline(event.registrationDeadline, event.timeZone)
    : null;

  return (
    <div className="space-y-3">
      {!isOpen ? (
        <div
          role="status"
          aria-live="polite"
          className="relative overflow-hidden rounded-2xl border border-[#C8102E]/20 bg-white px-5 py-4 shadow-[0_10px_30px_-20px_rgba(200,16,46,0.25)]"
        >
          <div
            aria-hidden="true"
            className="absolute inset-y-0 left-0 w-1 bg-gradient-to-b from-[#C8102E] to-[#9B0B23]"
          />
          <div className="flex items-start gap-3.5 pl-1">
            <span className="mt-0.5 inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-[#C8102E]/10 text-[#C8102E]">
              <CalendarClock className="h-4 w-4" aria-hidden="true" />
            </span>

            <div className="space-y-1">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-[#C8102E]/10 px-2.5 py-0.5 text-[10px] font-bold tracking-[0.14em] text-[#C8102E] uppercase">
                <span className="h-1.5 w-1.5 rounded-full bg-[#C8102E]" aria-hidden="true" />
                Registration Closed
              </span>
              <p className="font-display text-sm font-bold text-[#171717] sm:text-[15px]">
                Donor Registration Is Currently Closed
              </p>
              <p className="text-xs leading-relaxed text-[#666666] sm:text-[13px]">
                {event?.registrationClosedReason || REGISTRATION_STATUS_CONFIG.description}
              </p>
              {deadlineFormatted ? (
                <p className="inline-flex items-center gap-1.5 pt-1 text-[11px] font-semibold text-[#555555]">
                  <Clock className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
                  Deadline: {deadlineFormatted} ({event?.timeZone || 'Asia/Colombo'})
                </p>
              ) : null}
            </div>
          </div>
        </div>
      ) : deadlineFormatted ? (
        <div className="flex items-center justify-between gap-3 rounded-2xl border border-[#171717]/10 bg-white px-4 py-3 text-xs text-[#4A4A4A]">
          <span className="inline-flex items-center gap-2 font-semibold text-[#171717]">
            <Clock className="h-4 w-4 text-[#C8102E]" aria-hidden="true" />
            Registration closes on {deadlineFormatted} ({event?.timeZone || 'Asia/Colombo'})
          </span>
        </div>
      ) : null}

      {announcement ? (
        <div
          role="note"
          className="flex items-start gap-3 rounded-2xl border border-[#171717]/10 bg-white px-5 py-3.5 text-xs leading-relaxed text-[#333333] shadow-2xs sm:text-[13px]"
        >
          <Megaphone className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
          <p>{announcement}</p>
        </div>
      ) : null}

      {error && !event ? (
        <p className="text-xs text-[#666666]">
          Live registration availability could not be verified. Submissions remain checked by the server.
        </p>
      ) : null}
    </div>
  );
}
