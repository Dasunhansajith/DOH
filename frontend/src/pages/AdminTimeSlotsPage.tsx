import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  Layers3,
  LogOut,
  Mail,
  Menu,
  MessageSquare,
  RefreshCw,
} from 'lucide-react';
import { AdminApiError } from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import { AdminSidebar } from '@/features/admin/AdminSidebar';
import {
  fetchAdminSettingsOverview,
  updateRegistrationSettingsApi,
} from '@/features/admin/settingsApi';
import { usePublicEvent } from '@/features/public/PublicEventContext';
import {
  ChangeTimeSlotModal,
  type ChangeSlotDonorTarget,
} from '@/features/admin/ChangeTimeSlotModal';
import {
  confirmEventSchedule,
  executeBatchAllocation,
  fetchNotificationHistory,
  fetchNotificationProviderStatus,
  fetchSlotAssignedDonors,
  fetchTimeSlotOverview,
  generateTimeSlots,
  previewBatchAllocation,
  previewNotificationDispatch,
  saveSlotConfigDraft,
  sendNotificationDispatch,
  updateSlotCapacity,
  type AdminTimeSlotOverview,
  type AllocationPreview,
  type NotificationChannel,
  type NotificationHistoryItem,
  type NotificationPreviewResponse,
  type NotificationProviderStatus,
  type SaveSlotConfigDraftPayload,
  type SlotAssignedDonor,
  type TimeSlotView,
} from '@/features/admin/slotAndNotificationApi';
import { AllocationPreviewModal } from '@/features/admin/slots/AllocationPreviewModal';
import { NotificationConfirmModal } from '@/features/admin/slots/NotificationConfirmModal';
import { NotificationHistoryPanel } from '@/features/admin/slots/NotificationHistoryPanel';
import { SlotConfigPanel } from '@/features/admin/slots/SlotConfigPanel';
import { SlotDonorsDrawer } from '@/features/admin/slots/SlotDonorsDrawer';
import { TimeSlotGrid } from '@/features/admin/slots/TimeSlotGrid';
import { cn } from '@/utils/cn';

