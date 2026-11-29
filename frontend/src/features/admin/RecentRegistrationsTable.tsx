import { AlertCircle, ChevronLeft, ChevronRight, RefreshCw, Users } from 'lucide-react';
import type {
  AdminRecentRegistrationsPage,
  RecentDonorRegistrationItem,
} from '@/features/admin/adminApi';
import { cn } from '@/utils/cn';

interface RecentRegistrationsTableProps {
  data: AdminRecentRegistrationsPage | null;
  isLoading: boolean;
  errorMessage: string | null;
  onRetry: () => void;
  onPageChange: (nextPage: number) => void;
}

function formatRegistrationTimestamp(iso: string): string {
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(parsed);
}

function formatSlotBadge(item: RecentDonorRegistrationItem): { label: string; className: string } {
  switch (item.slotAssignmentStatus) {
    case 'ASSIGNED':
      return {
        label: item.assignedSlotLabel || 'Assigned',
        className: 'bg-emerald-50 text-emerald-800 border-emerald-200',
      };
    case 'PENDING':
      return {
        label: 'Pending Slot',
        className: 'bg-amber-50 text-amber-800 border-amber-200',
      };
    case 'WAITLISTED':
      return {
        label: 'Waitlisted',
        className: 'bg-neutral-100 text-neutral-700 border-neutral-200',
      };
    case 'CANCELLED':
      return {
        label: 'Cancelled',
        className: 'bg-rose-50 text-rose-800 border-rose-200',
      };
  }
}

function formatCheckInBadge(item: RecentDonorRegistrationItem): { label: string; className: string } {
  switch (item.checkInStatus) {
    case 'CHECKED_IN':
      return {
        label: 'Checked In',
        className: 'bg-emerald-50 text-emerald-800 border-emerald-200',
      };
    case 'NOT_CHECKED_IN':
      return {
        label: 'Not Checked In',
        className: 'bg-neutral-100 text-neutral-700 border-neutral-200',
      };
    case 'REVOKED':
    case 'CANCELLED':
      return {
        label: 'Cancelled',
        className: 'bg-rose-50 text-rose-800 border-rose-200',
      };
    case 'EXPIRED':
      return {
        label: 'Expired',
        className: 'bg-slate-100 text-slate-700 border-slate-200',
      };
    case 'NO_TICKET':
      return {
        label: 'Pending Ticket',
        className: 'bg-neutral-100 text-neutral-600 border-neutral-200',
      };
  }
}

