import { useState } from 'react';
import { Pencil, Users } from 'lucide-react';
import type { TimeSlotView } from '@/features/admin/slotAndNotificationApi';
import { cn } from '@/utils/cn';

interface TimeSlotGridProps {
  slots: TimeSlotView[];
  busyAction: string | null;
  onUpdateCapacity: (slotId: string, capacity: number) => Promise<void>;
  onViewDonors: (slot: TimeSlotView) => void;
}

function formatColomboTimeRange(startIso: string, endIso: string): string {
  try {
    const fmt = new Intl.DateTimeFormat('en-US', {
      hour: 'numeric',
      minute: '2-digit',
      hour12: true,
      timeZone: 'Asia/Colombo',
    });
    return `${fmt.format(new Date(startIso))} – ${fmt.format(new Date(endIso))}`;
  } catch {
    return `${startIso} – ${endIso}`;
  }
}

export function TimeSlotGrid({
  slots,
  busyAction,
  onUpdateCapacity,
  onViewDonors,
}: TimeSlotGridProps) {
  const [editingSlot, setEditingSlot] = useState<TimeSlotView | null>(null);
  const [capacityInput, setCapacityInput] = useState('');
  const [capacityError, setCapacityError] = useState<string | null>(null);

  const openEditModal = (slot: TimeSlotView) => {
    setEditingSlot(slot);
    setCapacityInput(String(slot.capacity));
    setCapacityError(null);
  };

  const submitCapacity = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingSlot) return;
    const parsed = Number.parseInt(capacityInput, 10);
    if (Number.isNaN(parsed) || parsed < 1) {
      setCapacityError('Capacity must be at least 1.');
      return;
    }
    if (parsed < editingSlot.allocatedCount) {
      setCapacityError(
        `Capacity cannot be reduced below ${editingSlot.allocatedCount} already assigned donors.`,
      );
      return;
    }
    await onUpdateCapacity(editingSlot.slotId, parsed);
    setEditingSlot(null);
  };

  if (slots.length === 0) {
    return (
      <section className="rounded-2xl border border-dashed border-[#171717]/18 bg-white p-10 text-center">
        <p className="font-display text-sm font-bold text-[#171717]">
          No time slots generated yet
        </p>
        <p className="mt-1 text-xs text-[#666666]">
          Save your Event Date, Venue, and campaign Start/End hours above, then click{' '}
          <strong>Generate 30-Min Slots</strong>.
        </p>
      </section>
    );
  }

  return (
    <section className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="font-display text-base font-extrabold text-[#171717]">
            Donation Time Slots ({slots.length})
          </h2>
          <p className="text-xs text-[#666666]">
            Increasing capacity opens new seats for future or manual batch registrations only —
            previously assigned donors are never moved automatically.
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
        {slots.map((slot) => {
          const ratio =
            slot.capacity > 0
              ? Math.min(100, Math.round((slot.allocatedCount / slot.capacity) * 100))
              : 0;
          const isFull = slot.status === 'FULL';

          return (
            <div
              key={slot.slotId}
              className="flex flex-col justify-between rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-[0_8px_22px_-18px_rgba(23,23,23,0.16)]"
            >
              <div>
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="font-display text-sm font-extrabold text-[#171717]">
                      {slot.slotLabel || formatColomboTimeRange(slot.startTime, slot.endTime)}
                    </p>
                    <p className="mt-0.5 text-xs text-[#666666]">
                      {formatColomboTimeRange(slot.startTime, slot.endTime)}
                    </p>
                  </div>

                  <span
                    className={cn(
                      'rounded-full px-2.5 py-0.5 text-[10px] font-bold tracking-[0.14em] uppercase',
                      slot.status === 'FULL'
                        ? 'bg-[#C8102E]/10 text-[#C8102E]'
                        : slot.status === 'INACTIVE'
                          ? 'bg-neutral-100 text-neutral-600'
                          : 'bg-emerald-50 text-emerald-700',
                    )}
                  >
                    {slot.status}
                  </span>
                </div>

                <div className="mt-4">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-semibold text-[#4A4A4A]">Assigned / Capacity</span>
                    <span className="font-mono font-bold text-[#171717]">
                      {slot.allocatedCount} / {slot.capacity}{' '}
                      <span className="font-sans font-normal text-[#666666]">
                        ({slot.availableSeats} free)
                      </span>
                    </span>
                  </div>
                  <div className="mt-1.5 h-2 w-full overflow-hidden rounded-full bg-[#FAF9F7]">
                    <div
                      className={cn(
                        'h-full rounded-full transition-all',
                        isFull ? 'bg-[#C8102E]' : 'bg-emerald-600',
                      )}
                      style={{ width: `${ratio}%` }}
                    />
                  </div>
                </div>
              </div>

              <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#171717]/8 pt-3.5">
                <button
                  type="button"
                  onClick={() => onViewDonors(slot)}
                  className="inline-flex min-h-10 flex-1 items-center justify-center gap-1.5 rounded-lg border border-[#171717]/12 bg-[#FAF9F7] px-3 py-1.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/35 hover:text-[#C8102E] sm:min-h-9 sm:flex-none"
                >
                  <Users className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>View Donors ({slot.allocatedCount})</span>
                </button>

                <button
                  type="button"
                  disabled={busyAction !== null}
                  onClick={() => openEditModal(slot)}
                  className="inline-flex min-h-10 flex-1 items-center justify-center gap-1.5 rounded-lg border border-[#171717]/12 bg-white px-3 py-1.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/35 hover:text-[#C8102E] disabled:opacity-50 sm:min-h-9 sm:flex-none"
                >
                  <Pencil className="h-3 w-3" aria-hidden="true" />
                  <span>Edit Capacity</span>
                </button>
              </div>
            </div>
          );
        })}
      </div>

      {editingSlot ? (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
        >
          <form
            onSubmit={(e) => void submitCapacity(e)}
            className="max-h-[90dvh] w-full max-w-md overflow-y-auto rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-xl sm:p-6"
          >
            <h3 className="font-display text-base font-extrabold text-[#171717]">
              Adjust Slot Capacity — {editingSlot.slotLabel}
            </h3>
            <p className="mt-1.5 text-xs text-[#666666]">
              Currently assigned: <strong>{editingSlot.allocatedCount}</strong> donor(s). Reducing
              below {editingSlot.allocatedCount} is blocked to protect confirmed appointments.
            </p>

            <div className="mt-4">
              <label
                htmlFor="edit-slot-capacity-input"
                className="block text-[11px] font-bold tracking-[0.14em] text-[#666666] uppercase"
              >
                New Maximum Capacity
              </label>
              <input
                id="edit-slot-capacity-input"
                type="number"
                min={Math.max(1, editingSlot.allocatedCount)}
                max={1000}
                required
                value={capacityInput}
                onChange={(e) => {
                  setCapacityInput(e.target.value);
                  setCapacityError(null);
                }}
                className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-sm font-bold text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
              />
            </div>

            {capacityError ? (
              <p role="alert" className="mt-2 text-xs font-semibold text-[#C8102E]">
                {capacityError}
              </p>
            ) : null}

            <div className="mt-5 flex justify-end gap-2.5">
              <button
                type="button"
                onClick={() => setEditingSlot(null)}
                className="min-h-10 rounded-xl border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={busyAction !== null}
                className="min-h-10 rounded-xl bg-[#171717] px-4 text-xs font-bold text-white hover:bg-[#C8102E] disabled:opacity-50"
              >
                Save Capacity
              </button>
            </div>
          </form>
        </div>
      ) : null}
    </section>
  );
}

