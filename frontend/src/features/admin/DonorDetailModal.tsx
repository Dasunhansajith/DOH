import { useEffect } from 'react';
import {
  AlertCircle,
  AlertTriangle,
  CalendarClock,
  History,
  Loader2,
  Mail,
  MessageSquare,
  QrCode,
  X,
} from 'lucide-react';
import type { AdminDonorDetail } from '@/features/admin/adminApi';
import type { NotificationChannel } from '@/features/admin/slotAndNotificationApi';

interface DonorDetailModalProps {
  open: boolean;
  detail: AdminDonorDetail | null;
  isLoading: boolean;
  errorMessage: string | null;
  onClose: () => void;
  onRequestChangeSlot?: (detail: AdminDonorDetail) => void;
  onRequestSendNotification?: (channel: NotificationChannel, detail: AdminDonorDetail) => void;
}

function formatDateTime(iso: string | null): string {
  if (!iso) return '—';
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return iso;
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(parsed);
}

export function DonorDetailModal({
  open,
  detail,
  isLoading,
  errorMessage,
  onClose,
  onRequestChangeSlot,
  onRequestSendNotification,
}: DonorDetailModalProps) {
  useEffect(() => {
    if (!open) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [open, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Donor details"
    >
      <div className="max-h-[90dvh] w-full max-w-xl overflow-y-auto rounded-3xl border border-[#171717]/10 bg-white shadow-2xl">
        <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 px-5 py-4 sm:px-6">
          <div>
            <p className="text-[11px] font-bold tracking-[0.18em] text-[#C8102E] uppercase">
              Authorized Organizer View
            </p>
            <h2 className="font-display text-lg font-extrabold text-[#171717]">
              Donor Registration Details
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close donor details"
            className="inline-flex h-10 w-10 items-center justify-center rounded-xl text-[#666666] transition hover:bg-[#FAF9F7] hover:text-[#171717]"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <div className="p-6">
          {isLoading ? (
            <div className="flex flex-col items-center gap-3 py-10 text-sm text-[#666666]">
              <Loader2 className="h-6 w-6 animate-spin text-[#C8102E]" aria-hidden="true" />
              <span>Loading donor record...</span>
            </div>
          ) : errorMessage ? (
            <div
              role="alert"
              className="flex items-start gap-2.5 rounded-2xl border border-[#C8102E]/25 bg-[#C8102E]/6 p-4 text-sm text-[#991B1B]"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
              <span>{errorMessage}</span>
            </div>
          ) : detail ? (
            <div className="space-y-5 text-sm">
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[#171717]/8 bg-[#FAF9F7] p-4">
                <div>
                  <p className="font-display text-lg font-extrabold text-[#171717]">
                    {detail.fullName}
                  </p>
                  <p className="font-mono text-xs text-[#666666]">
                    {detail.registrationReference}
                  </p>
                </div>
                <span className="rounded-full bg-[#C8102E]/10 px-3 py-1 text-xs font-bold text-[#C8102E]">
                  {detail.registrationStatus}
                </span>
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="rounded-xl border border-[#171717]/8 p-3.5">
                  <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                    Email
                  </p>
                  <p className="mt-1 font-medium break-all text-[#171717]">{detail.email}</p>
                </div>
                <div className="rounded-xl border border-[#171717]/8 p-3.5">
                  <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                    Phone
                  </p>
                  <p className="mt-1 font-medium text-[#171717]">{detail.phone}</p>
                </div>
                <div className="rounded-xl border border-[#171717]/8 p-3.5">
                  <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                    Date of Birth
                  </p>
                  <p className="mt-1 font-medium text-[#171717]">{detail.dateOfBirth}</p>
                </div>
                <div className="rounded-xl border border-[#171717]/8 p-3.5">
                  <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                    Blood Group
                  </p>
                  <p className="mt-1 font-medium text-[#171717]">
                    {detail.bloodGroup || 'Not Specified'}
                  </p>
                </div>
                <div className="rounded-xl border border-[#171717]/8 p-3.5 sm:col-span-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                        Slot Assignment (v{detail.appointmentVersion})
                      </p>
                      <p className="mt-1 font-medium text-[#171717]">
                        {detail.assignedSlotLabel || detail.slotAssignmentStatus}
                        {detail.eventDate ? ` · ${detail.eventDate}` : ''}
                      </p>
                    </div>
                    {onRequestChangeSlot &&
                    detail.assignedSlotId &&
                    detail.registrationStatus !== 'CHECKED_IN' &&
                    detail.registrationStatus !== 'CANCELLED' &&
                    detail.checkInStatus !== 'CHECKED_IN' ? (
                      <button
                        type="button"
                        onClick={() => onRequestChangeSlot(detail)}
                        className="inline-flex min-h-9 items-center gap-1.5 rounded-xl bg-[#171717] px-3.5 text-xs font-bold text-white transition hover:bg-[#C8102E]"
                      >
                        <CalendarClock className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>Change Time Slot</span>
                      </button>
                    ) : null}
                  </div>
                </div>
                <div className="rounded-xl border border-[#171717]/8 p-3.5">
                  <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                    Registered At
                  </p>
                  <p className="mt-1 font-medium text-[#171717]">
                    {formatDateTime(detail.registeredAt)}
                  </p>
                </div>
              </div>

              {detail.sliitStudent ? (
                <div className="rounded-2xl border border-[#171717]/8 bg-[#FAF9F7] p-4">
                  <p className="text-[11px] font-bold tracking-[0.16em] text-[#666666] uppercase">
                    SLIIT Student Profile
                  </p>
                  <div className="mt-2.5 grid grid-cols-1 gap-2 text-xs sm:grid-cols-2">
                    <p>
                      <span className="font-semibold text-[#666666]">IT Number:</span>{' '}
                      <span className="font-mono font-bold text-[#171717]">
                        {detail.itNumber || '—'}
                      </span>
                    </p>
                    <p>
                      <span className="font-semibold text-[#666666]">Faculty:</span>{' '}
                      <span className="text-[#171717]">{detail.faculty || '—'}</span>
                    </p>
                    <p>
                      <span className="font-semibold text-[#666666]">Year:</span>{' '}
                      <span className="text-[#171717]">{detail.academicYear || '—'}</span>
                    </p>
                    <p>
                      <span className="font-semibold text-[#666666]">Semester:</span>{' '}
                      <span className="text-[#171717]">{detail.semester || '—'}</span>
                    </p>
                  </div>
                </div>
              ) : null}

              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[#171717]/8 p-4">
                <div className="flex items-center gap-2.5">
                  <QrCode className="h-4 w-4 text-[#C8102E]" aria-hidden="true" />
                  <div>
                    <p className="text-xs font-bold text-[#171717]">
                      Ticket: {detail.qrTicketReference || 'Pending Ticket'}
                    </p>
                    <p className="text-[11px] text-[#666666]">
                      Status: {detail.qrTicketStatus || 'NONE'} &middot; Check-in:{' '}
                      {detail.checkInStatus}
                    </p>
                  </div>
                </div>
                <p className="text-[11px] text-[#666666]">
                  Checked in: {formatDateTime(detail.checkedInAt)}
                </p>
              </div>

              {/* Independent Single-Donor Appointment Update Notifications */}
              {onRequestSendNotification &&
              detail.assignedSlotId &&
              detail.registrationStatus === 'CONFIRMED' ? (
                <div className="space-y-3 rounded-2xl border border-[#171717]/10 bg-[#FAF9F7] p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <p className="text-[11px] font-bold tracking-[0.14em] text-[#171717] uppercase">
                        Appointment Notification Actions
                      </p>
                      <p className="text-[11px] text-[#666666]">
                        {detail.appointmentVersion > 1
                          ? 'Appointment updated — send updated Email or SMS independently.'
                          : 'Send Email or SMS appointment confirmation manually.'}
                      </p>
                    </div>
                  </div>
                  {detail.pendingUpdatedNotification ? (
                    <div className="flex items-start gap-2 rounded-xl border border-amber-300 bg-amber-50 p-2.5 text-xs text-amber-900">
                      <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                      <span>
                        Donor was previously notified for an older version and has pending updated
                        appointment details.
                      </span>
                    </div>
                  ) : null}
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={() => onRequestSendNotification('EMAIL', detail)}
                      className="inline-flex min-h-9 flex-1 items-center justify-center gap-1.5 rounded-xl bg-[#171717] px-3.5 text-xs font-bold text-white transition hover:bg-[#C8102E]"
                    >
                      <Mail className="h-3.5 w-3.5" aria-hidden="true" />
                      <span>
                        {detail.appointmentVersion > 1 ? 'Send Updated Email' : 'Send Email'}
                      </span>
                    </button>
                    <button
                      type="button"
                      onClick={() => onRequestSendNotification('SMS', detail)}
                      className="inline-flex min-h-9 flex-1 items-center justify-center gap-1.5 rounded-xl border border-[#171717]/20 bg-white px-3.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E] hover:text-[#C8102E]"
                    >
                      <MessageSquare className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
                      <span>
                        {detail.appointmentVersion > 1 ? 'Send Updated SMS' : 'Send SMS'}
                      </span>
                    </button>
                  </div>
                </div>
              ) : null}

              {/* Manual Slot Reassignment Audit History */}
              {detail.slotChangeHistory && detail.slotChangeHistory.length > 0 ? (
                <div className="rounded-2xl border border-[#171717]/10 p-4">
                  <div className="flex items-center gap-2">
                    <History className="h-4 w-4 text-[#C8102E]" aria-hidden="true" />
                    <p className="text-[11px] font-bold tracking-[0.14em] text-[#171717] uppercase">
                      Time Slot Reassignment History
                    </p>
                  </div>
                  <div className="mt-3 space-y-2">
                    {detail.slotChangeHistory.map((audit) => (
                      <div
                        key={audit.auditId}
                        className="rounded-xl border border-[#171717]/8 bg-[#FAF9F7] p-3 text-xs"
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="font-bold text-[#171717]">
                            {audit.previousSlotLabel || 'Previous'} &rarr;{' '}
                            {audit.newSlotLabel || 'New Slot'}
                          </span>
                          <span className="font-mono text-[10px] font-bold text-[#C8102E]">
                            v{audit.appointmentVersion}
                          </span>
                        </div>
                        {audit.reason ? (
                          <p className="mt-1 text-[#4A4A4A]">Reason: {audit.reason}</p>
                        ) : null}
                        <p className="mt-1 text-[11px] text-[#666666]">
                          By {audit.adminEmail || 'Admin'} · {formatDateTime(audit.changedAt)}
                        </p>
                      </div>
                    ))}
                  </div>
                </div>
              ) : null}
            </div>
          ) : null}
        </div>
      </div>
    </div>
  );
}

