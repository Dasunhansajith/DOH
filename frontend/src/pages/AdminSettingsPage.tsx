import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  AlertTriangle,
  Bell,
  CalendarClock,
  CheckCircle2,
  Database,
  Download,
  ExternalLink,
  History,
  KeyRound,
  Loader2,
  Lock,
  LogOut,
  Mail,
  Menu,
  MessageSquare,
  RefreshCw,
  Save,
  Settings,
  ShieldCheck,
  UserPlus,
  Users,
  X,
} from 'lucide-react';
import { AdminApiError, downloadDonorsExcel } from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import { AdminSidebar } from '@/features/admin/AdminSidebar';
import {
  AdminSettingsApiError,
  changeAdminPasswordApi,
  createStaffAccountApi,
  fetchAdminSettingsOverview,
  updateEventSettingsApi,
  updateRegistrationSettingsApi,
  updateStaffAccountApi,
  type AdminSettingsOverview,
  type ChannelJobMetrics,
  type StaffAccountView,
} from '@/features/admin/settingsApi';
import { usePublicEvent } from '@/features/public/PublicEventContext';
import { cn } from '@/utils/cn';

type SettingsTab =
  | 'event'
  | 'registration'
  | 'notifications'
  | 'security'
  | 'staff'
  | 'audit';

const TABS: Array<{ id: SettingsTab; label: string; icon: typeof Settings }> = [
  { id: 'event', label: 'Event Settings', icon: CalendarClock },
  { id: 'registration', label: 'Registration', icon: Users },
  { id: 'notifications', label: 'Notifications', icon: Bell },
  { id: 'security', label: 'Admin Security', icon: KeyRound },
  { id: 'staff', label: 'Staff Access', icon: ShieldCheck },
  { id: 'audit', label: 'Data & Audit', icon: Database },
];

function formatDateTime(iso: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(d);
}

function isoToLocalDateTimeInput(iso: string | null): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function localDateTimeInputToIso(raw: string): string | null {
  if (!raw.trim()) return null;
  const parsed = new Date(raw);
  if (Number.isNaN(parsed.getTime())) return null;
  return parsed.toISOString();
}

function MetricsRow({ label, metrics }: { label: string; metrics: ChannelJobMetrics }) {
  const cols = [
    { key: 'Queued', val: metrics.queued },
    { key: 'Pending', val: metrics.pending },
    { key: 'Processing', val: metrics.processing },
    { key: 'Sent', val: metrics.sent },
    { key: 'Delivered', val: metrics.delivered },
    { key: 'Failed', val: metrics.failed },
    { key: 'Disabled', val: metrics.deliveryDisabled },
    { key: 'Cancelled', val: metrics.cancelled },
  ];
  return (
    <div className="rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-4">
      <p className="text-xs font-bold tracking-wider text-[#171717] uppercase">{label}</p>
      <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4 lg:grid-cols-8">
        {cols.map((c) => (
          <div key={c.key} className="rounded-lg border border-[#171717]/8 bg-white px-2.5 py-2">
            <p className="text-[10px] font-bold tracking-wide text-[#666666] uppercase">{c.key}</p>
            <p className="mt-0.5 font-display text-base font-extrabold text-[#171717] tabular-nums">
              {c.val}
            </p>
          </div>
        ))}
      </div>
    </div>
  );
}

