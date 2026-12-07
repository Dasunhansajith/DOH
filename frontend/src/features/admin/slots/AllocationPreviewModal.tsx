import { AlertTriangle, Layers3, X } from 'lucide-react';
import type { AllocationPreview } from '@/features/admin/slotAndNotificationApi';

interface AllocationPreviewModalProps {
  preview: AllocationPreview | null;
  mode: 'pending' | 'waitlist' | null;
  busy: boolean;
  onClose: () => void;
  onConfirm: () => Promise<void>;
}

export function AllocationPreviewModal({
  preview,
  mode,
  busy,
  onClose,
  onConfirm,
}: AllocationPreviewModalProps) {
  if (!preview || !mode) return null;

  const title =
    mode === 'pending'
      ? 'Assign Pending Donors in Registration Order'
      : 'Assign Waitlisted Donors to Open Seats';

  return (
    <div
      role="dialog"
      aria-modal="true"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
    >
      <div className="flex max-h-[90dvh] w-full max-w-2xl flex-col overflow-hidden rounded-2xl border border-[#171717]/10 bg-white shadow-2xl">
        <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 px-5 py-4 sm:px-6">
          <div className="flex items-center gap-2.5">
            <Layers3 className="h-5 w-5 text-[#C8102E]" aria-hidden="true" />
            <h3 className="font-display text-base font-extrabold text-[#171717]">{title}</h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-lg p-1.5 text-[#666666] hover:bg-[#FAF9F7] hover:text-[#171717]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="space-y-4 overflow-y-auto p-6 text-xs">
          {!preview.scheduleConfirmed ? (
            <div className="flex items-start gap-2.5 rounded-xl border border-amber-300 bg-amber-50 p-3.5 text-amber-900">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>
                The event schedule is still <strong>DRAFT</strong>. Confirm the event date, venue,
                and time slots before allocating donors.
              </span>
            </div>
          ) : null}

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div className="rounded-xl bg-[#FAF9F7] p-3">
              <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                Queue Size
              </p>
              <p className="mt-1 font-display text-lg font-extrabold text-[#171717]">
                {preview.eligibleQueueCount}
              </p>
            </div>
            <div className="rounded-xl bg-emerald-50 p-3">
              <p className="text-[10px] font-bold tracking-wider text-emerald-800 uppercase">
                Will Assign
              </p>
              <p className="mt-1 font-display text-lg font-extrabold text-emerald-700">
                {preview.projectedAssignedCount}
              </p>
            </div>
            <div className="rounded-xl bg-amber-50 p-3">
              <p className="text-[10px] font-bold tracking-wider text-amber-800 uppercase">
                Remain Waitlisted
              </p>
              <p className="mt-1 font-display text-lg font-extrabold text-amber-700">
                {preview.projectedWaitlistedCount}
              </p>
            </div>
            <div className="rounded-xl bg-[#FAF9F7] p-3">
              <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                Free Seats Now
              </p>
              <p className="mt-1 font-display text-lg font-extrabold text-[#171717]">
                {preview.totalAvailableSeatsBefore}
              </p>
            </div>
          </div>

          {preview.slotProjections.length > 0 ? (
            <div>
              <p className="mb-2 font-bold text-[#171717]">Projected Slot Additions</p>
              <div className="max-h-36 overflow-y-auto rounded-xl border border-[#171717]/10">
                <table className="w-full text-left text-xs">
                  <thead className="bg-[#FAF9F7] text-[10px] font-bold text-[#666666] uppercase">
                    <tr>
                      <th className="px-3 py-2">Slot</th>
                      <th className="px-3 py-2">Current</th>
                      <th className="px-3 py-2">Adding</th>
                      <th className="px-3 py-2">After</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#171717]/8">
                    {preview.slotProjections.map((sp) => (
                      <tr key={sp.slotId}>
                        <td className="px-3 py-2 font-semibold text-[#171717]">{sp.slotLabel}</td>
                        <td className="px-3 py-2">
                          {sp.currentAllocated}/{sp.capacity}
                        </td>
                        <td className="px-3 py-2 font-bold text-emerald-700">
                          +{sp.projectedAdditions}
                        </td>
                        <td className="px-3 py-2">
                          {sp.projectedFinalAllocated}/{sp.capacity}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          ) : null}

          {preview.sampleDonors.length > 0 ? (
            <div>
              <p className="mb-2 font-bold text-[#171717]">
                FCFS Order Preview (showing up to {preview.sampleDonors.length})
              </p>
              <div className="max-h-40 overflow-y-auto rounded-xl border border-[#171717]/10">
                <table className="w-full text-left text-xs">
                  <thead className="bg-[#FAF9F7] text-[10px] font-bold text-[#666666] uppercase">
                    <tr>
                      <th className="px-3 py-2">Reference</th>
                      <th className="px-3 py-2">Donor</th>
                      <th className="px-3 py-2">Outcome</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#171717]/8">
                    {preview.sampleDonors.map((d) => (
                      <tr key={d.registrationId}>
                        <td className="px-3 py-2 font-mono">{d.registrationReference}</td>
                        <td className="px-3 py-2 font-semibold text-[#171717]">{d.donorName}</td>
                        <td className="px-3 py-2">
                          {d.projectedSlotLabel ? (
                            <span className="font-bold text-emerald-700">
                              CONFIRMED · {d.projectedSlotLabel}
                            </span>
                          ) : (
                            <span className="font-bold text-amber-700">{d.projectedStatus}</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          ) : null}
        </div>

        <div className="flex items-center justify-between gap-3 border-t border-[#171717]/8 px-6 py-4">
          <p className="text-[11px] text-[#666666]">
            Executing allocation assigns slots only; Email and SMS remain separate manual actions.
          </p>
          <div className="flex shrink-0 gap-2.5">
            <button
              type="button"
              onClick={onClose}
              className="min-h-10 rounded-xl border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={busy || !preview.scheduleConfirmed || preview.eligibleQueueCount === 0}
              onClick={() => void onConfirm()}
              className="min-h-10 rounded-xl bg-[#C8102E] px-4 text-xs font-bold text-white hover:bg-[#a60d26] disabled:cursor-not-allowed disabled:opacity-50"
            >
              {busy ? 'Allocating...' : 'Confirm Assignment'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

