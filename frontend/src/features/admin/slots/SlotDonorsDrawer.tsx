import { useState } from 'react';
import { CalendarClock, Mail, MessageSquare, Users, X } from 'lucide-react';
import type {
  NotificationChannel,
  SlotAssignedDonor,
  TimeSlotView,
} from '@/features/admin/slotAndNotificationApi';

interface SlotDonorsDrawerProps {
  slot: TimeSlotView | null;
  donors: SlotAssignedDonor[];
  loading: boolean;
  error: string | null;
  onClose: () => void;
  onOpenNotificationPreview: (channel: NotificationChannel, donorIds: string[]) => void;
  onRequestChangeSlot: (donor: SlotAssignedDonor, slot: TimeSlotView) => void;
}

export function SlotDonorsDrawer({
  slot,
  donors,
  loading,
  error,
  onClose,
  onOpenNotificationPreview,
  onRequestChangeSlot,
}: SlotDonorsDrawerProps) {
  const [selectedIds, setSelectedIds] = useState<string[]>([]);

  if (!slot) return null;

  const toggleDonor = (id: string) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id],
    );
  };

  const targetIds = selectedIds.length > 0 ? selectedIds : donors.map((d) => d.registrationId);

  return (
    <div
      role="dialog"
      aria-modal="true"
      className="fixed inset-0 z-50 flex justify-end bg-black/45 backdrop-blur-xs"
    >
      <div className="flex h-full max-h-[100dvh] w-full max-w-xl flex-col bg-white pt-[env(safe-area-inset-top)] pb-[env(safe-area-inset-bottom)] shadow-2xl">
        <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 px-4 py-4 sm:px-6">
          <div className="flex items-center gap-2.5">
            <Users className="h-5 w-5 text-[#C8102E]" aria-hidden="true" />
            <div>
              <h3 className="font-display text-base font-extrabold text-[#171717]">
                {slot.slotLabel || 'Time Slot Roster'}
              </h3>
              <p className="text-xs text-[#666666]">
                {slot.allocatedCount} of {slot.capacity} seats filled
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close slot roster"
            className="rounded-lg p-1.5 text-[#666666] hover:bg-[#FAF9F7] hover:text-[#171717]"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#171717]/8 bg-[#FAF9F7] px-4 py-3 sm:px-6">
          <span className="text-xs font-semibold text-[#4A4A4A]">
            {selectedIds.length > 0
              ? `${selectedIds.length} selected`
              : `All ${donors.length} donor(s) in this slot`}
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={donors.length === 0}
              onClick={() => onOpenNotificationPreview('EMAIL', targetIds)}
              className="inline-flex min-h-9 items-center gap-1.5 rounded-lg bg-[#171717] px-3 text-xs font-bold text-white hover:bg-[#C8102E] disabled:opacity-40"
            >
              <Mail className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Send Email</span>
            </button>
            <button
              type="button"
              disabled={donors.length === 0}
              onClick={() => onOpenNotificationPreview('SMS', targetIds)}
              className="inline-flex min-h-9 items-center gap-1.5 rounded-lg border border-[#171717]/15 bg-white px-3 text-xs font-bold text-[#171717] hover:border-[#C8102E] hover:text-[#C8102E] disabled:opacity-40"
            >
              <MessageSquare className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Send SMS</span>
            </button>
          </div>
        </div>

        <div className="flex-1 overflow-y-auto p-4 sm:p-6">
          {loading ? (
            <div className="space-y-3">
              {Array.from({ length: 4 }).map((_, i) => (
                <div key={i} className="h-14 animate-pulse rounded-xl bg-[#FAF9F7]" />
              ))}
            </div>
          ) : error ? (
            <p className="rounded-xl bg-[#C8102E]/8 p-4 text-xs font-semibold text-[#991B1B]">
              {error}
            </p>
          ) : donors.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-[#171717]/15 p-8 text-center text-xs text-[#666666]">
              No donors are currently assigned to this time slot.
            </div>
          ) : (
            <div className="space-y-2.5">
              {donors.map((donor) => {
                const checked = selectedIds.includes(donor.registrationId);
                return (
                  <label
                    key={donor.registrationId}
                    className="flex cursor-pointer items-start gap-3 rounded-xl border border-[#171717]/10 p-3.5 hover:bg-[#FAF9F7]"
                  >
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() => toggleDonor(donor.registrationId)}
                      className="mt-1 h-4 w-4 accent-[#C8102E]"
                    />
                    <div className="min-w-0 flex-1 text-xs">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="font-bold text-[#171717]">{donor.fullName}</span>
                        <span className="font-mono text-[11px] font-semibold text-[#C8102E]">
                          {donor.registrationReference}
                        </span>
                      </div>
                      <p className="mt-0.5 text-[#666666]">
                        {donor.email} · {donor.phone}
                      </p>
                      <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
                        <p className="text-[11px] text-[#666666]">
                          Status: <strong>{donor.registrationStatus}</strong> · Version v
                          {donor.appointmentVersion} · Consent:{' '}
                          <strong>{donor.notificationConsent ? 'Yes' : 'No'}</strong>
                        </p>
                        {donor.registrationStatus !== 'CHECKED_IN' &&
                        donor.registrationStatus !== 'CANCELLED' ? (
                          <button
                            type="button"
                            onClick={(e) => {
                              e.preventDefault();
                              onRequestChangeSlot(donor, slot);
                            }}
                            className="inline-flex min-h-7 items-center gap-1 rounded-lg border border-[#171717]/15 bg-[#FAF9F7] px-2.5 text-[11px] font-bold text-[#171717] transition hover:border-[#C8102E] hover:text-[#C8102E]"
                          >
                            <CalendarClock className="h-3 w-3" aria-hidden="true" />
                            <span>Change Time Slot</span>
                          </button>
                        ) : null}
                      </div>
                    </div>
                  </label>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

