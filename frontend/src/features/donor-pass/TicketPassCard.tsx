import {
  AlertTriangle,
  BadgeCheck,
  Calendar,
  CheckCircle2,
  Clock,
  MapPin,
  ShieldAlert,
  ShieldCheck,
  Ticket,
  XCircle,
} from 'lucide-react';
import { motion, useReducedMotion } from 'framer-motion';
import type { TicketVerificationApiResponse } from '@/features/donor-pass/ticketApi';
import {
  buildTicketPresentation,
  type TicketVisualTone,
} from '@/features/donor-pass/ticketPresentation';
import { cn } from '@/utils/cn';

interface TicketPassCardProps {
  ticket: TicketVerificationApiResponse;
}

const TONE_STYLES: Record<
  TicketVisualTone,
  {
    headerBg: string;
    pillBg: string;
    iconBg: string;
    noticeBg: string;
    accentText: string;
  }
> = {
  emerald: {
    headerBg: 'bg-gradient-to-br from-[#0B3B2E] via-[#0E4A3A] to-[#082A20]',
    pillBg: 'border-emerald-300/35 bg-emerald-400/20 text-emerald-100',
    iconBg: 'border-emerald-300/30 bg-emerald-400/15 text-emerald-200',
    noticeBg: 'border-emerald-600/20 bg-emerald-50 text-emerald-950',
    accentText: 'text-emerald-800',
  },
  amber: {
    headerBg: 'bg-gradient-to-br from-[#1C2D26] via-[#263529] to-[#13221C]',
    pillBg: 'border-amber-300/40 bg-amber-400/20 text-amber-100',
    iconBg: 'border-amber-300/35 bg-amber-400/15 text-amber-200',
    noticeBg: 'border-amber-500/25 bg-amber-50/90 text-amber-950',
    accentText: 'text-amber-800',
  },
  teal: {
    headerBg: 'bg-gradient-to-br from-[#0F3338] via-[#134248] to-[#0A2529]',
    pillBg: 'border-teal-300/35 bg-teal-400/20 text-teal-100',
    iconBg: 'border-teal-300/30 bg-teal-400/15 text-teal-200',
    noticeBg: 'border-teal-600/20 bg-teal-50 text-teal-950',
    accentText: 'text-teal-800',
  },
  crimson: {
    headerBg: 'bg-gradient-to-br from-[#3A1219] via-[#4C1720] to-[#270B10]',
    pillBg: 'border-rose-300/35 bg-rose-400/20 text-rose-100',
    iconBg: 'border-rose-300/30 bg-rose-400/15 text-rose-200',
    noticeBg: 'border-rose-500/25 bg-rose-50 text-rose-950',
    accentText: 'text-rose-800',
  },
  slate: {
    headerBg: 'bg-gradient-to-br from-[#1E292B] via-[#263336] to-[#141D1F]',
    pillBg: 'border-slate-300/30 bg-slate-400/20 text-slate-100',
    iconBg: 'border-slate-300/25 bg-slate-400/15 text-slate-200',
    noticeBg: 'border-slate-400/30 bg-slate-100 text-slate-900',
    accentText: 'text-slate-700',
  },
};

function renderToneIcon(tone: TicketVisualTone) {
  switch (tone) {
    case 'emerald':
      return <ShieldCheck className="h-7 w-7" aria-hidden="true" />;
    case 'amber':
      return <Clock className="h-7 w-7" aria-hidden="true" />;
    case 'teal':
      return <BadgeCheck className="h-7 w-7" aria-hidden="true" />;
    case 'crimson':
      return <XCircle className="h-7 w-7" aria-hidden="true" />;
    case 'slate':
      return <AlertTriangle className="h-7 w-7" aria-hidden="true" />;
  }
}

