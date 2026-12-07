import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Download,
  Eye,
  FileSpreadsheet,
  Info,
  Loader2,
  LogOut,
  Menu,
  Search,
  Sheet,
  Trash2,
  Users,
} from 'lucide-react';
import { AdminSidebar } from '@/features/admin/AdminSidebar';
import {
  ChangeTimeSlotModal,
  type ChangeSlotDonorTarget,
} from '@/features/admin/ChangeTimeSlotModal';
import { DeleteDonorModal } from '@/features/admin/DeleteDonorModal';
import { DonorDetailModal } from '@/features/admin/DonorDetailModal';
import {
  AdminApiError,
  downloadDonorsExcel,
  exportDonorsToGoogleSheets,
  fetchAdminDonorDetail,
  fetchAdminDonors,
  fetchGoogleSheetsStatus,
  isLeadAdminRole,
  type AdminDeleteDonorResult,
  type AdminDonorDetail,
  type AdminDonorFilterParams,
  type AdminDonorListItem,
  type AdminDonorListPage,
  type GoogleSheetsStatus,
} from '@/features/admin/adminApi';
import {
  previewNotificationDispatch,
  sendNotificationDispatch,
  type NotificationPreviewResponse,
} from '@/features/admin/slotAndNotificationApi';
import { NotificationConfirmModal } from '@/features/admin/slots/NotificationConfirmModal';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import type { BackendRegistrationStatus } from '@/features/registration/registrationApi';
import { cn } from '@/utils/cn';

function formatTimestamp(iso: string): string {
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return iso;
  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(parsed);
}

