import { useEffect, useState, type FormEvent } from 'react';
import {
  AlertCircle,
  AlertTriangle,
  CheckCircle2,
  Loader2,
  Lock,
  ShieldAlert,
  Trash2,
  X,
} from 'lucide-react';
import {
  AdminApiError,
  AdminDeleteDonorError,
  deleteAdminDonorRegistration,
  type AdminDeleteDonorResult,
  type AdminDonorListItem,
} from '@/features/admin/adminApi';

interface DeleteDonorModalProps {
  donor: AdminDonorListItem | null;
  adminEmail: string | null;
  onClose: () => void;
  onDeleted: (result: AdminDeleteDonorResult) => Promise<void> | void;
  onUnauthorized: () => void;
}

export function DeleteDonorModal({
  donor,
  adminEmail,
  onClose,
  onDeleted,
  onUnauthorized,
}: DeleteDonorModalProps) {
  const [password, setPassword] = useState('');
  const [acknowledged, setAcknowledged] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successResult, setSuccessResult] = useState<AdminDeleteDonorResult | null>(null);

  // Clear password and reset state whenever target donor changes or modal closes.
  useEffect(() => {
    setPassword('');
    setAcknowledged(false);
    setSubmitting(false);
    setErrorMessage(null);
    setSuccessResult(null);
  }, [donor]);

  useEffect(() => {
    if (!donor) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !submitting) {
        setPassword('');
        setAcknowledged(false);
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [donor, submitting, onClose]);

  if (!donor) {
    return null;
  }

  const handleClose = () => {
    if (submitting) return;
    setPassword('');
    setAcknowledged(false);
    setErrorMessage(null);
    onClose();
  };

  const canConfirm = password.trim().length > 0 && acknowledged && !submitting;

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!canConfirm) return;

    const passwordAttempt = password;
    setSubmitting(true);
    setErrorMessage(null);

    try {
      const result = await deleteAdminDonorRegistration(
        donor.registrationId,
        passwordAttempt,
        acknowledged,
      );
      setSuccessResult(result);
      await onDeleted(result);
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        onClose();
        onUnauthorized();
        return;
      }
      if (err instanceof AdminDeleteDonorError) {
        setErrorMessage(err.message);
      } else {
        setErrorMessage(
          err instanceof Error
            ? err.message
            : 'Unable to delete donor registration right now. Please try again.',
        );
      }
    } finally {
      // Never retain the entered admin password after request completion.
      setPassword('');
      setSubmitting(false);
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="delete-donor-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
    >
      <div className="flex max-h-[92dvh] w-full max-w-lg flex-col overflow-hidden rounded-3xl border border-[#171717]/12 bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 px-5 py-4 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-[#C8102E]/10 text-[#C8102E]">
              {successResult ? (
                <CheckCircle2 className="h-5 w-5 text-emerald-700" aria-hidden="true" />
              ) : (
                <ShieldAlert className="h-5 w-5" aria-hidden="true" />
              )}
            </div>
            <div>
              <p className="text-[11px] font-bold tracking-[0.16em] text-[#C8102E] uppercase">
                {successResult ? 'Deletion Completed' : 'Protected Admin Action'}
              </p>
              <h2
                id="delete-donor-modal-title"
                className="font-display text-base font-extrabold text-[#171717]"
              >
                {successResult
                  ? 'Donor Registration Deleted'
                  : 'Confirm Donor Registration Deletion'}
              </h2>
            </div>
          </div>

          <button
            type="button"
            onClick={handleClose}
            disabled={submitting}
            aria-label="Close delete confirmation modal"
            className="inline-flex h-9 w-9 items-center justify-center rounded-xl text-[#666666] transition hover:bg-[#FAF9F7] hover:text-[#171717] disabled:opacity-50"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        {successResult ? (
          <div className="space-y-4 overflow-y-auto p-6 text-sm">
            <div
              role="status"
              className="flex items-start gap-3 rounded-2xl border border-emerald-200 bg-emerald-50 p-4 text-emerald-950"
            >
              <CheckCircle2
                className="mt-0.5 h-5 w-5 shrink-0 text-emerald-700"
                aria-hidden="true"
              />
              <div className="space-y-1">
                <p className="font-bold">
                  {successResult.donorName} ({successResult.registrationReference}) removed
                </p>
                <p className="text-xs leading-relaxed text-emerald-900">{successResult.message}</p>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-2.5 rounded-2xl border border-[#171717]/8 bg-[#FAF9F7] p-4 text-xs sm:grid-cols-2">
              <div>
                <p className="font-bold tracking-wider text-[#666666] uppercase">QR Ticket</p>
                <p className="mt-0.5 font-semibold text-[#171717]">
                  {successResult.ticketInvalidated
                    ? `${successResult.invalidatedTicketReference || 'Ticket'} Revoked`
                    : 'No Active Ticket'}
                </p>
              </div>
              <div>
                <p className="font-bold tracking-wider text-[#666666] uppercase">Time Slot Seat</p>
                <p className="mt-0.5 font-semibold text-[#171717]">
                  {successResult.slotSeatReleased
                    ? `Released (${successResult.releasedSlotLabel || 'Assigned Slot'})`
                    : 'None Assigned'}
                </p>
              </div>
              <div>
                <p className="font-bold tracking-wider text-[#666666] uppercase">Notifications</p>
                <p className="mt-0.5 font-semibold text-[#171717]">
                  {successResult.cancelledNotificationsCount} pending job(s) cancelled
                </p>
              </div>
              <div>
                <p className="font-bold tracking-wider text-[#666666] uppercase">Audit Trail</p>
                <p className="mt-0.5 font-mono text-[11px] font-semibold text-[#171717]">
                  {successResult.auditId.slice(0, 8).toUpperCase()}
                </p>
              </div>
            </div>

            <div className="flex justify-end pt-1">
              <button
                type="button"
                onClick={handleClose}
                className="inline-flex min-h-11 items-center justify-center rounded-full bg-[#171717] px-6 text-xs font-bold text-white transition hover:bg-[#C8102E]"
              >
                Done
              </button>
            </div>
          </div>
        ) : (
          <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4 overflow-y-auto p-6">
            {/* Selected Donor Identity */}
            <div className="rounded-2xl border border-[#171717]/10 bg-[#FAF9F7] p-4">
              <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                Selected Registration
              </p>
              <div className="mt-1.5 flex flex-wrap items-center justify-between gap-2">
                <p className="font-display text-base font-extrabold text-[#171717]">
                  {donor.donorName}
                </p>
                <span className="rounded-full bg-white px-3 py-1 font-mono text-xs font-bold text-[#171717] ring-1 ring-[#171717]/10">
                  {donor.registrationReference}
                </span>
              </div>
              <p className="mt-1.5 text-xs text-[#666666]">
                Status: <strong className="text-[#171717]">{donor.registrationStatus}</strong>
                {donor.assignedSlotLabel ? (
                  <>
                    {' '}
                    &middot; Slot:{' '}
                    <strong className="text-[#171717]">{donor.assignedSlotLabel}</strong>
                  </>
                ) : null}
              </p>
            </div>

            {/* Consequence Notice */}
            <div className="flex items-start gap-2.5 rounded-2xl border border-[#C8102E]/25 bg-[#C8102E]/6 p-4 text-xs leading-relaxed text-[#7F1D1D]">
              <AlertTriangle
                className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]"
                aria-hidden="true"
              />
              <div className="space-y-1">
                <p className="font-bold text-[#991B1B]">
                  Deleting this registration invalidates the donor&apos;s QR ticket and removes the
                  registration from active operations.
                </p>
                <ul className="list-disc space-y-0.5 pl-4 text-[#7F1D1D]">
                  <li>
                    The donor&apos;s QR pass is immediately revoked and blocked from future check-in
                    or verification.
                  </li>
                  <li>
                    The record is hidden from donor lists, dashboard totals, and Excel/Google Sheets
                    exports while preserving audit logs.
                  </li>
                  <li>
                    Any allocated time slot seat is released immediately and pending notifications
                    are cancelled.
                  </li>
                </ul>
              </div>
            </div>

            {errorMessage ? (
              <div
                role="alert"
                className="flex items-start gap-2.5 rounded-xl border border-[#C8102E]/30 bg-[#C8102E]/10 px-4 py-3 text-xs font-semibold text-[#991B1B]"
              >
                <AlertCircle
                  className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]"
                  aria-hidden="true"
                />
                <span>{errorMessage}</span>
              </div>
            ) : null}

            {/* Current Admin Password Re-authentication */}
            <div className="space-y-1.5">
              <label
                htmlFor="delete-donor-admin-password"
                className="flex items-center justify-between text-xs font-bold text-[#171717]"
              >
                <span className="inline-flex items-center gap-1.5">
                  <Lock className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
                  Enter your admin login password
                </span>
                {adminEmail ? (
                  <span className="font-mono text-[11px] font-medium text-[#666666]">
                    {adminEmail}
                  </span>
                ) : null}
              </label>
              <input
                id="delete-donor-admin-password"
                name="adminDeletePassword"
                type="password"
                autoComplete="current-password"
                required
                disabled={submitting}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Confirm with your admin password"
                className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 py-2.5 text-base text-[#171717] placeholder:text-[#888888] focus:border-[#C8102E] focus:bg-white focus:outline-none disabled:opacity-60 sm:text-sm"
              />
            </div>

            {/* Explicit Acknowledgement Checkbox */}
            <label className="flex cursor-pointer items-start gap-2.5 rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-3 text-xs text-[#333333] select-none">
              <input
                type="checkbox"
                checked={acknowledged}
                disabled={submitting}
                onChange={(e) => setAcknowledged(e.target.checked)}
                className="mt-0.5 h-4 w-4 shrink-0 rounded border-[#171717]/25 accent-[#C8102E]"
              />
              <span className="leading-relaxed">
                I acknowledge that this action invalidates the donor&apos;s QR ticket and removes{' '}
                <strong className="text-[#171717]">{donor.registrationReference}</strong> from
                active campaign records.
              </span>
            </label>

            {/* Modal Footer */}
            <div className="flex flex-col-reverse gap-2.5 border-t border-[#171717]/8 pt-4 sm:flex-row sm:justify-end">
              <button
                type="button"
                onClick={handleClose}
                disabled={submitting}
                className="inline-flex min-h-11 items-center justify-center rounded-full border border-[#171717]/15 bg-white px-5 text-xs font-bold text-[#171717] transition hover:border-[#171717]/35 disabled:opacity-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={!canConfirm}
                className="inline-flex min-h-11 items-center justify-center gap-2 rounded-full bg-[#C8102E] px-5 text-xs font-bold text-white shadow-sm transition hover:bg-[#A50D26] disabled:cursor-not-allowed disabled:bg-[#C8102E]/40"
              >
                {submitting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    <span>Deleting...</span>
                  </>
                ) : (
                  <>
                    <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Confirm Delete</span>
                  </>
                )}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
