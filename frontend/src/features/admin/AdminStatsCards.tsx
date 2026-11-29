import { CalendarClock, CheckCircle2, Clock, Users } from 'lucide-react';
import type { AdminDashboardOverview } from '@/features/admin/adminApi';
import { cn } from '@/utils/cn';

interface AdminStatsCardsProps {
  overview: AdminDashboardOverview | null;
  isLoading: boolean;
}

export function AdminStatsCards({ overview, isLoading }: AdminStatsCardsProps) {
  if (isLoading && !overview) {
    return (
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {Array.from({ length: 4 }).map((_, index) => (
          <div
            key={index}
            className="animate-pulse rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-2xs"
          >
            <div className="flex items-center justify-between">
              <div className="h-3 w-28 rounded-full bg-[#171717]/10" />
              <div className="h-9 w-9 rounded-xl bg-[#171717]/10" />
            </div>
            <div className="mt-4 h-8 w-16 rounded-lg bg-[#171717]/12" />
            <div className="mt-3 h-3 w-36 rounded-full bg-[#171717]/8" />
          </div>
        ))}
      </div>
    );
  }

  const cards = [
    {
      label: 'Total Registered Donors',
      value: overview ? String(overview.totalRegisteredDonors) : '—',
      detail: overview
        ? `${overview.confirmedDonors} confirmed · ${overview.cancelledDonors} cancelled`
        : 'Waiting for campaign metrics',
      icon: Users,
      accentClass: 'bg-[#C8102E]/10 text-[#C8102E]',
    },
    {
      label: 'Checked-in Donors',
      value: overview ? String(overview.checkedInDonors) : '—',
      detail:
        overview && !overview.checkInDataAvailable
          ? 'No check-ins recorded yet'
          : 'Verified via campaign day check-in',
      icon: CheckCircle2,
      accentClass: 'bg-emerald-50 text-emerald-700',
    },
    {
      label: 'Awaiting Check-in / Not Arrived',
      value: overview ? String(overview.awaitingCheckInDonors) : '—',
      detail: overview
        ? 'Active registrations not yet checked in'
        : 'Waiting for campaign metrics',
      icon: Clock,
      accentClass: 'bg-neutral-100 text-[#171717]',
    },
    {
      label: 'Donors Pending Slot Assignment',
      value: overview ? String(overview.pendingSlotDonors) : '—',
      detail: overview
        ? overview.activeTimeSlotCount === 0
          ? 'No active time slots configured yet'
          : `${overview.activeTimeSlotCount} active slot window(s) configured`
        : 'Waiting for campaign metrics',
      icon: CalendarClock,
      accentClass: 'bg-amber-50 text-amber-800',
    },
  ];

  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {cards.map((card) => {
        const Icon = card.icon;
        return (
          <div
            key={card.label}
            className="rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]"
          >
            <div className="flex items-start justify-between gap-3">
              <p className="text-xs font-bold tracking-[0.06em] text-[#666666] uppercase">
                {card.label}
              </p>
              <span
                className={cn(
                  'inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl',
                  card.accentClass,
                )}
              >
                <Icon className="h-5 w-5" aria-hidden="true" />
              </span>
            </div>

            <p className="mt-3 font-display text-3xl font-extrabold tracking-tight text-[#171717]">
              {card.value}
            </p>
            <p className="mt-1.5 text-xs text-[#666666]">{card.detail}</p>
          </div>
        );
      })}
    </div>
  );
}