export function TicketPassCard({ ticket }: TicketPassCardProps) {
  const prefersReducedMotion = useReducedMotion();
  const presentation = buildTicketPresentation(ticket);
  const styles = TONE_STYLES[presentation.tone];

  return (
    <motion.article
      initial={prefersReducedMotion ? false : { opacity: 0, y: 14, scale: 0.985 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
      aria-label="Digital Donor Ticket"
      className="mx-auto w-full max-w-md overflow-hidden rounded-[28px] border border-emerald-200/15 bg-[#FAF9F7] text-[#171717] shadow-[0_32px_80px_-24px_rgba(0,0,0,0.68)]"
    >
      {/* Top Status Banner */}
      <div className={cn('relative px-6 pt-6 pb-7 text-[#FAF9F7] sm:px-8', styles.headerBg)}>
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-16 -right-16 h-44 w-44 rounded-full bg-emerald-300/10 blur-2xl"
        />

        <div className="relative flex items-start justify-between gap-4">
          <div className="space-y-1">
            <p className="text-[11px] font-bold tracking-[0.2em] text-emerald-200/80 uppercase">
              Digital Donor Ticket
            </p>
            <h2 className="font-display text-2xl font-extrabold tracking-[-0.02em] text-white sm:text-[1.65rem]">
              {presentation.headline}
            </h2>
          </div>

          <span
            className={cn(
              'inline-flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border backdrop-blur-md',
              styles.iconBg,
            )}
          >
            {renderToneIcon(presentation.tone)}
          </span>
        </div>

        <p className="relative mt-2.5 text-xs leading-relaxed text-emerald-50/80 sm:text-sm">
          {presentation.sublabel}
        </p>

        <div className="relative mt-5 flex flex-wrap items-center justify-between gap-2.5">
          <span
            className={cn(
              'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-[11px] font-bold tracking-[0.14em] uppercase',
              styles.pillBg,
            )}
          >
            <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
            {presentation.statusPill}
          </span>

          <span className="rounded-full border border-white/15 bg-black/20 px-3 py-1 font-mono text-xs font-semibold tracking-wider text-emerald-50">
            {ticket.ticketReference}
          </span>
        </div>
      </div>

      {/* Perforated Pass Divider */}
      <div className="relative flex items-center bg-[#FAF9F7]" aria-hidden="true">
        <span className="-ml-3 h-6 w-6 shrink-0 rounded-full bg-[#061A14]" />
        <div className="w-full border-t border-dashed border-[#171717]/15" />
        <span className="-mr-3 h-6 w-6 shrink-0 rounded-full bg-[#061A14]" />
      </div>

      {/* Ticket Details */}
      <div className="space-y-5 px-6 pt-3 pb-7 sm:px-8">
        <div className="flex flex-wrap items-start justify-between gap-3 border-b border-[#171717]/8 pb-4">
          <div>
            <p className="text-[10px] font-bold tracking-[0.18em] text-[#666666] uppercase">
              EVENT
            </p>
            <p className="mt-0.5 font-display text-lg font-extrabold text-[#171717]">
              {ticket.eventName}
            </p>
          </div>
          <div className="text-left sm:text-right">
            <p className="text-[10px] font-bold tracking-[0.18em] text-[#666666] uppercase">
              REGISTRATION STATUS
            </p>
            <p className={cn('mt-0.5 text-sm font-bold', styles.accentText)}>
              {presentation.registrationLabel}
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div className="rounded-2xl border border-[#171717]/8 bg-white p-3.5">
            <div className="flex items-center gap-1.5 text-[10px] font-bold tracking-[0.16em] text-[#666666] uppercase">
              <Ticket className="h-3.5 w-3.5 text-[#0E4A3A]" aria-hidden="true" />
              TICKET REFERENCE
            </div>
            <p className="mt-1.5 font-mono text-sm font-bold text-[#171717]">
              {ticket.ticketReference}
            </p>
          </div>

          <div className="rounded-2xl border border-[#171717]/8 bg-white p-3.5">
            <div className="flex items-center gap-1.5 text-[10px] font-bold tracking-[0.16em] text-[#666666] uppercase">
              <Calendar className="h-3.5 w-3.5 text-[#0E4A3A]" aria-hidden="true" />
              DONATION DATE
            </div>
            <p className="mt-1.5 text-sm font-bold text-[#171717]">
              {presentation.eventDateDisplay}
            </p>
          </div>

          <div className="rounded-2xl border border-[#171717]/8 bg-white p-3.5 sm:col-span-2">
            <div className="flex items-center gap-1.5 text-[10px] font-bold tracking-[0.16em] text-[#666666] uppercase">
              <Clock className="h-3.5 w-3.5 text-[#0E4A3A]" aria-hidden="true" />
              ASSIGNED TIME SLOT
            </div>
            <p className="mt-1.5 font-display text-sm font-bold text-[#171717]">
              {presentation.slotTitleDisplay}
            </p>
            {presentation.slotDetailDisplay ? (
              <p className="mt-0.5 text-xs text-[#555555]">{presentation.slotDetailDisplay}</p>
            ) : null}
          </div>

          <div className="rounded-2xl border border-[#171717]/8 bg-white p-3.5 sm:col-span-2">
            <div className="flex items-center gap-1.5 text-[10px] font-bold tracking-[0.16em] text-[#666666] uppercase">
              <MapPin className="h-3.5 w-3.5 text-[#0E4A3A]" aria-hidden="true" />
              EVENT VENUE
            </div>
            <p className="mt-1.5 text-sm font-bold text-[#171717]">{presentation.venueDisplay}</p>
          </div>
        </div>

        {/* Backend Status Guidance */}
        <div
          className={cn(
            'flex items-start gap-2.5 rounded-2xl border px-4 py-3.5 text-xs leading-relaxed sm:text-sm',
            styles.noticeBg,
          )}
        >
          <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 opacity-80" aria-hidden="true" />
          <p>{ticket.message}</p>
        </div>
      </div>
    </motion.article>
  );
}