export function RecentRegistrationsTable({
  data,
  isLoading,
  errorMessage,
  onRetry,
  onPageChange,
}: RecentRegistrationsTableProps) {
  const items = data?.items ?? [];
  const totalPages = data?.totalPages ?? 0;
  const currentPage = data?.page ?? 0;

  return (
    <section className="rounded-2xl border border-[#171717]/10 bg-white shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#171717]/8 px-5 py-4 sm:px-6">
        <div>
          <h2 className="font-display text-lg font-extrabold text-[#171717]">
            Recent Donor Registrations
          </h2>
          <p className="text-xs text-[#666666]">
            Latest campaign registrations from PostgreSQL (sensitive personal details omitted).
          </p>
        </div>

        {data ? (
          <span className="rounded-full bg-[#FAF9F7] px-3 py-1 text-xs font-semibold text-[#666666]">
            {data.totalItems} total
          </span>
        ) : null}
      </div>

      {errorMessage ? (
        <div role="alert" className="flex flex-col items-center gap-3 px-6 py-10 text-center">
          <span className="inline-flex h-11 w-11 items-center justify-center rounded-2xl bg-[#C8102E]/10 text-[#C8102E]">
            <AlertCircle className="h-5 w-5" aria-hidden="true" />
          </span>
          <p className="max-w-md text-sm text-[#444444]">{errorMessage}</p>
          <button
            type="button"
            onClick={onRetry}
            className="inline-flex min-h-10 items-center gap-2 rounded-full border border-[#171717]/15 bg-white px-4 py-2 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/35 hover:text-[#C8102E]"
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            Retry
          </button>
        </div>
      ) : isLoading && items.length === 0 ? (
        <div className="space-y-3 p-5 sm:p-6">
          {Array.from({ length: 4 }).map((_, index) => (
            <div
              key={index}
              className="h-12 animate-pulse rounded-xl bg-[#FAF9F7]"
            />
          ))}
        </div>
      ) : items.length === 0 ? (
        <div className="flex flex-col items-center gap-2 px-6 py-12 text-center">
          <span className="inline-flex h-11 w-11 items-center justify-center rounded-2xl bg-[#FAF9F7] text-[#666666]">
            <Users className="h-5 w-5" aria-hidden="true" />
          </span>
          <p className="font-display text-sm font-bold text-[#171717]">
            No donor registrations recorded yet
          </p>
          <p className="max-w-sm text-xs text-[#666666]">
            Submitted registrations from the public registration page will appear here
            automatically.
          </p>
        </div>
      ) : (
        <>
          {/* Desktop Table */}
          <div className="hidden overflow-x-auto md:block">
            <table className="w-full border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-[#171717]/8 bg-[#FAF9F7] text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                  <th className="px-6 py-3.5">Reference</th>
                  <th className="px-4 py-3.5">Donor Name</th>
                  <th className="px-4 py-3.5">Registered Date</th>
                  <th className="px-4 py-3.5">Slot Status</th>
                  <th className="px-6 py-3.5">Check-in Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#171717]/8">
                {items.map((item) => {
                  const slotBadge = formatSlotBadge(item);
                  const checkInBadge = formatCheckInBadge(item);
                  return (
                    <tr key={item.registrationId} className="transition hover:bg-[#FAF9F7]/70">
                      <td className="px-6 py-4 font-mono text-xs font-semibold text-[#171717]">
                        {item.registrationReference}
                      </td>
                      <td className="px-4 py-4 font-semibold text-[#171717]">{item.donorName}</td>
                      <td className="px-4 py-4 text-xs text-[#666666]">
                        {formatRegistrationTimestamp(item.registeredAt)}
                      </td>
                      <td className="px-4 py-4">
                        <span
                          className={cn(
                            'inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold',
                            slotBadge.className,
                          )}
                        >
                          {slotBadge.label}
                        </span>
                      </td>
                      <td className="px-6 py-4">
                        <span
                          className={cn(
                            'inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold',
                            checkInBadge.className,
                          )}
                        >
                          {checkInBadge.label}
                        </span>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Mobile Card List */}
          <div className="divide-y divide-[#171717]/8 md:hidden">
            {items.map((item) => {
              const slotBadge = formatSlotBadge(item);
              const checkInBadge = formatCheckInBadge(item);
              return (
                <div key={item.registrationId} className="space-y-2.5 p-4">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="font-semibold text-[#171717]">{item.donorName}</p>
                      <p className="font-mono text-xs text-[#666666]">
                        {item.registrationReference}
                      </p>
                    </div>
                    <span className="text-[11px] text-[#666666]">
                      {formatRegistrationTimestamp(item.registeredAt)}
                    </span>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <span
                      className={cn(
                        'inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold',
                        slotBadge.className,
                      )}
                    >
                      {slotBadge.label}
                    </span>
                    <span
                      className={cn(
                        'inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold',
                        checkInBadge.className,
                      )}
                    >
                      {checkInBadge.label}
                    </span>
                  </div>
                </div>
              );
            })}
          </div>

          {/* Pagination */}
          {totalPages > 1 ? (
            <div className="flex items-center justify-between border-t border-[#171717]/8 px-5 py-3.5 text-xs text-[#666666] sm:px-6">
              <span>
                Page {currentPage + 1} of {totalPages}
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={currentPage <= 0 || isLoading}
                  onClick={() => onPageChange(currentPage - 1)}
                  className="inline-flex min-h-10 items-center gap-1 rounded-full border border-[#171717]/15 px-3.5 font-semibold text-[#171717] transition hover:border-[#C8102E]/40 disabled:opacity-45"
                >
                  <ChevronLeft className="h-3.5 w-3.5" aria-hidden="true" />
                  Prev
                </button>
                <button
                  type="button"
                  disabled={currentPage + 1 >= totalPages || isLoading}
                  onClick={() => onPageChange(currentPage + 1)}
                  className="inline-flex min-h-10 items-center gap-1 rounded-full border border-[#171717]/15 px-3.5 font-semibold text-[#171717] transition hover:border-[#C8102E]/40 disabled:opacity-45"
                >
                  Next
                  <ChevronRight className="h-3.5 w-3.5" aria-hidden="true" />
                </button>
              </div>
            </div>
          ) : null}
        </>
      )}
    </section>
  );
}