export function AdminSettingsPage() {
  const navigate = useNavigate();
  const { admin, signOut, markUnauthenticated, refreshSession } = useAdminAuth();
  const { event: publicEvent, refreshEvent: refreshPublicEvent } = usePublicEvent();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);
  const [activeTab, setActiveTab] = useState<SettingsTab>('event');

  const [overview, setOverview] = useState<AdminSettingsOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; message: string } | null>(
    null,
  );

  // Section 1: Event Settings form state
  const [eventName, setEventName] = useState('');
  const [eventDate, setEventDate] = useState('');
  const [startTime, setStartTime] = useState('');
  const [endTime, setEndTime] = useState('');
  const [venue, setVenue] = useState('');
  const [venueAddress, setVenueAddress] = useState('');
  const [timeZone, setTimeZone] = useState('Asia/Colombo');
  const [publicContactEmail, setPublicContactEmail] = useState('');
  const [publicContactPhone, setPublicContactPhone] = useState('');
  const [notes, setNotes] = useState('');
  const [savingEvent, setSavingEvent] = useState(false);
  const [eventConfirmOpen, setEventConfirmOpen] = useState(false);

  // Section 2: Registration Settings form state
  const [regOpen, setRegOpen] = useState(false);
  const [regDeadlineLocal, setRegDeadlineLocal] = useState('');
  const [regAnnouncement, setRegAnnouncement] = useState('');
  const [savingReg, setSavingReg] = useState(false);

  // Section 4: Admin Security (change password)
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [changingPassword, setChangingPassword] = useState(false);

  // Section 5: Staff Access
  const [staffEmail, setStaffEmail] = useState('');
  const [staffName, setStaffName] = useState('');
  const [staffRole, setStaffRole] = useState<'LEAD_ADMIN' | 'CHECK_IN_STAFF'>('CHECK_IN_STAFF');
  const [staffTempPassword, setStaffTempPassword] = useState('');
  const [creatingStaff, setCreatingStaff] = useState(false);
  const [updatingStaffId, setUpdatingStaffId] = useState<string | null>(null);

  // Section 6: Data export button state
  const [downloadingExcel, setDownloadingExcel] = useState(false);

  const handleUnauthorized = useCallback(() => {
    markUnauthenticated();
    navigate('/admin/login', { replace: true });
  }, [markUnauthenticated, navigate]);

  const syncFormsFromOverview = useCallback((data: AdminSettingsOverview) => {
    const e = data.eventSettings;
    setEventName(e.eventName || 'Drops of Hope 2027');
    setEventDate(e.eventDate || '');
    setStartTime(e.startTime ? e.startTime.slice(0, 5) : '');
    setEndTime(e.endTime ? e.endTime.slice(0, 5) : '');
    setVenue(e.venue || '');
    setVenueAddress(e.venueAddress || '');
    setTimeZone(e.timeZone || 'Asia/Colombo');
    setPublicContactEmail(e.publicContactEmail || '');
    setPublicContactPhone(e.publicContactPhone || '');
    setNotes(e.notes || '');

    const r = data.registrationSettings;
    setRegOpen(r.registrationOpen);
    setRegDeadlineLocal(isoToLocalDateTimeInput(r.registrationDeadline));
    setRegAnnouncement(r.registrationAnnouncement || '');
  }, []);

  const loadSettings = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const data = await fetchAdminSettingsOverview();
      setOverview(data);
      syncFormsFromOverview(data);
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setLoadError(err instanceof Error ? err.message : 'Unable to load admin settings.');
    } finally {
      setLoading(false);
    }
  }, [handleUnauthorized, syncFormsFromOverview]);

  useEffect(() => {
    void loadSettings();
  }, [loadSettings]);

  const handleLogout = async () => {
    setIsLoggingOut(true);
    try {
      await signOut();
      navigate('/admin/login', { replace: true });
    } finally {
      setIsLoggingOut(false);
    }
  };

  const executeSaveEventSettings = async () => {
    setSavingEvent(true);
    setFeedback(null);
    try {
      const updated = await updateEventSettingsApi({
        eventName: eventName.trim(),
        eventDate: eventDate.trim() || null,
        startTime: startTime.trim() || null,
        endTime: endTime.trim() || null,
        venue: venue.trim() || null,
        venueAddress: venueAddress.trim() || null,
        timeZone: timeZone.trim() || 'Asia/Colombo',
        publicContactEmail: publicContactEmail.trim() || null,
        publicContactPhone: publicContactPhone.trim() || null,
        notes: notes.trim() || null,
      });
      setOverview(updated);
      syncFormsFromOverview(updated);
      setEventConfirmOpen(false);
      setFeedback({
        kind: 'success',
        message: 'Event settings saved and synchronized with Time Slots and public campaign pages.',
      });
      void refreshPublicEvent();
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setEventConfirmOpen(false);
      setFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Unable to update event settings.',
      });
    } finally {
      setSavingEvent(false);
    }
  };

  const handleEventFormSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!overview) return;

    const prev = overview.eventSettings;
    const impactsAssignedDonors =
      prev.assignedDonorsCount > 0 &&
      (eventDate !== (prev.eventDate || '') ||
        venue.trim() !== (prev.venue || '') ||
        venueAddress.trim() !== (prev.venueAddress || ''));

    if (impactsAssignedDonors) {
      setEventConfirmOpen(true);
      return;
    }

    await executeSaveEventSettings();
  };

  const handleRegistrationSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setSavingReg(true);
    setFeedback(null);
    try {
      const updated = await updateRegistrationSettingsApi({
        registrationOpen: regOpen,
        registrationDeadline: localDateTimeInputToIso(regDeadlineLocal),
        registrationAnnouncement: regAnnouncement.trim() || null,
      });
      setOverview(updated);
      syncFormsFromOverview(updated);
      setFeedback({
        kind: 'success',
        message: `Registration settings saved. Public intake is currently ${updated.registrationSettings.currentlyOpenEffective ? 'OPEN' : 'CLOSED'}.`,
      });
      void refreshPublicEvent();
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Failed to update registration settings.',
      });
    } finally {
      setSavingReg(false);
    }
  };

  const handleChangePassword = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setFeedback(null);
    if (newPassword !== confirmPassword) {
      setFeedback({ kind: 'error', message: 'New password and confirmation do not match.' });
      return;
    }

    setChangingPassword(true);
    try {
      await changeAdminPasswordApi({
        currentPassword,
        newPassword,
        confirmPassword,
      });
      setFeedback({
        kind: 'success',
        message: 'Your administrator password has been updated securely.',
      });
      await loadSettings();
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setFeedback({
        kind: 'error',
        message:
          err instanceof AdminSettingsApiError
            ? err.message
            : 'Unable to update password. Please verify your current password.',
      });
    } finally {
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setChangingPassword(false);
    }
  };

  const handleCreateStaff = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setCreatingStaff(true);
    setFeedback(null);
    try {
      const created = await createStaffAccountApi({
        email: staffEmail.trim(),
        fullName: staffName.trim(),
        role: staffRole,
        temporaryPassword: staffTempPassword,
        active: true,
      });
      setStaffEmail('');
      setStaffName('');
      setStaffRole('CHECK_IN_STAFF');
      setFeedback({
        kind: 'success',
        message: `Created ${created.accessLevel} account for ${created.email}.`,
      });
      await loadSettings();
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Unable to create staff account.',
      });
    } finally {
      setStaffTempPassword('');
      setCreatingStaff(false);
    }
  };

  const handleToggleStaffActive = async (staff: StaffAccountView) => {
    setUpdatingStaffId(staff.id);
    setFeedback(null);
    try {
      const updated = await updateStaffAccountApi(staff.id, { active: !staff.active });
      setFeedback({
        kind: 'success',
        message: `${updated.email} is now ${updated.active ? 'active' : 'disabled'}.`,
      });
      await loadSettings();
      if (staff.id === admin?.id) {
        await refreshSession();
      }
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Unable to update staff status.',
      });
    } finally {
      setUpdatingStaffId(null);
    }
  };

  const handleChangeStaffRole = async (
    staff: StaffAccountView,
    role: 'LEAD_ADMIN' | 'CHECK_IN_STAFF',
  ) => {
    setUpdatingStaffId(staff.id);
    setFeedback(null);
    try {
      const updated = await updateStaffAccountApi(staff.id, { role });
      setFeedback({
        kind: 'success',
        message: `Updated ${updated.email} access role to ${updated.accessLevel}.`,
      });
      await loadSettings();
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Unable to update staff role.',
      });
    } finally {
      setUpdatingStaffId(null);
    }
  };

  const handleExcelDownload = async () => {
    setDownloadingExcel(true);
    setFeedback(null);
    try {
      await downloadDonorsExcel({});
      setFeedback({
        kind: 'success',
        message: 'Generated and downloaded Excel workbook for active donor records.',
      });
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Unable to download Excel workbook.',
      });
    } finally {
      setDownloadingExcel(false);
    }
  };

  return (
    <div className="flex min-h-dvh bg-[#FAF9F7] text-[#171717]">
      <AdminSidebar
        mobileOpen={mobileMenuOpen}
        onCloseMobile={() => setMobileMenuOpen(false)}
      />

      <div className="flex min-w-0 flex-1 flex-col">
        {/* Top Bar */}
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
                  Campaign Settings
                </h1>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-2 sm:gap-3">
              {admin ? (
                <div className="hidden text-right md:block">
                  <p className="text-xs font-bold text-[#171717]">{admin.fullName}</p>
                  <p className="text-[11px] text-[#666666]">{admin.email}</p>
                </div>
              ) : null}

              <button
                type="button"
                onClick={() => void loadSettings()}
                disabled={loading}
                aria-label="Refresh settings"
                className="inline-flex min-h-11 items-center gap-2 rounded-full border border-[#171717]/12 bg-white px-3 text-xs font-semibold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E] disabled:opacity-50 sm:px-3.5"
              >
                <RefreshCw
                  className={cn('h-3.5 w-3.5', loading && 'animate-spin')}
                  aria-hidden="true"
                />
                <span className="hidden sm:inline">Refresh</span>
              </button>

              <button
                type="button"
                onClick={handleLogout}
                disabled={isLoggingOut}
                className="inline-flex min-h-11 items-center gap-1.5 rounded-full bg-[#171717] px-3.5 py-2 text-xs font-bold text-white transition hover:bg-[#C8102E] disabled:opacity-60 sm:gap-2 sm:px-4"
              >
                <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{isLoggingOut ? 'Signing Out...' : 'Logout'}</span>
              </button>
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 space-y-6 px-4 py-6 pb-[calc(2rem+env(safe-area-inset-bottom))] sm:px-6 lg:px-8 lg:py-8">
          {/* Feedback Banner */}
          {feedback ? (
            <div
              role={feedback.kind === 'error' ? 'alert' : 'status'}
              className={cn(
                'flex items-start justify-between gap-3 rounded-2xl border px-5 py-3.5 text-xs leading-relaxed sm:text-sm',
                feedback.kind === 'success'
                  ? 'border-emerald-200 bg-emerald-50 text-emerald-950'
                  : 'border-[#C8102E]/25 bg-[#C8102E]/6 text-[#991B1B]',
              )}
            >
              <div className="flex items-start gap-2.5">
                {feedback.kind === 'success' ? (
                  <CheckCircle2
                    className="mt-0.5 h-4 w-4 shrink-0 text-emerald-700"
                    aria-hidden="true"
                  />
                ) : (
                  <AlertCircle
                    className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]"
                    aria-hidden="true"
                  />
                )}
                <span>{feedback.message}</span>
              </div>
              <button
                type="button"
                onClick={() => setFeedback(null)}
                aria-label="Dismiss notification"
                className="text-current/70 hover:text-current"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
          ) : null}

          {/* Section Navigation Pills */}
          <nav
            aria-label="Settings sections"
            className="flex gap-1.5 overflow-x-auto rounded-2xl border border-[#171717]/10 bg-white p-2 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] sm:flex-wrap sm:gap-2"
          >
            {TABS.map((tab) => {
              const Icon = tab.icon;
              const selected = activeTab === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => setActiveTab(tab.id)}
                  className={cn(
                    'inline-flex min-h-10 shrink-0 items-center gap-2 rounded-xl px-3.5 py-2 text-xs font-bold whitespace-nowrap transition sm:px-4',
                    selected
                      ? 'bg-[#C8102E] text-white shadow-xs'
                      : 'text-[#555555] hover:bg-[#FAF9F7] hover:text-[#171717]',
                  )}
                >
                  <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>{tab.label}</span>
                </button>
              );
            })}
          </nav>

          {loading && !overview ? (
            <div className="flex items-center justify-center gap-3 rounded-2xl border border-[#171717]/10 bg-white p-14 text-sm text-[#666666]">
              <Loader2 className="h-5 w-5 animate-spin text-[#C8102E]" aria-hidden="true" />
              <span>Loading campaign configuration...</span>
            </div>
          ) : loadError && !overview ? (
            <div
              role="alert"
              className="flex flex-col items-center gap-3 rounded-2xl border border-[#C8102E]/25 bg-white p-10 text-center"
            >
              <AlertCircle className="h-6 w-6 text-[#C8102E]" aria-hidden="true" />
              <p className="text-sm text-[#444444]">{loadError}</p>
              <button
                type="button"
                onClick={() => void loadSettings()}
                className="rounded-full border border-[#171717]/15 px-4 py-2 text-xs font-bold text-[#171717]"
              >
                Retry
              </button>
            </div>
          ) : overview ? (
            <>
              {/* 1. EVENT SETTINGS */}
              {activeTab === 'event' ? (
                <section className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                  <div className="flex flex-wrap items-start justify-between gap-4 border-b border-[#171717]/8 pb-5">
                    <div>
                      <div className="flex flex-wrap items-center gap-2.5">
                        <h2 className="font-display text-lg font-extrabold text-[#171717]">
                          Event Settings &amp; Public Sync
                        </h2>
                        <span
                          className={cn(
                            'rounded-full px-3 py-0.5 text-[11px] font-bold uppercase',
                            overview.eventSettings.scheduleStatus === 'CONFIRMED'
                              ? 'bg-emerald-50 text-emerald-700 ring-1 ring-emerald-600/20'
                              : 'bg-amber-50 text-amber-800 ring-1 ring-amber-600/20',
                          )}
                        >
                          {overview.eventSettings.scheduleStatus}
                        </span>
                      </div>
                      <p className="mt-1 text-xs text-[#666666]">
                        Uses the single Drops of Hope {overview.eventSettings.editionYear} record
                        shared with Time Slots. Updates appear immediately on the public site.
                      </p>
                    </div>
                    <Link
                      to="/admin/slots"
                      className="inline-flex min-h-10 items-center gap-1.5 rounded-full border border-[#171717]/15 bg-[#FAF9F7] px-4 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
                    >
                      <CalendarClock className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
                      <span>Manage Time Slots &amp; Capacities</span>
                    </Link>
                  </div>

                  <form onSubmit={(e) => void handleEventFormSubmit(e)} className="mt-6 space-y-5">
                    <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                      <div>
                        <label
                          htmlFor="settings-event-name"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Event Name
                        </label>
                        <input
                          id="settings-event-name"
                          type="text"
                          required
                          maxLength={150}
                          value={eventName}
                          onChange={(e) => setEventName(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-event-date"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Event Date
                        </label>
                        <input
                          id="settings-event-date"
                          type="date"
                          value={eventDate}
                          onChange={(e) => setEventDate(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-start-time"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Start Time
                        </label>
                        <input
                          id="settings-start-time"
                          type="time"
                          disabled={overview.eventSettings.operatingHoursLocked}
                          value={startTime}
                          onChange={(e) => setStartTime(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-end-time"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          End Time
                        </label>
                        <input
                          id="settings-end-time"
                          type="time"
                          disabled={overview.eventSettings.operatingHoursLocked}
                          value={endTime}
                          onChange={(e) => setEndTime(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-venue"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Venue Name
                        </label>
                        <input
                          id="settings-venue"
                          type="text"
                          maxLength={255}
                          placeholder="e.g. SLIIT Main Auditorium"
                          value={venue}
                          onChange={(e) => setVenue(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-venue-address"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Venue Address
                        </label>
                        <input
                          id="settings-venue-address"
                          type="text"
                          maxLength={500}
                          placeholder="e.g. New Kandy Road, Malabe"
                          value={venueAddress}
                          onChange={(e) => setVenueAddress(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-contact-email"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Public Contact Email
                        </label>
                        <input
                          id="settings-contact-email"
                          type="email"
                          maxLength={254}
                          placeholder="fcsc@sliit.lk"
                          value={publicContactEmail}
                          onChange={(e) => setPublicContactEmail(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-contact-phone"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Public Contact Phone
                        </label>
                        <input
                          id="settings-contact-phone"
                          type="text"
                          maxLength={40}
                          placeholder="+94 11 754 4801"
                          value={publicContactPhone}
                          onChange={(e) => setPublicContactPhone(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="settings-timezone"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Event Time Zone
                        </label>
                        <input
                          id="settings-timezone"
                          type="text"
                          disabled={overview.eventSettings.operatingHoursLocked}
                          value={timeZone}
                          onChange={(e) => setTimeZone(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 font-mono text-xs text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
                        />
                      </div>
                    </div>

                    {overview.eventSettings.operatingHoursLocked ? (
                      <div className="flex items-start gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-950">
                        <Lock className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" aria-hidden="true" />
                        <span>
                          Start time, end time, and time zone are locked because{' '}
                          <strong>{overview.eventSettings.assignedDonorsCount}</strong> donor(s)
                          already hold slot assignments. Event date, venue, and public contact info
                          can still be updated safely without displacing assigned donors.
                        </span>
                      </div>
                    ) : null}

                    <div>
                      <label
                        htmlFor="settings-notes"
                        className="block text-xs font-bold text-[#171717]"
                      >
                        Organizer Notes
                      </label>
                      <textarea
                        id="settings-notes"
                        rows={3}
                        maxLength={2000}
                        value={notes}
                        onChange={(e) => setNotes(e.target.value)}
                        className="mt-1.5 block w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] p-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                      />
                    </div>

                    <div className="flex flex-wrap items-center justify-end gap-3 border-t border-[#171717]/8 pt-4">
                      <button
                        type="button"
                        disabled={savingEvent}
                        onClick={() => syncFormsFromOverview(overview)}
                        className="inline-flex min-h-11 items-center rounded-full border border-[#171717]/15 bg-white px-5 text-xs font-bold text-[#171717] transition hover:border-[#171717]/35 disabled:opacity-50"
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        disabled={savingEvent}
                        className="inline-flex min-h-11 items-center gap-2 rounded-full bg-[#C8102E] px-6 text-xs font-bold text-white shadow-sm transition hover:bg-[#A50D26] disabled:opacity-60"
                      >
                        {savingEvent ? (
                          <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                        ) : (
                          <Save className="h-4 w-4" aria-hidden="true" />
                        )}
                        <span>{savingEvent ? 'Saving...' : 'Save Event Settings'}</span>
                      </button>
                    </div>
                  </form>
                </section>
              ) : null}

              {/* 2. REGISTRATION SETTINGS */}
              {activeTab === 'registration' ? (
                <section className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                  <div className="flex flex-wrap items-start justify-between gap-4 border-b border-[#171717]/8 pb-5">
                    <div>
                      <h2 className="font-display text-lg font-extrabold text-[#171717]">
                        Donor Registration Availability
                      </h2>
                      <p className="mt-1 text-xs text-[#666666]">
                        Enforced on both the public registration page and backend API. Automatic
                        First-Come First-Served (FCFS) slot allocation remains enabled.
                      </p>
                    </div>
                    <span
                      className={cn(
                        'rounded-full px-3.5 py-1 text-xs font-bold uppercase',
                        overview.registrationSettings.currentlyOpenEffective
                          ? 'bg-emerald-50 text-emerald-700 ring-1 ring-emerald-600/20'
                          : 'bg-[#C8102E]/10 text-[#C8102E]',
                      )}
                    >
                      Effective Status:{' '}
                      {overview.registrationSettings.currentlyOpenEffective ? 'OPEN' : 'CLOSED'}
                    </span>
                  </div>

                  <form
                    onSubmit={(e) => void handleRegistrationSubmit(e)}
                    className="mt-6 space-y-5"
                  >
                    <div className="flex flex-col justify-between gap-4 rounded-2xl border border-[#171717]/10 bg-[#FAF9F7] p-5 sm:flex-row sm:items-center">
                      <div>
                        <p className="text-sm font-bold text-[#171717]">
                          Public Donor Registration Intake
                        </p>
                        <p className="mt-0.5 text-xs text-[#666666]">
                          When closed, visitors see the closure banner and registration submissions
                          are rejected by the API.
                        </p>
                      </div>
                      <label className="inline-flex cursor-pointer items-center gap-3 self-start sm:self-center">
                        <input
                          type="checkbox"
                          checked={regOpen}
                          onChange={(e) => setRegOpen(e.target.checked)}
                          className="h-5 w-5 rounded border-[#171717]/25 accent-[#C8102E]"
                        />
                        <span className="text-xs font-bold text-[#171717]">
                          {regOpen ? 'Open for Submissions' : 'Closed'}
                        </span>
                      </label>
                    </div>

                    <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                      <div>
                        <label
                          htmlFor="reg-deadline"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Registration Deadline (Optional)
                        </label>
                        <div className="mt-1.5 flex items-center gap-2">
                          <input
                            id="reg-deadline"
                            type="datetime-local"
                            value={regDeadlineLocal}
                            onChange={(e) => setRegDeadlineLocal(e.target.value)}
                            className="block min-h-11 flex-1 rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                          />
                          {regDeadlineLocal ? (
                            <button
                              type="button"
                              onClick={() => setRegDeadlineLocal('')}
                              className="min-h-11 rounded-xl border border-[#171717]/15 px-3 text-xs font-semibold text-[#666666] hover:text-[#171717]"
                            >
                              Clear
                            </button>
                          ) : null}
                        </div>
                        <p className="mt-1 text-[11px] text-[#666666]">
                          Submissions automatically close after this timestamp.
                        </p>
                      </div>

                      <div className="rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-4">
                        <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                          Slot Allocation Policy
                        </p>
                        <p className="mt-1 text-sm font-bold text-[#171717]">
                          Automatic FCFS Assignment (
                          {overview.registrationSettings.autoSlotAllocationEnabled
                            ? 'Active'
                            : 'Manual'}
                          )
                        </p>
                        <p className="mt-1 text-xs text-[#666666]">
                          Donors are automatically assigned the earliest open time slot in order of
                          registration; manual donor slot changes are handled in Donor Management.
                        </p>
                        {publicEvent ? (
                          <p className="mt-2 text-xs font-semibold text-[#171717]">
                            Schedule: {overview.eventSettings.scheduleStatus} ·{' '}
                            {publicEvent.activeSlotCount} active slot(s) (
                            {publicEvent.remainingSlotCapacity} seat(s) open)
                          </p>
                        ) : null}
                      </div>
                    </div>

                    <div>
                      <label
                        htmlFor="reg-announcement"
                        className="block text-xs font-bold text-[#171717]"
                      >
                        Public Registration Announcement (Optional)
                      </label>
                      <textarea
                        id="reg-announcement"
                        rows={3}
                        maxLength={1000}
                        placeholder="Optional message shown at the top of the /register form..."
                        value={regAnnouncement}
                        onChange={(e) => setRegAnnouncement(e.target.value)}
                        className="mt-1.5 block w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] p-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                      />
                    </div>

                    <div className="flex flex-wrap items-center justify-end gap-3 border-t border-[#171717]/8 pt-4">
                      <button
                        type="button"
                        disabled={savingReg}
                        onClick={() => syncFormsFromOverview(overview)}
                        className="inline-flex min-h-11 items-center rounded-full border border-[#171717]/15 bg-white px-5 text-xs font-bold text-[#171717] transition hover:border-[#171717]/35 disabled:opacity-50"
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        disabled={savingReg}
                        className="inline-flex min-h-11 items-center gap-2 rounded-full bg-[#C8102E] px-6 text-xs font-bold text-white shadow-sm transition hover:bg-[#A50D26] disabled:opacity-60"
                      >
                        {savingReg ? (
                          <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                        ) : (
                          <Save className="h-4 w-4" aria-hidden="true" />
                        )}
                        <span>{savingReg ? 'Saving...' : 'Save Registration Settings'}</span>
                      </button>
                    </div>
                  </form>
                </section>
              ) : null}

              {/* 3. NOTIFICATIONS */}
              {activeTab === 'notifications' ? (
                <section className="space-y-6">
                  <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                    <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                      <div className="flex items-center justify-between gap-2">
                        <div className="flex items-center gap-2.5">
                          <Mail className="h-5 w-5 text-[#C8102E]" aria-hidden="true" />
                          <h2 className="font-display text-base font-extrabold text-[#171717]">
                            Transactional Email Provider
                          </h2>
                        </div>
                        <span
                          className={cn(
                            'rounded-full px-3 py-0.5 text-[11px] font-bold uppercase',
                            overview.notifications.emailConfigured
                              ? 'bg-emerald-50 text-emerald-700'
                              : 'bg-amber-50 text-amber-800',
                          )}
                        >
                          {overview.notifications.emailConfigured ? 'Configured' : 'Not Configured'}
                        </span>
                      </div>
                      <dl className="mt-4 space-y-2 text-xs">
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">Provider</dt>
                          <dd className="font-semibold text-[#171717]">
                            {overview.notifications.emailProvider}
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">Sender Display Name</dt>
                          <dd className="font-semibold text-[#171717]">
                            {overview.notifications.emailFromName || '—'}
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">From Address</dt>
                          <dd className="font-mono text-[#171717]">
                            {overview.notifications.emailFromAddress || 'Unconfigured'}
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">Reply-To</dt>
                          <dd className="font-mono text-[#171717]">
                            {overview.notifications.emailReplyTo || '—'}
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">SMTP Host</dt>
                          <dd className="font-mono text-[#171717]">
                            {overview.notifications.smtpHost}:{overview.notifications.smtpPort}
                          </dd>
                        </div>
                      </dl>
                    </div>

                    <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                      <div className="flex items-center justify-between gap-2">
                        <div className="flex items-center gap-2.5">
                          <MessageSquare className="h-5 w-5 text-[#C8102E]" aria-hidden="true" />
                          <h2 className="font-display text-base font-extrabold text-[#171717]">
                            SMS Gateway Provider
                          </h2>
                        </div>
                        <span
                          className={cn(
                            'rounded-full px-3 py-0.5 text-[11px] font-bold uppercase',
                            overview.notifications.smsConfigured
                              ? 'bg-emerald-50 text-emerald-700'
                              : 'bg-amber-50 text-amber-800',
                          )}
                        >
                          {overview.notifications.smsConfigured ? 'Configured' : 'Disabled / Unset'}
                        </span>
                      </div>
                      <dl className="mt-4 space-y-2 text-xs">
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">Provider</dt>
                          <dd className="font-semibold text-[#171717]">
                            {overview.notifications.smsProvider}
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">SMS Flag Enabled</dt>
                          <dd className="font-semibold text-[#171717]">
                            {overview.notifications.smsEnabled ? 'Yes' : 'No'}
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">Sender ID</dt>
                          <dd className="font-mono text-[#171717]">
                            {overview.notifications.smsSenderId || 'Unconfigured'}
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">Background Scheduler</dt>
                          <dd className="font-semibold text-[#171717]">
                            {overview.notifications.schedulerEnabled ? 'Active' : 'Disabled'} (Max{' '}
                            {overview.notifications.maxRetries} retries)
                          </dd>
                        </div>
                        <div className="flex justify-between gap-2">
                          <dt className="text-[#666666]">Credentials Storage</dt>
                          <dd className="text-[#666666]">Environment Variables Only</dd>
                        </div>
                      </dl>
                    </div>
                  </div>

                  <div className="space-y-4 rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <h3 className="font-display text-base font-extrabold text-[#171717]">
                        Notification Delivery Metrics
                      </h3>
                      <Link
                        to="/admin/slots"
                        className="text-xs font-bold text-[#C8102E] hover:underline"
                      >
                        Send Notifications in Time Slots &rarr;
                      </Link>
                    </div>
                    <MetricsRow label="Email Queue Status" metrics={overview.notifications.emailMetrics} />
                    <MetricsRow label="SMS Queue Status" metrics={overview.notifications.smsMetrics} />
                  </div>

                  <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                    <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                      <p className="text-[11px] font-bold tracking-[0.14em] text-[#C8102E] uppercase">
                        Live Email Template Preview
                      </p>
                      <p className="mt-2 text-xs font-bold text-[#171717]">
                        Subject: {overview.notifications.emailPreviewSubject}
                      </p>
                      <pre className="mt-3 max-h-64 overflow-y-auto rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-3.5 font-mono text-[11px] whitespace-pre-wrap text-[#333333]">
                        {overview.notifications.emailPreviewBody}
                      </pre>
                    </div>

                    <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                      <p className="text-[11px] font-bold tracking-[0.14em] text-[#C8102E] uppercase">
                        Live SMS Template Preview
                      </p>
                      <pre className="mt-3 rounded-xl border border-[#171717]/10 bg-[#FAF9F7] p-4 font-mono text-xs whitespace-pre-wrap text-[#171717]">
                        {overview.notifications.smsPreviewBody}
                      </pre>
                    </div>
                  </div>
                </section>
              ) : null}

              {/* 4. ADMIN SECURITY */}
              {activeTab === 'security' ? (
                <section className="grid grid-cols-1 gap-6 lg:grid-cols-12">
                  <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] lg:col-span-5">
                    <h2 className="font-display text-lg font-extrabold text-[#171717]">
                      Authenticated Profile
                    </h2>
                    <dl className="mt-4 space-y-3 text-xs">
                      <div className="rounded-xl border border-[#171717]/8 bg-[#FAF9F7] p-3.5">
                        <dt className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                          Full Name
                        </dt>
                        <dd className="mt-1 text-sm font-bold text-[#171717]">
                          {overview.security.fullName}
                        </dd>
                      </div>
                      <div className="rounded-xl border border-[#171717]/8 bg-[#FAF9F7] p-3.5">
                        <dt className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                          Email
                        </dt>
                        <dd className="mt-1 font-mono font-semibold text-[#171717]">
                          {overview.security.email}
                        </dd>
                      </div>
                      <div className="rounded-xl border border-[#171717]/8 bg-[#FAF9F7] p-3.5">
                        <dt className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                          Access Level
                        </dt>
                        <dd className="mt-1 inline-flex rounded-full bg-[#C8102E]/10 px-2.5 py-0.5 text-[11px] font-bold text-[#C8102E]">
                          {overview.security.accessLevel}
                        </dd>
                      </div>
                      <div className="rounded-xl border border-[#171717]/8 bg-[#FAF9F7] p-3.5">
                        <dt className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                          Last Sign-in
                        </dt>
                        <dd className="mt-1 font-semibold text-[#171717]">
                          {formatDateTime(overview.security.lastLoginAt)}
                        </dd>
                      </div>
                    </dl>
                  </div>

                  <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] lg:col-span-7">
                    <h2 className="font-display text-lg font-extrabold text-[#171717]">
                      Change Password
                    </h2>
                    <p className="mt-1 text-xs text-[#666666]">
                      Requires current-password verification. Passwords are stored strictly using
                      BCrypt and session IDs rotate automatically upon change.
                    </p>

                    <form
                      onSubmit={(e) => void handleChangePassword(e)}
                      className="mt-5 space-y-4"
                    >
                      <div>
                        <label
                          htmlFor="sec-current-password"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Current Password
                        </label>
                        <input
                          id="sec-current-password"
                          type="password"
                          autoComplete="current-password"
                          required
                          disabled={changingPassword}
                          value={currentPassword}
                          onChange={(e) => setCurrentPassword(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="sec-new-password"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          New Password (min 12 characters)
                        </label>
                        <input
                          id="sec-new-password"
                          type="password"
                          autoComplete="new-password"
                          required
                          minLength={12}
                          disabled={changingPassword}
                          value={newPassword}
                          onChange={(e) => setNewPassword(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div>
                        <label
                          htmlFor="sec-confirm-password"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Confirm New Password
                        </label>
                        <input
                          id="sec-confirm-password"
                          type="password"
                          autoComplete="new-password"
                          required
                          minLength={12}
                          disabled={changingPassword}
                          value={confirmPassword}
                          onChange={(e) => setConfirmPassword(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-sm text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none"
                        />
                      </div>

                      <div className="flex justify-end gap-3 border-t border-[#171717]/8 pt-4">
                        <button
                          type="button"
                          disabled={changingPassword}
                          onClick={() => {
                            setCurrentPassword('');
                            setNewPassword('');
                            setConfirmPassword('');
                          }}
                          className="inline-flex min-h-11 items-center rounded-full border border-[#171717]/15 bg-white px-5 text-xs font-bold text-[#171717]"
                        >
                          Cancel
                        </button>
                        <button
                          type="submit"
                          disabled={
                            changingPassword ||
                            !currentPassword ||
                            newPassword.length < 12 ||
                            !confirmPassword
                          }
                          className="inline-flex min-h-11 items-center gap-2 rounded-full bg-[#171717] px-6 text-xs font-bold text-white transition hover:bg-[#C8102E] disabled:opacity-50"
                        >
                          {changingPassword ? (
                            <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                          ) : (
                            <KeyRound className="h-4 w-4" aria-hidden="true" />
                          )}
                          <span>{changingPassword ? 'Updating...' : 'Update Password'}</span>
                        </button>
                      </div>
                    </form>
                  </div>
                </section>
              ) : null}

              {/* 5. STAFF ACCESS */}
              {activeTab === 'staff' ? (
                <section className="space-y-6">
                  <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                    <h2 className="font-display text-lg font-extrabold text-[#171717]">
                      Provision Staff or Organizer Account
                    </h2>
                    <p className="mt-1 text-xs text-[#666666]">
                      <strong className="text-[#171717]">LEAD_ADMIN</strong> holds full campaign
                      control. <strong className="text-[#171717]">CHECK_IN_STAFF</strong> is
                      restricted strictly to QR Scanner and Check-in History.
                    </p>

                    <form
                      onSubmit={(e) => void handleCreateStaff(e)}
                      className="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-12"
                    >
                      <div className="xl:col-span-3">
                        <label
                          htmlFor="staff-name"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Full Name
                        </label>
                        <input
                          id="staff-name"
                          type="text"
                          required
                          maxLength={150}
                          value={staffName}
                          onChange={(e) => setStaffName(e.target.value)}
                          placeholder="e.g. Check-in Desk A"
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-base text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-sm"
                        />
                      </div>

                      <div className="xl:col-span-3">
                        <label
                          htmlFor="staff-email"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Email
                        </label>
                        <input
                          id="staff-email"
                          type="email"
                          required
                          maxLength={254}
                          value={staffEmail}
                          onChange={(e) => setStaffEmail(e.target.value)}
                          placeholder="desk1@sliit.lk"
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-base text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-sm"
                        />
                      </div>

                      <div className="xl:col-span-2">
                        <label
                          htmlFor="staff-role"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Access Role
                        </label>
                        <select
                          id="staff-role"
                          value={staffRole}
                          onChange={(e) =>
                            setStaffRole(e.target.value as 'LEAD_ADMIN' | 'CHECK_IN_STAFF')
                          }
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 text-base font-bold text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                        >
                          <option value="CHECK_IN_STAFF">CHECK_IN_STAFF</option>
                          <option value="LEAD_ADMIN">LEAD_ADMIN</option>
                        </select>
                      </div>

                      <div className="xl:col-span-2">
                        <label
                          htmlFor="staff-password"
                          className="block text-xs font-bold text-[#171717]"
                        >
                          Password (12+ chars)
                        </label>
                        <input
                          id="staff-password"
                          type="password"
                          required
                          minLength={12}
                          value={staffTempPassword}
                          onChange={(e) => setStaffTempPassword(e.target.value)}
                          className="mt-1.5 block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-base text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-sm"
                        />
                      </div>

                      <div className="flex items-end sm:col-span-2 xl:col-span-2">
                        <button
                          type="submit"
                          disabled={creatingStaff || staffTempPassword.length < 12}
                          className="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-full bg-[#C8102E] px-4 text-xs font-bold text-white transition hover:bg-[#A50D26] disabled:opacity-50"
                        >
                          {creatingStaff ? (
                            <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                          ) : (
                            <UserPlus className="h-4 w-4" aria-hidden="true" />
                          )}
                          <span>Add Account</span>
                        </button>
                      </div>
                    </form>
                  </div>

                  <div className="overflow-hidden rounded-2xl border border-[#171717]/10 bg-white shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                    <div className="border-b border-[#171717]/8 px-6 py-4">
                      <h3 className="font-display text-base font-extrabold text-[#171717]">
                        Authorized Organizer &amp; Scanner Staff Directory
                      </h3>
                    </div>
                    <div className="overflow-x-auto">
                      <table className="w-full border-collapse text-left text-xs">
                        <thead>
                          <tr className="border-b border-[#171717]/8 bg-[#FAF9F7] text-[11px] font-bold tracking-[0.12em] text-[#666666] uppercase">
                            <th className="px-6 py-3">Account</th>
                            <th className="px-4 py-3">Access Role</th>
                            <th className="px-4 py-3">Status</th>
                            <th className="px-4 py-3">Last Login</th>
                            <th className="px-6 py-3 text-right">Manage</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-[#171717]/8">
                          {overview.staffAccounts.map((staff) => {
                            const isSelf = staff.id === admin?.id;
                            const busy = updatingStaffId === staff.id;
                            return (
                              <tr key={staff.id} className="hover:bg-[#FAF9F7]/70">
                                <td className="px-6 py-3.5">
                                  <p className="font-bold text-[#171717]">
                                    {staff.fullName}
                                    {isSelf ? (
                                      <span className="ml-2 rounded-full bg-[#171717]/8 px-2 py-0.5 text-[10px] font-bold">
                                        You
                                      </span>
                                    ) : null}
                                  </p>
                                  <p className="font-mono text-[11px] text-[#666666]">
                                    {staff.email}
                                  </p>
                                </td>
                                <td className="px-4 py-3.5">
                                  <select
                                    aria-label={`Role for ${staff.email}`}
                                    disabled={busy || isSelf}
                                    value={
                                      staff.accessLevel === 'LEAD_ADMIN'
                                        ? 'LEAD_ADMIN'
                                        : 'CHECK_IN_STAFF'
                                    }
                                    onChange={(e) =>
                                      void handleChangeStaffRole(
                                        staff,
                                        e.target.value as 'LEAD_ADMIN' | 'CHECK_IN_STAFF',
                                      )
                                    }
                                    className="min-h-9 rounded-lg border border-[#171717]/15 bg-[#FAF9F7] px-2.5 text-xs font-bold text-[#171717] disabled:opacity-55"
                                  >
                                    <option value="LEAD_ADMIN">LEAD_ADMIN</option>
                                    <option value="CHECK_IN_STAFF">CHECK_IN_STAFF</option>
                                  </select>
                                </td>
                                <td className="px-4 py-3.5">
                                  <span
                                    className={cn(
                                      'rounded-full px-2.5 py-0.5 text-[10px] font-bold uppercase',
                                      staff.active
                                        ? 'bg-emerald-50 text-emerald-700'
                                        : 'bg-neutral-200 text-neutral-700',
                                    )}
                                  >
                                    {staff.active ? 'Active' : 'Disabled'}
                                  </span>
                                </td>
                                <td className="px-4 py-3.5 text-[#666666]">
                                  {formatDateTime(staff.lastLoginAt)}
                                </td>
                                <td className="px-6 py-3.5 text-right">
                                  <button
                                    type="button"
                                    disabled={busy || isSelf}
                                    onClick={() => void handleToggleStaffActive(staff)}
                                    className="inline-flex min-h-9 items-center rounded-full border border-[#171717]/15 bg-white px-3.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E] hover:text-[#C8102E] disabled:cursor-not-allowed disabled:opacity-45"
                                  >
                                    {staff.active ? 'Deactivate' : 'Activate'}
                                  </button>
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    </div>
                  </div>
                </section>
              ) : null}

              {/* 6. DATA & AUDIT */}
              {activeTab === 'audit' ? (
                <section className="space-y-6">
                  <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
                    <div className="rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                      <p className="text-[11px] font-bold tracking-wider text-[#666666] uppercase">
                        Donor Export (.xlsx)
                      </p>
                      <p className="mt-1 text-lg font-extrabold text-[#171717]">
                        {overview.dataAndAudit.totalRegisteredDonors} active donors
                      </p>
                      <button
                        type="button"
                        disabled={downloadingExcel}
                        onClick={() => void handleExcelDownload()}
                        className="mt-4 inline-flex min-h-10 items-center gap-2 rounded-full bg-[#C8102E] px-4 text-xs font-bold text-white transition hover:bg-[#A50D26] disabled:opacity-60"
                      >
                        <Download className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>{downloadingExcel ? 'Generating...' : 'Download Excel'}</span>
                      </button>
                    </div>

                    <div className="rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                      <p className="text-[11px] font-bold tracking-wider text-[#666666] uppercase">
                        Google Sheets Integration
                      </p>
                      <p className="mt-1 text-sm font-bold text-[#171717]">
                        {overview.dataAndAudit.googleSheetsStatus.configured
                          ? `Connected (${overview.dataAndAudit.googleSheetsStatus.worksheetName})`
                          : 'Not Configured'}
                      </p>
                      <p className="mt-1 text-xs text-[#666666]">
                        {overview.dataAndAudit.googleSheetsStatus.message}
                      </p>
                      <Link
                        to="/admin/donors"
                        className="mt-3 inline-flex items-center gap-1 text-xs font-bold text-[#C8102E] hover:underline"
                      >
                        <span>Open Donor Exports</span>
                        <ExternalLink className="h-3 w-3" aria-hidden="true" />
                      </Link>
                    </div>

                    <div className="rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                      <p className="text-[11px] font-bold tracking-wider text-[#666666] uppercase">
                        Check-in Audit Records
                      </p>
                      <p className="mt-1 text-lg font-extrabold text-[#171717]">
                        {overview.dataAndAudit.totalCheckIns} checked in
                      </p>
                      <Link
                        to="/admin/check-ins"
                        className="mt-4 inline-flex min-h-10 items-center gap-2 rounded-full border border-[#171717]/15 bg-[#FAF9F7] px-4 text-xs font-bold text-[#171717] hover:border-[#C8102E]/40 hover:text-[#C8102E]"
                      >
                        <History className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
                        <span>View Check-in History</span>
                      </Link>
                    </div>
                  </div>

                  <div className="overflow-hidden rounded-2xl border border-[#171717]/10 bg-white shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
                    <div className="border-b border-[#171717]/8 px-6 py-4">
                      <h2 className="font-display text-base font-extrabold text-[#171717]">
                        Configuration, Security &amp; Operations Audit Trail
                      </h2>
                    </div>
                    {overview.dataAndAudit.recentAudits.length === 0 ? (
                      <p className="px-6 py-10 text-center text-xs text-[#666666]">
                        No administrative configuration or deletion events recorded yet.
                      </p>
                    ) : (
                      <div className="overflow-x-auto">
                        <table className="w-full border-collapse text-left text-xs">
                          <thead>
                            <tr className="border-b border-[#171717]/8 bg-[#FAF9F7] text-[11px] font-bold tracking-[0.12em] text-[#666666] uppercase">
                              <th className="px-6 py-3">Timestamp</th>
                              <th className="px-4 py-3">Category</th>
                              <th className="px-4 py-3">Action</th>
                              <th className="px-4 py-3">Actor</th>
                              <th className="px-6 py-3">Summary</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-[#171717]/8">
                            {overview.dataAndAudit.recentAudits.map((entry) => (
                              <tr key={`${entry.source}-${entry.id}`}>
                                <td className="px-6 py-3 whitespace-nowrap text-[#666666]">
                                  {formatDateTime(entry.occurredAt)}
                                </td>
                                <td className="px-4 py-3 font-bold text-[#171717]">
                                  {entry.category}
                                </td>
                                <td className="px-4 py-3 font-mono text-[11px] text-[#C8102E]">
                                  {entry.action}
                                </td>
                                <td className="px-4 py-3 font-mono text-[11px] text-[#444444]">
                                  {entry.actorEmail}
                                </td>
                                <td className="px-6 py-3 text-[#333333]">{entry.summary}</td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    )}
                  </div>
                </section>
              ) : null}
            </>
          ) : null}
        </main>
      </div>

      {/* Confirmation Dialog for Event Changes Affecting Assigned Donors */}
      {eventConfirmOpen && overview ? (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Confirm Event Update"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] backdrop-blur-xs sm:p-4"
        >
          <div className="max-h-[90dvh] w-full max-w-md overflow-y-auto rounded-3xl border border-[#171717]/10 bg-white p-5 shadow-2xl sm:p-6">
            <div className="flex items-start gap-3">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" aria-hidden="true" />
              <div>
                <h3 className="font-display text-base font-extrabold text-[#171717]">
                  Confirm Update Affecting Assigned Donors
                </h3>
                <p className="mt-2 text-xs leading-relaxed text-[#555555]">
                  <strong>{overview.eventSettings.assignedDonorsCount}</strong> donor(s) currently
                  hold assigned slots. Saving these event updates preserves all existing donor slot
                  assignments and QR ticket identifiers, and refreshes public website event details
                  immediately.
                </p>
              </div>
            </div>

            <div className="mt-6 flex flex-col-reverse gap-2.5 sm:flex-row sm:justify-end sm:gap-3">
              <button
                type="button"
                disabled={savingEvent}
                onClick={() => setEventConfirmOpen(false)}
                className="inline-flex min-h-10 items-center rounded-full border border-[#171717]/15 px-4 text-xs font-bold text-[#171717]"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={savingEvent}
                onClick={() => void executeSaveEventSettings()}
                className="inline-flex min-h-10 items-center gap-2 rounded-full bg-[#C8102E] px-5 text-xs font-bold text-white hover:bg-[#A50D26]"
              >
                {savingEvent ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : null}
                <span>Confirm &amp; Save</span>
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}
