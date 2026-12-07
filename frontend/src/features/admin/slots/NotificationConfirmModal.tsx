import { useState } from 'react';
import { AlertTriangle, Mail, MessageSquare, Send, X } from 'lucide-react';
import type { NotificationPreviewResponse } from '@/features/admin/slotAndNotificationApi';

interface NotificationConfirmModalProps {
  preview: NotificationPreviewResponse | null;
  sending: boolean;
  onClose: () => void;
  onRefreshWithResend: (includeAlreadyNotified: boolean) => Promise<void>;
  onConfirmSend: (forceResend: boolean) => Promise<void>;
}

export function NotificationConfirmModal({
  preview,
  sending,
  onClose,
  onRefreshWithResend,
  onConfirmSend,
}: NotificationConfirmModalProps) {
  const [forceResend, setForceResend] = useState(false);

  if (!preview) return null;

  const isEmail = preview.channel === 'EMAIL';
  const isConfirmed = preview.scheduleStatus === 'CONFIRMED';

  const handleToggleResend = async (checked: boolean) => {
    setForceResend(checked);
    await onRefreshWithResend(checked);
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
    >
      <div className="flex max-h-[90dvh] w-full max-w-2xl flex-col overflow-hidden rounded-2xl border border-[#171717]/10 bg-white shadow-2xl">
        <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 px-5 py-4 sm:px-6">
          <div className="flex items-center gap-2.5">
            {isEmail ? (
              <Mail className="h-5 w-5 text-[#C8102E]" aria-hidden="true" />
            ) : (
              <MessageSquare className="h-5 w-5 text-[#C8102E]" aria-hidden="true" />
            )}
            <div>
              <h3 className="font-display text-base font-extrabold text-[#171717]">
                Confirm {isEmail ? 'Email' : 'SMS'} Appointment Notification
              </h3>
              <p className="text-[11px] text-[#666666]">
                Provider: <strong>{preview.providerName}</strong> (
                {preview.providerConfigured ? 'Configured' : 'Not Configured'})
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close confirmation modal"
            className="rounded-lg p-1.5 text-[#666666] hover:bg-[#FAF9F7] hover:text-[#171717]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="space-y-4 overflow-y-auto p-6 text-xs">
          {preview.warningMessage ? (
            <div className="flex items-start gap-2.5 rounded-xl border border-amber-300 bg-amber-50 p-3.5 text-amber-900">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{preview.warningMessage}</span>
            </div>
          ) : null}

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div className="rounded-xl bg-emerald-50 p-3.5">
              <p className="text-[10px] font-bold tracking-wider text-emerald-800 uppercase">
                Will Send To
              </p>
              <p className="mt-1 font-display text-xl font-extrabold text-emerald-700">
                {preview.eligibleCount}
              </p>
            </div>
            <div className="rounded-xl bg-[#FAF9F7] p-3.5">
              <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                Excluded / Skipped
              </p>
              <p className="mt-1 font-display text-xl font-extrabold text-[#171717]">
                {preview.excludedCount}
              </p>
            </div>
            <div className="rounded-xl bg-[#FAF9F7] p-3.5">
              <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                Event Details
              </p>
              <p className="mt-1 font-semibold text-[#171717]">
                {preview.eventDate || 'TBA'} · {preview.venue || 'TBA'}
              </p>
            </div>
          </div>

          {Object.keys(preview.exclusionBreakdown).length > 0 ? (
            <div className="rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-3.5">
              <p className="font-bold text-[#171717]">Exclusion Reasons</p>
              <ul className="mt-1.5 flex flex-wrap gap-2">
                {Object.entries(preview.exclusionBreakdown).map(([code, count]) => (
                  <li
                    key={code}
                    className="rounded-full bg-white px-2.5 py-1 text-[11px] font-semibold text-[#4A4A4A] ring-1 ring-[#171717]/10"
                  >
                    {code}: {count}
                  </li>
                ))}
              </ul>
            </div>
          ) : null}

          <label className="flex cursor-pointer items-center gap-2 rounded-xl border border-[#171717]/10 px-3.5 py-2.5 font-semibold text-[#171717]">
            <input
              type="checkbox"
              checked={forceResend}
              onChange={(e) => void handleToggleResend(e.target.checked)}
              className="h-4 w-4 accent-[#C8102E]"
            />
            <span>
              Include donors already notified for the current appointment version (explicit resend)
            </span>
          </label>

          {preview.sampleBody ? (
            <div className="rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-4">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#171717]/8 pb-2">
                <span className="font-bold text-[#171717]">
                  Personalized Sample ({preview.sampleRecipientMasked})
                </span>
                {!isEmail && preview.smsCharacterCount !== null ? (
                  <span className="font-mono text-[11px] font-semibold text-[#666666]">
                    {preview.smsCharacterCount} chars · {preview.smsSegmentCount} SMS segment(s)
                  </span>
                ) : null}
              </div>
              {preview.sampleSubject ? (
                <p className="mt-2 font-bold text-[#171717]">Subject: {preview.sampleSubject}</p>
              ) : null}
              <pre className="mt-2 max-h-48 overflow-y-auto font-sans text-xs leading-relaxed whitespace-pre-wrap text-[#333333]">
                {preview.sampleBody}
              </pre>
            </div>
          ) : null}
        </div>

        <div className="flex flex-col-reverse gap-2 border-t border-[#171717]/8 px-5 py-4 sm:flex-row sm:items-center sm:justify-end sm:gap-2.5 sm:px-6">
          <button
            type="button"
            onClick={onClose}
            className="min-h-10 rounded-xl border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={sending || !isConfirmed || preview.eligibleCount === 0}
            onClick={() => void onConfirmSend(forceResend)}
            className="inline-flex min-h-10 items-center gap-2 rounded-xl bg-[#C8102E] px-5 text-xs font-bold text-white hover:bg-[#a60d26] disabled:cursor-not-allowed disabled:opacity-50"
          >
            <Send className="h-3.5 w-3.5" aria-hidden="true" />
            <span>
              {sending
                ? 'Queueing...'
                : `Confirm & Send ${isEmail ? 'Email' : 'SMS'} (${preview.eligibleCount})`}
            </span>
          </button>
        </div>
      </div>
    </div>
  );
}

