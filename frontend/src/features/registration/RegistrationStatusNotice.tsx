import { CalendarClock } from 'lucide-react';
import { REGISTRATION_STATUS_CONFIG } from '@/data/registrationConfig';

/**
 * Modern editorial status banner indicating that 2027 registration opens pending confirmation.
 */
export function RegistrationStatusNotice() {
  if (REGISTRATION_STATUS_CONFIG.isOpen) return null;

  return (
    <div
      role="status"
      aria-live="polite"
      className="relative overflow-hidden rounded-2xl border border-[#C8102E]/15 bg-white px-5 py-4 shadow-[0_10px_30px_-20px_rgba(200,16,46,0.25)]"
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
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1.5 rounded-full bg-[#C8102E]/10 px-2.5 py-0.5 text-[10px] font-bold tracking-[0.14em] text-[#C8102E] uppercase">
              <span className="h-1.5 w-1.5 rounded-full bg-[#C8102E]" aria-hidden="true" />
              {REGISTRATION_STATUS_CONFIG.statusPill}
            </span>
          </div>
          <p className="font-display text-sm font-bold text-[#171717] sm:text-[15px]">
            {REGISTRATION_STATUS_CONFIG.heading}
          </p>
          <p className="text-xs leading-relaxed text-[#666666] sm:text-[13px]">
            {REGISTRATION_STATUS_CONFIG.description}
          </p>
        </div>
      </div>
    </div>
  );
}