export function AdminTimeSlotsPage() {
  const navigate = useNavigate();
  const { admin, signOut, markUnauthenticated } = useAdminAuth();
  const { refreshEvent: refreshPublicEvent } = usePublicEvent();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [overview, setOverview] = useState<AdminTimeSlotOverview | null>(null);
  const [providerStatus, setProviderStatus] = useState<NotificationProviderStatus | null>(null);
  const [historyItems, setHistoryItems] = useState<NotificationHistoryItem[]>([]);
  const [historyFilter, setHistoryFilter] = useState<NotificationChannel | 'ALL'>('ALL');
  const [loading, setLoading] = useState(true);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [feedbackBanner, setFeedbackBanner] = useState<string | null>(null);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  // Allocation preview modal state
  const [allocationMode, setAllocationMode] = useState<'pending' | 'waitlist' | null>(null);
  const [allocationPreview, setAllocationPreview] = useState<AllocationPreview | null>(null);

  // Slot donors drawer state
  const [drawerSlot, setDrawerSlot] = useState<TimeSlotView | null>(null);
  const [drawerDonors, setDrawerDonors] = useState<SlotAssignedDonor[]>([]);
  const [drawerLoading, setDrawerLoading] = useState(false);
  const [drawerError, setDrawerError] = useState<string | null>(null);

  // Notification preview & confirmation modal state
  const [notifPreview, setNotifPreview] = useState<NotificationPreviewResponse | null>(null);
  const [notifTargetIds, setNotifTargetIds] = useState<string[] | undefined>(undefined);
  const [notifSending, setNotifSending] = useState(false);

  // Manual slot reassignment modal state
  const [changeSlotTarget, setChangeSlotTarget] = useState<ChangeSlotDonorTarget | null>(null);

  const handleApiError = useCallback(
    (err: unknown, fallback: string) => {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        markUnauthenticated();
        navigate('/admin/login', { replace: true });
        return;
      }
      setErrorMessage(err instanceof Error ? err.message : fallback);
    },
    [markUnauthenticated, navigate],
  );

  const loadHistory = useCallback(
    async (filter: NotificationChannel | 'ALL' = historyFilter) => {
      setHistoryLoading(true);
      try {
        const res = await fetchNotificationHistory(filter === 'ALL' ? undefined : filter);
        setHistoryItems(res.items);
      } catch (err) {
        handleApiError(err, 'Failed to load notification history.');
      } finally {
        setHistoryLoading(false);
      }
    },
    [handleApiError, historyFilter],
  );

  const loadAll = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const [ov, providers, hist] = await Promise.all([
        fetchTimeSlotOverview(),
        fetchNotificationProviderStatus(),
        fetchNotificationHistory(historyFilter === 'ALL' ? undefined : historyFilter),
      ]);
      setOverview(ov);
      setProviderStatus(providers);
      setHistoryItems(hist.items);
    } catch (err) {
      handleApiError(err, 'Unable to load Time Slot Management data.');
    } finally {
      setLoading(false);
    }
  }, [handleApiError, historyFilter]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const handleSaveDraft = async (payload: SaveSlotConfigDraftPayload) => {
    setBusyAction('saveDraft');
    setErrorMessage(null);
    setFeedbackBanner(null);
    try {
      const updated = await saveSlotConfigDraft(payload);
      setOverview(updated);
      setFeedbackBanner('Campaign schedule configuration saved.');
      void refreshPublicEvent();
    } catch (err) {
      handleApiError(err, 'Failed to save schedule configuration.');
    } finally {
      setBusyAction(null);
    }
  };

  const handleGenerateSlots = async () => {
    setBusyAction('generate');
    setErrorMessage(null);
    setFeedbackBanner(null);
    try {
      const updated = await generateTimeSlots();
      setOverview(updated);
      setFeedbackBanner(`Time slots ready (${updated.slots.length} windows configured).`);
      void refreshPublicEvent();
    } catch (err) {
      handleApiError(err, 'Failed to generate 30-minute time slots.');
    } finally {
      setBusyAction(null);
    }
  };

  const handleConfirmSchedule = async (openRegistrationToo = false) => {
    setBusyAction('confirm');
    setErrorMessage(null);
    setFeedbackBanner(null);
    try {
      let updated = await confirmEventSchedule();
      if (openRegistrationToo && !updated.registrationOpen) {
        const settings = await fetchAdminSettingsOverview();
        const regResult = await updateRegistrationSettingsApi({
          registrationOpen: true,
          registrationDeadline: settings.registrationSettings.registrationDeadline,
          registrationAnnouncement: settings.registrationSettings.registrationAnnouncement,
        });
        updated = {
          ...updated,
          registrationOpen: regResult.registrationSettings.registrationOpen,
        };
      }
      setOverview(updated);
      setFeedbackBanner(
        updated.registrationOpen
          ? 'Event schedule confirmed and public donor registration is now OPEN with automatic FCFS slot assignment.'
          : 'Event schedule confirmed. You can open public donor registration whenever ready.',
      );
      void refreshPublicEvent();
    } catch (err) {
      handleApiError(err, 'Failed to confirm schedule.');
    } finally {
      setBusyAction(null);
    }
  };

  const handleToggleRegistration = async (open: boolean) => {
    setBusyAction('registration');
    setErrorMessage(null);
    setFeedbackBanner(null);
    try {
      const settings = await fetchAdminSettingsOverview();
      const updatedSettings = await updateRegistrationSettingsApi({
        registrationOpen: open,
        registrationDeadline: settings.registrationSettings.registrationDeadline,
        registrationAnnouncement: settings.registrationSettings.registrationAnnouncement,
      });
      const refreshed = await fetchTimeSlotOverview();
      setOverview(refreshed);
      setFeedbackBanner(
        updatedSettings.registrationSettings.currentlyOpenEffective
          ? 'Public donor registration is now OPEN.'
          : open
            ? 'Registration flag enabled, but the configured registration deadline has already passed.'
            : 'Public donor registration is now CLOSED.',
      );
      void refreshPublicEvent();
    } catch (err) {
      handleApiError(err, 'Failed to update registration availability.');
    } finally {
      setBusyAction(null);
    }
  };

  const handleUpdateCapacity = async (slotId: string, capacity: number) => {
    setBusyAction('capacity');
    setErrorMessage(null);
    setFeedbackBanner(null);
    try {
      const updatedSlot = await updateSlotCapacity(slotId, capacity);
      const refreshed = await fetchTimeSlotOverview();
      setOverview(refreshed);
      setFeedbackBanner(
        `Updated "${updatedSlot.slotLabel}" capacity to ${updatedSlot.capacity} (${updatedSlot.availableSeats} seat(s) available for future registrations).`,
      );
      void refreshPublicEvent();
    } catch (err) {
      handleApiError(err, 'Failed to update slot capacity.');
    } finally {
      setBusyAction(null);
    }
  };

  const handleOpenAllocationPreview = async (mode: 'pending' | 'waitlist') => {
    setBusyAction(`preview-${mode}`);
    setErrorMessage(null);
    try {
      const preview = await previewBatchAllocation(mode);
      setAllocationMode(mode);
      setAllocationPreview(preview);
    } catch (err) {
      handleApiError(err, 'Failed to load batch allocation preview.');
    } finally {
      setBusyAction(null);
    }
  };

  const handleConfirmAllocation = async () => {
    if (!allocationMode) return;
    setBusyAction('execute-alloc');
    setErrorMessage(null);
    try {
      const res = await executeBatchAllocation(allocationMode);
      setAllocationMode(null);
      setAllocationPreview(null);
      await loadAll();
      setFeedbackBanner(res.message);
      void refreshPublicEvent();
    } catch (err) {
      handleApiError(err, 'Batch allocation failed.');
    } finally {
      setBusyAction(null);
    }
  };

  const handleViewSlotDonors = async (slot: TimeSlotView) => {
    setDrawerSlot(slot);
    setDrawerLoading(true);
    setDrawerError(null);
    try {
      const donors = await fetchSlotAssignedDonors(slot.slotId);
      setDrawerDonors(donors);
    } catch (err) {
      setDrawerError(err instanceof Error ? err.message : 'Unable to load donors for this slot.');
    } finally {
      setDrawerLoading(false);
    }
  };

  const handleOpenNotificationPreview = async (
    channel: NotificationChannel,
    donorIds?: string[],
    includeAlreadyNotified = false,
  ) => {
    setBusyAction(`notif-preview-${channel}`);
    setErrorMessage(null);
    try {
      const preview = await previewNotificationDispatch(
        channel,
        donorIds,
        includeAlreadyNotified,
      );
      setNotifTargetIds(donorIds);
      setNotifPreview(preview);
    } catch (err) {
      handleApiError(err, `Unable to preview ${channel} notifications.`);
    } finally {
      setBusyAction(null);
    }
  };

  const handleConfirmSendNotification = async (forceResend: boolean) => {
    if (!notifPreview) return;
    setNotifSending(true);
    setErrorMessage(null);
    try {
      const result = await sendNotificationDispatch(
        notifPreview.channel,
        notifTargetIds,
        forceResend,
      );
      setNotifPreview(null);
      setFeedbackBanner(
        `Queued ${result.queuedCount} ${result.channel} confirmation(s) (${result.skippedCount} skipped).`,
      );
      await loadHistory(historyFilter);
    } catch (err) {
      handleApiError(err, 'Failed to send notifications.');
    } finally {
      setNotifSending(false);
    }
  };

  const handleLogout = async () => {
    setIsLoggingOut(true);
    try {
      await signOut();
      navigate('/admin/login', { replace: true });
    } finally {
      setIsLoggingOut(false);
    }
  };

  return (
    <div className="flex min-h-dvh bg-[#FAF9F7] text-[#171717]">
      <AdminSidebar
        mobileOpen={mobileMenuOpen}
        onCloseMobile={() => setMobileMenuOpen(false)}
      />

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 border-b border-[#171717]/8 bg-white/95 pt-[env(safe-area-inset-top)] backdrop-blur-md">
          <div className="flex items-center justify-between gap-2.5 px-3.5 py-3 sm:gap-4 sm:px-6 sm:py-3.5 lg:px-8">
            <div className="flex min-w-0 flex-1 items-center gap-2.5 sm:gap-3">
              <button
                type="button"
                onClick={() => setMobileMenuOpen(true)}
                aria-label="Open navigation menu"
                className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border border-[#171717]/12 bg-white text-[#171717] transition hover:border-[#C8102E]/40 lg:hidden"
              >
                <Menu className="h-5 w-5" aria-hidden="true" />
              </button>
              <div className="min-w-0">
                <p className="truncate text-[10px] font-bold tracking-[0.16em] text-[#C8102E] uppercase sm:text-[11px] sm:tracking-[0.18em]">
                  Drops of Hope 2027
                </p>
                <h1 className="truncate font-display text-base font-extrabold tracking-tight text-[#171717] sm:text-xl">
                  Time Slots &amp; Notifications
                </h1>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-2 sm:gap-3">
              <button
                type="button"
                onClick={() => void loadAll()}
                disabled={loading}
                aria-label="Refresh time slots"
                className="inline-flex min-h-11 items-center gap-2 rounded-full border border-[#171717]/12 bg-white px-3 py-2 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E] disabled:opacity-60 sm:px-4"
              >
                <RefreshCw className={cn('h-3.5 w-3.5', loading && 'animate-spin')} />
                <span className="hidden sm:inline">Refresh</span>
              </button>

              {admin ? (
                <div className="hidden text-right md:block">
                  <p className="text-xs font-bold text-[#171717]">{admin.fullName}</p>
                  <p className="text-[11px] text-[#666666]">{admin.email}</p>
                </div>
              ) : null}

              <button
                type="button"
                onClick={() => void handleLogout()}
                disabled={isLoggingOut}
                className="inline-flex min-h-11 items-center gap-1.5 rounded-full bg-[#171717] px-3.5 py-2 text-xs font-bold text-white transition hover:bg-[#C8102E] disabled:opacity-60 sm:gap-2 sm:px-4"
              >
                <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{isLoggingOut ? 'Signing Out...' : 'Logout'}</span>
              </button>
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 space-y-6 px-4 py-6 pb-[calc(2rem+env(safe-area-inset-bottom))] sm:px-6 lg:px-8">
          {errorMessage ? (
            <div
              role="alert"
              className="flex items-center justify-between gap-3 rounded-2xl border border-[#C8102E]/25 bg-[#C8102E]/6 px-5 py-4 text-xs font-semibold text-[#991B1B]"
            >
              <div className="flex items-center gap-2.5">
                <AlertCircle className="h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
                <span>{errorMessage}</span>
              </div>
              <button
                type="button"
                onClick={() => void loadAll()}
                className="rounded-full bg-white px-3 py-1 text-xs font-bold text-[#171717]"
              >
                Retry
              </button>
            </div>
          ) : null}

          {feedbackBanner ? (
            <div className="flex items-center justify-between gap-3 rounded-2xl border border-emerald-600/25 bg-emerald-50 px-5 py-3.5 text-xs font-semibold text-emerald-900">
              <div className="flex items-center gap-2">
                <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-700" aria-hidden="true" />
                <span>{feedbackBanner}</span>
              </div>
              <button
                type="button"
                onClick={() => setFeedbackBanner(null)}
                className="text-xs font-bold text-emerald-800 underline"
              >
                Dismiss
              </button>
            </div>
          ) : null}

          {overview ? (
            <>
              {overview.donorsNeedingUpdatedNotification > 0 ? (
                <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-amber-300 bg-amber-50 px-5 py-3.5 text-xs text-amber-900">
                  <div className="flex items-center gap-2">
                    <AlertCircle className="h-4 w-4 shrink-0 text-amber-700" aria-hidden="true" />
                    <span>
                      <strong>{overview.donorsNeedingUpdatedNotification}</strong> previously
                      notified donor(s) have updated appointment details. Use{' '}
                      <strong>Send Email</strong> or <strong>Send SMS</strong> to send updated
                      confirmations when ready.
                    </span>
                  </div>
                </div>
              ) : null}

              {/* Metrics + Separate Manual Action Controls */}
              <section className="grid grid-cols-1 gap-4 lg:grid-cols-12">
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 lg:col-span-7">
                  <div className="rounded-2xl border border-[#171717]/10 bg-white p-4">
                    <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                      Assigned
                    </p>
                    <p className="mt-1 font-display text-2xl font-extrabold text-emerald-700">
                      {overview.assignedDonors}
                    </p>
                  </div>
                  <div className="rounded-2xl border border-[#171717]/10 bg-white p-4">
                    <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                      Pending Slot
                    </p>
                    <p className="mt-1 font-display text-2xl font-extrabold text-[#C8102E]">
                      {overview.pendingDonors}
                    </p>
                  </div>
                  <div className="rounded-2xl border border-[#171717]/10 bg-white p-4">
                    <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                      Waitlisted
                    </p>
                    <p className="mt-1 font-display text-2xl font-extrabold text-amber-700">
                      {overview.waitlistedDonors}
                    </p>
                  </div>
                  <div className="rounded-2xl border border-[#171717]/10 bg-white p-4">
                    <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                      Open Seats
                    </p>
                    <p className="mt-1 font-display text-2xl font-extrabold text-[#171717]">
                      {overview.totalAvailableSeats}
                      <span className="ml-1 text-xs font-semibold text-[#666666]">
                        / {overview.totalCapacity}
                      </span>
                    </p>
                  </div>
                </div>

                {/* Explicit Manual Allocation & Separate Email / SMS Triggers */}
                <div className="flex flex-col justify-between gap-3 rounded-2xl border border-[#171717]/10 bg-white p-4 lg:col-span-5">
                  <div className="grid grid-cols-1 gap-2 min-[380px]:grid-cols-2">
                    <button
                      type="button"
                      disabled={busyAction !== null || overview.pendingDonors === 0}
                      onClick={() => void handleOpenAllocationPreview('pending')}
                      className="inline-flex min-h-11 items-center justify-center gap-1.5 rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E] disabled:opacity-45"
                    >
                      <Layers3 className="h-3.5 w-3.5 shrink-0 text-[#C8102E]" aria-hidden="true" />
                      <span>Assign Pending ({overview.pendingDonors})</span>
                    </button>

                    <button
                      type="button"
                      disabled={busyAction !== null || overview.waitlistedDonors === 0}
                      onClick={() => void handleOpenAllocationPreview('waitlist')}
                      className="inline-flex min-h-11 items-center justify-center gap-1.5 rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E] disabled:opacity-45"
                    >
                      <Layers3 className="h-3.5 w-3.5 shrink-0 text-amber-700" aria-hidden="true" />
                      <span>Assign Waitlist ({overview.waitlistedDonors})</span>
                    </button>
                  </div>

                  <div className="grid grid-cols-1 gap-2 border-t border-[#171717]/8 pt-3 min-[380px]:grid-cols-2">
                    <button
                      type="button"
                      disabled={busyAction !== null}
                      onClick={() => void handleOpenNotificationPreview('EMAIL')}
                      className="inline-flex min-h-10 flex-1 items-center justify-center gap-2 rounded-xl bg-[#171717] px-3 text-xs font-bold text-white transition hover:bg-[#C8102E] disabled:opacity-50"
                    >
                      <Mail className="h-3.5 w-3.5" aria-hidden="true" />
                      <span>Send Email</span>
                      {providerStatus && !providerStatus.emailConfigured ? (
                        <span className="rounded-full bg-white/15 px-1.5 py-0.5 text-[9px]">
                          Off
                        </span>
                      ) : null}
                    </button>

                    <button
                      type="button"
                      disabled={busyAction !== null}
                      onClick={() => void handleOpenNotificationPreview('SMS')}
                      className="inline-flex min-h-10 flex-1 items-center justify-center gap-2 rounded-xl border border-[#171717]/20 bg-white px-3 text-xs font-bold text-[#171717] transition hover:border-[#C8102E] hover:text-[#C8102E] disabled:opacity-50"
                    >
                      <MessageSquare className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
                      <span>Send SMS</span>
                      {providerStatus && !providerStatus.smsConfigured ? (
                        <span className="rounded-full bg-[#FAF9F7] px-1.5 py-0.5 text-[9px] text-[#666666]">
                          Off
                        </span>
                      ) : null}
                    </button>
                  </div>
                </div>
              </section>

              <SlotConfigPanel
                overview={overview}
                busyAction={busyAction}
                onSaveDraft={handleSaveDraft}
                onGenerateSlots={handleGenerateSlots}
                onConfirmSchedule={handleConfirmSchedule}
                onToggleRegistration={handleToggleRegistration}
              />

              <TimeSlotGrid
                slots={overview.slots}
                busyAction={busyAction}
                onUpdateCapacity={handleUpdateCapacity}
                onViewDonors={(slot) => void handleViewSlotDonors(slot)}
              />

              <NotificationHistoryPanel
                items={historyItems}
                loading={historyLoading}
                channelFilter={historyFilter}
                onFilterChange={(next) => {
                  setHistoryFilter(next);
                  void loadHistory(next);
                }}
                onRefresh={() => loadHistory(historyFilter)}
              />
            </>
          ) : (
            <div className="space-y-4">
              {Array.from({ length: 3 }).map((_, idx) => (
                <div key={idx} className="h-32 animate-pulse rounded-2xl bg-white" />
              ))}
            </div>
          )}
        </main>
      </div>

      <AllocationPreviewModal
        preview={allocationPreview}
        mode={allocationMode}
        busy={busyAction === 'execute-alloc'}
        onClose={() => {
          setAllocationMode(null);
          setAllocationPreview(null);
        }}
        onConfirm={handleConfirmAllocation}
      />

      <SlotDonorsDrawer
        slot={drawerSlot}
        donors={drawerDonors}
        loading={drawerLoading}
        error={drawerError}
        onClose={() => setDrawerSlot(null)}
        onOpenNotificationPreview={(channel, donorIds) => {
          void handleOpenNotificationPreview(channel, donorIds);
        }}
        onRequestChangeSlot={(donor, slot) => {
          setChangeSlotTarget({
            registrationId: donor.registrationId,
            registrationReference: donor.registrationReference,
            fullName: donor.fullName,
            currentSlotId: slot.slotId,
            currentSlotLabel: slot.slotLabel,
            eventDate: overview?.eventDate || null,
            previouslyNotified: donor.appointmentVersion > 0,
          });
        }}
      />

      <ChangeTimeSlotModal
        donor={changeSlotTarget}
        onClose={() => setChangeSlotTarget(null)}
        onReassigned={async (result) => {
          setChangeSlotTarget(null);
          setFeedbackBanner(
            `Moved ${result.fullName} (${result.registrationReference}) to "${result.newSlotLabel}" (v${result.appointmentVersion}).`,
          );
          await loadAll();
          if (drawerSlot) {
            const refreshedDonors = await fetchSlotAssignedDonors(drawerSlot.slotId);
            setDrawerDonors(refreshedDonors);
          }
        }}
      />

      <NotificationConfirmModal
        preview={notifPreview}
        sending={notifSending}
        onClose={() => {
          setNotifPreview(null);
          setNotifTargetIds(undefined);
        }}
        onRefreshWithResend={(includeAlreadyNotified) =>
          handleOpenNotificationPreview(
            notifPreview?.channel || 'EMAIL',
            notifTargetIds,
            includeAlreadyNotified,
          )
        }
        onConfirmSend={handleConfirmSendNotification}
      />
    </div>
  );
}

