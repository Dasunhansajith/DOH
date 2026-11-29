import { RefreshCw } from 'lucide-react';
import type {
  NotificationChannel,
  NotificationHistoryItem,
} from '@/features/admin/slotAndNotificationApi';
import { cn } from '@/utils/cn';

interface NotificationHistoryPanelProps {
  items: NotificationHistoryItem[];
  loading: boolean;
  channelFilter: NotificationChannel | 'ALL';
  onFilterChange: (next: NotificationChannel | 'ALL') => void;
  onRefresh: () => Promise<void>;
}

const STATUS_BADGE: Record<string, string> = {
  SENT: 'bg-sky-50 text-sky-700',
  DELIVERED: 'bg-emerald-50 text-emerald-700',
  QUEUED: 'bg-amber-50 text-amber-800',
  PENDING: 'bg-amber-50 text-amber-800',
  PROCESSING: 'bg-indigo-50 text-indigo-700',
  FAILED: 'bg-[#C8102E]/10 text-[#C8102E]',
  DELIVERY_DISABLED: 'bg-neutral-100 text-neutral-600',
};

export function NotificationHistoryPanel({
  items,
  loading,
  channelFilter,
  onFilterChange,
  onRefresh,
}: NotificationHistoryPanelProps) {
  return (
    <section className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#171717]/8 pb-4">
        <div>
          <h2 className="font-display text-base font-extrabold text-[#171717]">
            Email &amp; SMS Dispatch History
          </h2>
          <p className="text-xs text-[#666666]">
            Tracks independent Email and SMS jobs. Delivery status shows <strong>SENT</strong> when
            accepted by provider and upgrades to <strong>DELIVERED</strong> only on receipt.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {(['ALL', 'EMAIL', 'SMS'] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => onFilterChange(tab)}
              className={cn(
                'min-h-9 rounded-full px-3.5 text-xs font-bold transition',
                channelFilter === tab
                  ? 'bg-[#171717] text-white'
                  : 'bg-[#FAF9F7] text-[#4A4A4A] hover:text-[#171717]',
              )}
            >
              {tab}
            </button>
          ))}
          <button
            type="button"
            onClick={() => void onRefresh()}
            disabled={loading}
            className="inline-flex min-h-9 items-center gap-1.5 rounded-full border border-[#171717]/15 px-3 text-xs font-bold text-[#171717] hover:border-[#C8102E]/40"
          >
            <RefreshCw className={cn('h-3.5 w-3.5', loading && 'animate-spin')} />
            <span>Refresh</span>
          </button>
        </div>
      </div>

      {items.length === 0 ? (
        <p className="py-8 text-center text-xs text-[#666666]">
          No notification dispatch records match this filter yet.
        </p>
      ) : (
        <div className="mt-4 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-[#171717]/8 bg-[#FAF9F7] text-[10px] font-bold tracking-[0.12em] text-[#666666] uppercase">
                <th className="px-3 py-2.5">Ref</th>
                <th className="px-3 py-2.5">Donor</th>
                <th className="px-3 py-2.5">Channel</th>
                <th className="px-3 py-2.5">Recipient</th>
                <th className="px-3 py-2.5">Status</th>
                <th className="px-3 py-2.5">Provider</th>
                <th className="px-3 py-2.5">Note</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#171717]/8">
              {items.map((item) => (
                <tr key={item.jobId}>
                  <td className="px-3 py-2.5 font-mono font-semibold text-[#171717]">
                    {item.registrationReference}
                  </td>
                  <td className="px-3 py-2.5 font-semibold text-[#171717]">{item.donorName}</td>
                  <td className="px-3 py-2.5 font-bold">{item.channel}</td>
                  <td className="px-3 py-2.5 font-mono text-[#666666]">{item.maskedRecipient}</td>
                  <td className="px-3 py-2.5">
                    <span
                      className={cn(
                        'rounded-full px-2.5 py-0.5 text-[10px] font-bold',
                        STATUS_BADGE[item.status] || 'bg-neutral-100 text-neutral-700',
                      )}
                    >
                      {item.status}
                    </span>
                  </td>
                  <td className="px-3 py-2.5 text-[#4A4A4A]">
                    {item.providerName || '—'}
                    {item.providerStatus ? ` (${item.providerStatus})` : ''}
                  </td>
                  <td className="max-w-xs truncate px-3 py-2.5 text-[#666666]" title={item.lastError || ''}>
                    {item.lastError || (item.sentAt ? 'Queued/Dispatched' : 'Waiting retry')}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