export function AdminDonorsPage() {
  const navigate = useNavigate();
  const { admin, signOut, markUnauthenticated } = useAdminAuth();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  // Filter inputs + active query filters
  const [searchInput, setSearchInput] = useState('');
  const [filters, setFilters] = useState<AdminDonorFilterParams>({
    search: '',
    registrationStatus: '',
    slotStatus: '',
    checkInStatus: '',
  });
  const [pageIndex, setPageIndex] = useState(0);

  // Donor list state
  const [donorPage, setDonorPage] = useState<AdminDonorListPage | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  // Donor detail modal state
  const [detailOpen, setDetailOpen] = useState(false);
  const [detailRecord, setDetailRecord] = useState<AdminDonorDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState<string | null>(null);

  // Manual slot reassignment & single-donor notifications
  const [changeSlotTarget, setChangeSlotTarget] = useState<ChangeSlotDonorTarget | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<AdminDonorListItem | null>(null);
  const [notifPreview, setNotifPreview] = useState<NotificationPreviewResponse | null>(null);
  const [notifDonorId, setNotifDonorId] = useState<string | null>(null);
  const [notifSending, setNotifSending] = useState(false);

  // Export states
  const [sheetsStatus, setSheetsStatus] = useState<GoogleSheetsStatus | null>(null);
  const [isExportingExcel, setIsExportingExcel] = useState(false);
  const [isExportingSheets, setIsExportingSheets] = useState(false);
  const sheetsExportInFlightRef = useRef(false);
  const [exportFeedback, setExportFeedback] = useState<{
    kind: 'success' | 'error';
    message: string;
  } | null>(null);

  const handleUnauthorized = useCallback(() => {
    markUnauthenticated();
    navigate('/admin/login', { replace: true });
  }, [markUnauthenticated, navigate]);

  const loadDonors = useCallback(async () => {
    setIsLoading(true);
    setLoadError(null);
    try {
      const result = await fetchAdminDonors(filters, pageIndex, 15);
      setDonorPage(result);
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setLoadError(err instanceof Error ? err.message : 'Unable to load donor list.');
    } finally {
      setIsLoading(false);
    }
  }, [filters, pageIndex, handleUnauthorized]);

  useEffect(() => {
    void loadDonors();
  }, [loadDonors]);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    fetchGoogleSheetsStatus(controller.signal)
      .then((status) => {
        if (active) setSheetsStatus(status);
      })
      .catch((err: unknown) => {
        if (!active) return;
        if (err instanceof DOMException && err.name === 'AbortError') return;
        if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
          handleUnauthorized();
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [handleUnauthorized]);

  const handleSearchSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setPageIndex(0);
    setFilters((prev) => ({ ...prev, search: searchInput }));
  };

  const handleResetFilters = () => {
    setSearchInput('');
    setPageIndex(0);
    setFilters({
      search: '',
      registrationStatus: '',
      slotStatus: '',
      checkInStatus: '',
    });
  };

  const handleOpenDetail = async (registrationId: string) => {
    setDetailOpen(true);
    setDetailRecord(null);
    setDetailError(null);
    setDetailLoading(true);
    try {
      const detail = await fetchAdminDonorDetail(registrationId);
      setDetailRecord(detail);
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setDetailError(err instanceof Error ? err.message : 'Unable to load donor details.');
    } finally {
      setDetailLoading(false);
    }
  };

  const handleExcelDownload = async () => {
    setExportFeedback(null);
    setIsExportingExcel(true);
    try {
      await downloadDonorsExcel(filters);
      setExportFeedback({
        kind: 'success',
        message: 'Excel workbook (.xlsx) generated and downloaded for all matching donor records.',
      });
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setExportFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Excel export failed.',
      });
    } finally {
      setIsExportingExcel(false);
    }
  };

  const handleGoogleSheetsExport = async () => {
    if (!isLeadAdminRole(admin) || sheetsExportInFlightRef.current || isExportingSheets) {
      return;
    }
    sheetsExportInFlightRef.current = true;
    setExportFeedback(null);
    setIsExportingSheets(true);
    try {
      const result = await exportDonorsToGoogleSheets(filters);
      setExportFeedback({
        kind: 'success',
        message: result.message,
      });
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        handleUnauthorized();
        return;
      }
      setExportFeedback({
        kind: 'error',
        message: err instanceof Error ? err.message : 'Google Sheets export failed.',
      });
    } finally {
      sheetsExportInFlightRef.current = false;
      setIsExportingSheets(false);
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

  const items = donorPage?.items ?? [];
  const totalPages = donorPage?.totalPages ?? 0;
  const canExportSheets = isLeadAdminRole(admin);
  const sheetsFeatureDisabled = sheetsStatus?.enabled === false;
  const sheetsButtonDisabled =
    !canExportSheets || sheetsFeatureDisabled || isExportingSheets || isLoading;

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
                  Donor Management
                </h1>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-2.5 sm:gap-3">
              {admin ? (
                <div className="hidden text-right md:block">
                  <p className="text-xs font-bold text-[#171717]">{admin.fullName}</p>
                  <p className="text-[11px] text-[#666666]">{admin.email}</p>
                </div>
              ) : null}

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
          {/* Export Toolbar */}
          <section className="rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] sm:p-6">
            <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
              <div>
                <h2 className="font-display text-lg font-extrabold text-[#171717]">
                  Donor Directory &amp; Secure Exports
                </h2>
                <p className="mt-1 text-xs text-[#666666] sm:text-sm">
                  Search, inspect, and export all matching Drops of Hope 2027 donor records.
                </p>
              </div>

              <div className="flex flex-col gap-2.5 sm:flex-row sm:flex-wrap">
                <button
                  type="button"
                  onClick={handleExcelDownload}
                  disabled={isExportingExcel || isLoading}
                  className="inline-flex min-h-11 items-center justify-center gap-2 rounded-full bg-[#C8102E] px-5 py-2.5 text-xs font-bold text-white shadow-sm transition hover:bg-[#A50D26] disabled:opacity-60"
                >
                  {isExportingExcel ? (
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  ) : (
                    <Download className="h-4 w-4" aria-hidden="true" />
                  )}
                  <FileSpreadsheet className="h-4 w-4" aria-hidden="true" />
                  <span>{isExportingExcel ? 'Generating .xlsx...' : 'Download Excel'}</span>
                </button>

                <button
                  type="button"
                  onClick={handleGoogleSheetsExport}
                  disabled={sheetsButtonDisabled}
                  aria-busy={isExportingSheets}
                  title={
                    !canExportSheets
                      ? 'Lead Admin permission required for Google Sheets export.'
                      : sheetsFeatureDisabled
                        ? 'Google Sheets export is disabled by server configuration.'
                        : sheetsStatus && !sheetsStatus.configured
                          ? sheetsStatus.message
                          : 'Sync matching donor records to Google Sheets'
                  }
                  className={cn(
                    'inline-flex min-h-11 items-center justify-center gap-2 rounded-full border px-5 py-2.5 text-xs font-bold transition',
                    !canExportSheets || sheetsFeatureDisabled
                      ? 'cursor-not-allowed border-[#171717]/12 bg-[#FAF9F7] text-[#666666]'
                      : 'border-[#0E4A3A] bg-[#0E4A3A] text-white hover:bg-[#0B3B2E] disabled:opacity-60',
                  )}
                >
                  {isExportingSheets ? (
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  ) : (
                    <Sheet className="h-4 w-4" aria-hidden="true" />
                  )}
                  <span>
                    {isExportingSheets ? 'Syncing Sheet...' : 'Export to Google Sheets'}
                  </span>
                </button>
              </div>
            </div>

            {sheetsStatus && !sheetsStatus.configured ? (
              <div className="mt-4 flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50/90 px-4 py-3 text-xs leading-relaxed text-amber-950">
                <Info className="mt-0.5 h-4 w-4 shrink-0 text-amber-700" aria-hidden="true" />
                <span>{sheetsStatus.message}</span>
              </div>
            ) : null}

            {exportFeedback ? (
              <div
                role={exportFeedback.kind === 'error' ? 'alert' : 'status'}
                className={cn(
                  'mt-4 flex items-start gap-2.5 rounded-xl border px-4 py-3 text-xs leading-relaxed sm:text-sm',
                  exportFeedback.kind === 'success'
                    ? 'border-emerald-200 bg-emerald-50 text-emerald-950'
                    : 'border-[#C8102E]/25 bg-[#C8102E]/6 text-[#991B1B]',
                )}
              >
                {exportFeedback.kind === 'success' ? (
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
                <span>{exportFeedback.message}</span>
              </div>
            ) : null}
          </section>

          {/* Search & Filters */}
          <section className="rounded-2xl border border-[#171717]/10 bg-white p-4 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] sm:p-5">
            <form onSubmit={handleSearchSubmit} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-12">
              <div className="sm:col-span-2 lg:col-span-4">
                <label htmlFor="donor-search" className="sr-only">
                  Search by donor name, registration reference, or SLIIT student ID
                </label>
                <div className="relative">
                  <Search
                    className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#666666]"
                    aria-hidden="true"
                  />
                  <input
                    id="donor-search"
                    type="text"
                    value={searchInput}
                    onChange={(e) => setSearchInput(e.target.value)}
                    placeholder="Name, ref (REG-...), or SLIIT ID (e.g. IT23...)"
                    className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] py-2 pr-3 pl-10 text-base text-[#171717] placeholder:text-[#888888] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-sm"
                  />
                </div>
              </div>

              <div className="lg:col-span-2">
                <label htmlFor="filter-reg-status" className="sr-only">
                  Registration status
                </label>
                <select
                  id="filter-reg-status"
                  value={filters.registrationStatus || ''}
                  onChange={(e) => {
                    setPageIndex(0);
                    setFilters((prev) => ({
                      ...prev,
                      registrationStatus: e.target.value as BackendRegistrationStatus | '',
                    }));
                  }}
                  className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-base font-semibold text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                >
                  <option value="">All Reg Statuses</option>
                  <option value="CONFIRMED">Confirmed</option>
                  <option value="PENDING_SLOT">Pending Slot</option>
                  <option value="WAITLISTED">Waitlisted</option>
                  <option value="CHECKED_IN">Checked In</option>
                  <option value="CANCELLED">Cancelled</option>
                </select>
              </div>

              <div className="lg:col-span-2">
                <label htmlFor="filter-slot-status" className="sr-only">
                  Slot assignment status
                </label>
                <select
                  id="filter-slot-status"
                  value={filters.slotStatus || ''}
                  onChange={(e) => {
                    setPageIndex(0);
                    setFilters((prev) => ({ ...prev, slotStatus: e.target.value }));
                  }}
                  className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-base font-semibold text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                >
                  <option value="">All Slot States</option>
                  <option value="ASSIGNED">Assigned</option>
                  <option value="PENDING">Pending</option>
                  <option value="WAITLISTED">Waitlisted</option>
                  <option value="CANCELLED">Cancelled</option>
                </select>
              </div>

              <div className="sm:col-span-2 lg:col-span-2">
                <label htmlFor="filter-checkin-status" className="sr-only">
                  Check-in status
                </label>
                <select
                  id="filter-checkin-status"
                  value={filters.checkInStatus || ''}
                  onChange={(e) => {
                    setPageIndex(0);
                    setFilters((prev) => ({ ...prev, checkInStatus: e.target.value }));
                  }}
                  className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 py-2 text-base font-semibold text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                >
                  <option value="">All Check-in States</option>
                  <option value="NOT_CHECKED_IN">Not Checked In</option>
                  <option value="CHECKED_IN">Checked In</option>
                  <option value="EXPIRED">Expired</option>
                  <option value="REVOKED">Revoked</option>
                  <option value="CANCELLED">Cancelled</option>
                </select>
              </div>

              <div className="flex gap-2 sm:col-span-2 lg:col-span-2">
                <button
                  type="submit"
                  className="inline-flex min-h-11 flex-1 items-center justify-center rounded-xl bg-[#171717] px-4 text-xs font-bold text-white transition hover:bg-[#C8102E]"
                >
                  Search
                </button>
                <button
                  type="button"
                  onClick={handleResetFilters}
                  className="inline-flex min-h-11 items-center justify-center rounded-xl border border-[#171717]/15 bg-white px-3 text-xs font-semibold text-[#666666] transition hover:border-[#171717]/30 hover:text-[#171717]"
                >
                  Reset
                </button>
              </div>
            </form>
          </section>

          {/* Donor Listing Table */}
          <section className="rounded-2xl border border-[#171717]/10 bg-white shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#171717]/8 px-5 py-4 sm:px-6">
              <p className="font-display text-base font-extrabold text-[#171717]">
                Matching Registrations
              </p>
              <span className="rounded-full bg-[#FAF9F7] px-3 py-1 text-xs font-semibold text-[#666666]">
                {donorPage ? `${donorPage.totalItems} matching` : '—'}
              </span>
            </div>

            {loadError ? (
              <div role="alert" className="flex flex-col items-center gap-3 px-6 py-12 text-center">
                <AlertCircle className="h-6 w-6 text-[#C8102E]" aria-hidden="true" />
                <p className="text-sm text-[#444444]">{loadError}</p>
                <button
                  type="button"
                  onClick={() => void loadDonors()}
                  className="rounded-full border border-[#171717]/15 px-4 py-2 text-xs font-bold text-[#171717]"
                >
                  Retry
                </button>
              </div>
            ) : isLoading && items.length === 0 ? (
              <div className="space-y-3 p-6">
                {Array.from({ length: 5 }).map((_, i) => (
                  <div key={i} className="h-12 animate-pulse rounded-xl bg-[#FAF9F7]" />
                ))}
              </div>
            ) : items.length === 0 ? (
              <div className="flex flex-col items-center gap-2 px-6 py-14 text-center">
                <Users className="h-6 w-6 text-[#666666]" aria-hidden="true" />
                <p className="font-display text-sm font-bold text-[#171717]">
                  No donor registrations match your filters
                </p>
                <p className="text-xs text-[#666666]">
                  Try adjusting search keywords or resetting the status filters.
                </p>
              </div>
            ) : (
              <>
                <div className="hidden overflow-x-auto md:block">
                  <table className="w-full border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-[#171717]/8 bg-[#FAF9F7] text-[11px] font-bold tracking-[0.12em] text-[#666666] uppercase">
                        <th className="px-6 py-3.5">Reference</th>
                        <th className="px-4 py-3.5">Donor</th>
                        <th className="px-4 py-3.5">Registered</th>
                        <th className="px-4 py-3.5">Reg Status</th>
                        <th className="px-4 py-3.5">Slot</th>
                        <th className="px-4 py-3.5">QR Ticket</th>
                        <th className="px-4 py-3.5">Check-in</th>
                        <th className="px-6 py-3.5 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[#171717]/8">
                      {items.map((item) => (
                        <tr key={item.registrationId} className="hover:bg-[#FAF9F7]/70">
                          <td className="px-6 py-4 font-mono text-xs font-semibold text-[#171717]">
                            {item.registrationReference}
                          </td>
                          <td className="px-4 py-4 font-semibold text-[#171717]">
                            <div>{item.donorName}</div>
                            {item.itNumber ? (
                              <div className="mt-0.5 font-mono text-[11px] font-medium text-[#666666]">
                                {item.itNumber}
                              </div>
                            ) : null}
                          </td>
                          <td className="px-4 py-4 text-xs text-[#666666]">
                            {formatTimestamp(item.registeredAt)}
                          </td>
                          <td className="px-4 py-4 text-xs font-semibold text-[#171717]">
                            {item.registrationStatus}
                          </td>
                          <td className="px-4 py-4 text-xs text-[#444444]">
                            {item.assignedSlotLabel || item.slotAssignmentStatus}
                          </td>
                          <td className="px-4 py-4 text-xs">
                            <span className="font-mono text-[#171717]">
                              {item.qrTicketReference || '—'}
                            </span>
                            {item.qrTicketStatus ? (
                              <span className="ml-1.5 rounded-full bg-[#FAF9F7] px-2 py-0.5 text-[10px] font-bold text-[#666666]">
                                {item.qrTicketStatus}
                              </span>
                            ) : null}
                          </td>
                          <td className="px-4 py-4 text-xs font-semibold text-[#171717]">
                            {item.checkInStatus}
                          </td>
                          <td className="px-6 py-4 text-right">
                            <div className="inline-flex items-center justify-end gap-2">
                              <button
                                type="button"
                                onClick={() => void handleOpenDetail(item.registrationId)}
                                className="inline-flex min-h-9 items-center gap-1.5 rounded-full border border-[#171717]/15 bg-white px-3 py-1.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
                              >
                                <Eye className="h-3.5 w-3.5" aria-hidden="true" />
                                View
                              </button>
                              <button
                                type="button"
                                onClick={() => setDeleteTarget(item)}
                                aria-label={`Delete ${item.donorName} (${item.registrationReference})`}
                                className="inline-flex min-h-9 items-center gap-1.5 rounded-full border border-[#C8102E]/25 bg-[#C8102E]/8 px-3 py-1.5 text-xs font-bold text-[#C8102E] transition hover:border-[#C8102E] hover:bg-[#C8102E] hover:text-white"
                              >
                                <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                                Delete
                              </button>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {/* Mobile List */}
                <div className="divide-y divide-[#171717]/8 md:hidden">
                  {items.map((item) => (
                    <div key={item.registrationId} className="space-y-3 p-4">
                      <div className="min-w-0">
                        <p className="font-semibold break-words text-[#171717]">{item.donorName}</p>
                        <p className="mt-0.5 font-mono text-xs break-all text-[#666666]">
                          {item.registrationReference}
                          {item.itNumber ? ` · ${item.itNumber}` : ''}
                          {' · '}
                          {item.qrTicketReference || 'No QR'}
                        </p>
                      </div>
                      <div className="flex flex-wrap gap-2 text-[11px] font-semibold text-[#555555]">
                        <span className="rounded-full bg-[#FAF9F7] px-2.5 py-1">
                          {item.registrationStatus}
                        </span>
                        <span className="rounded-full bg-[#FAF9F7] px-2.5 py-1">
                          Slot: {item.assignedSlotLabel || item.slotAssignmentStatus}
                        </span>
                        <span className="rounded-full bg-[#FAF9F7] px-2.5 py-1">
                          Ticket: {item.qrTicketStatus || 'NONE'}
                        </span>
                      </div>
                      <div className="grid grid-cols-2 gap-2 pt-0.5">
                        <button
                          type="button"
                          onClick={() => void handleOpenDetail(item.registrationId)}
                          className="inline-flex min-h-11 items-center justify-center gap-1.5 rounded-full border border-[#171717]/15 bg-white px-3 text-xs font-bold text-[#171717]"
                        >
                          <Eye className="h-3.5 w-3.5" aria-hidden="true" />
                          View
                        </button>
                        <button
                          type="button"
                          onClick={() => setDeleteTarget(item)}
                          aria-label={`Delete ${item.donorName} (${item.registrationReference})`}
                          className="inline-flex min-h-11 items-center justify-center gap-1.5 rounded-full border border-[#C8102E]/25 bg-[#C8102E]/8 px-3 text-xs font-bold text-[#C8102E] transition hover:border-[#C8102E] hover:bg-[#C8102E] hover:text-white"
                        >
                          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                          Delete
                        </button>
                      </div>
                    </div>
                  ))}
                </div>

                {totalPages > 1 ? (
                  <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[#171717]/8 px-4 py-3.5 text-xs text-[#666666] sm:px-6">
                    <span>
                      Page {pageIndex + 1} of {totalPages}
                    </span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        disabled={pageIndex <= 0 || isLoading}
                        onClick={() => setPageIndex((p) => p - 1)}
                        className="inline-flex min-h-10 items-center gap-1 rounded-full border border-[#171717]/15 px-3.5 font-semibold text-[#171717] disabled:opacity-45"
                      >
                        <ChevronLeft className="h-3.5 w-3.5" aria-hidden="true" />
                        Prev
                      </button>
                      <button
                        type="button"
                        disabled={pageIndex + 1 >= totalPages || isLoading}
                        onClick={() => setPageIndex((p) => p + 1)}
                        className="inline-flex min-h-10 items-center gap-1 rounded-full border border-[#171717]/15 px-3.5 font-semibold text-[#171717] disabled:opacity-45"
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

          <div className="flex justify-end">
            <Link
              to="/admin/dashboard"
              className="text-xs font-semibold text-[#666666] hover:text-[#C8102E]"
            >
              &larr; Return to Overview
            </Link>
          </div>
        </main>
      </div>

      <DonorDetailModal
        open={detailOpen}
        detail={detailRecord}
        isLoading={detailLoading}
        errorMessage={detailError}
        onClose={() => setDetailOpen(false)}
        onRequestChangeSlot={(detail) => {
          setChangeSlotTarget({
            registrationId: detail.registrationId,
            registrationReference: detail.registrationReference,
            fullName: detail.fullName,
            currentSlotId: detail.assignedSlotId,
            currentSlotLabel: detail.assignedSlotLabel,
            eventDate: detail.eventDate,
            previouslyNotified: detail.previouslyNotified,
          });
        }}
        onRequestSendNotification={(channel, detail) => {
          setNotifDonorId(detail.registrationId);
          void previewNotificationDispatch(channel, [detail.registrationId], false)
            .then((preview) => setNotifPreview(preview))
            .catch((err) => {
              if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
                handleUnauthorized();
                return;
              }
              setExportFeedback({
                kind: 'error',
                message:
                  err instanceof Error ? err.message : `Unable to preview ${channel} notification.`,
              });
            });
        }}
      />

      <ChangeTimeSlotModal
        donor={changeSlotTarget}
        onClose={() => setChangeSlotTarget(null)}
        onReassigned={async (result) => {
          setChangeSlotTarget(null);
          setExportFeedback({
            kind: 'success',
            message: `Reassigned ${result.registrationReference} from "${result.previousSlotLabel}" to "${result.newSlotLabel}" (v${result.appointmentVersion}).`,
          });
          await loadDonors();
          if (detailOpen && detailRecord?.registrationId === result.registrationId) {
            const refreshed = await fetchAdminDonorDetail(result.registrationId);
            setDetailRecord(refreshed);
          }
        }}
      />

      <DeleteDonorModal
        donor={deleteTarget}
        adminEmail={admin?.email ?? null}
        onClose={() => setDeleteTarget(null)}
        onUnauthorized={handleUnauthorized}
        onDeleted={async (result: AdminDeleteDonorResult) => {
          setExportFeedback({
            kind: 'success',
            message: result.message,
          });
          if (detailOpen && detailRecord?.registrationId === result.registrationId) {
            setDetailOpen(false);
            setDetailRecord(null);
          }
          if (items.length === 1 && pageIndex > 0) {
            setPageIndex((p) => Math.max(0, p - 1));
          } else {
            await loadDonors();
          }
        }}
      />

      <NotificationConfirmModal
        preview={notifPreview}
        sending={notifSending}
        onClose={() => {
          setNotifPreview(null);
          setNotifDonorId(null);
        }}
        onRefreshWithResend={async (includeAlreadyNotified) => {
          if (!notifPreview || !notifDonorId) return;
          const refreshed = await previewNotificationDispatch(
            notifPreview.channel,
            [notifDonorId],
            includeAlreadyNotified,
          );
          setNotifPreview(refreshed);
        }}
        onConfirmSend={async (forceResend) => {
          if (!notifPreview || !notifDonorId) return;
          setNotifSending(true);
          try {
            const res = await sendNotificationDispatch(
              notifPreview.channel,
              [notifDonorId],
              forceResend,
            );
            setNotifPreview(null);
            setExportFeedback({
              kind: 'success',
              message: `Queued ${res.queuedCount} updated ${res.channel} notification(s) (${res.skippedCount} skipped).`,
            });
            if (detailOpen && detailRecord?.registrationId === notifDonorId) {
              const refreshedDetail = await fetchAdminDonorDetail(notifDonorId);
              setDetailRecord(refreshedDetail);
            }
          } catch (err) {
            if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
              handleUnauthorized();
              return;
            }
            setExportFeedback({
              kind: 'error',
              message: err instanceof Error ? err.message : 'Failed to send notification.',
            });
          } finally {
            setNotifSending(false);
          }
        }}
      />
    </div>
  );
}
