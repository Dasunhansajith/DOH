import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  History,
  LogOut,
  Menu,
  QrCode,
  Search,
} from 'lucide-react';
import { AdminApiError } from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import { AdminSidebar } from '@/features/admin/AdminSidebar';
import {
  fetchAdminCheckInHistory,
  type AdminCheckInHistoryPage,
  type CheckInMethod,
} from '@/features/admin/checkInApi';

function formatTimestamp(iso: string): string {
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return iso;
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Asia/Colombo',
  }).format(parsed);
}

export function AdminCheckInHistoryPage() {
  const navigate = useNavigate();
  const { admin, signOut, markUnauthenticated } = useAdminAuth();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  const [searchInput, setSearchInput] = useState('');
  const [staffInput, setStaffInput] = useState('');
  const [filters, setFilters] = useState<{
    search: string;
    slotId: string;
    staff: string;
    method: CheckInMethod | '';
  }>({
    search: '',
    slotId: '',
    staff: '',
    method: '',
  });
  const [pageIndex, setPageIndex] = useState(0);

  const [data, setData] = useState<AdminCheckInHistoryPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadHistory = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await fetchAdminCheckInHistory({
        search: filters.search,
        slotId: filters.slotId || undefined,
        staff: filters.staff,
        method: filters.method,
        page: pageIndex,
        size: 15,
      });
      setData(result);
    } catch (err) {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        markUnauthenticated();
        navigate('/admin/login', { replace: true });
        return;
      }
      setError(err instanceof Error ? err.message : 'Unable to load check-in history.');
    } finally {
      setLoading(false);
    }
  }, [filters, pageIndex, markUnauthenticated, navigate]);

  useEffect(() => {
    void loadHistory();
  }, [loadHistory]);

  const handleSearchSubmit = (e: FormEvent) => {
    e.preventDefault();
    setPageIndex(0);
    setFilters((prev) => ({
      ...prev,
      search: searchInput.trim(),
      staff: staffInput.trim(),
    }));
  };

  const handleReset = () => {
    setSearchInput('');
    setStaffInput('');
    setPageIndex(0);
    setFilters({ search: '', slotId: '', staff: '', method: '' });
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

  const items = data?.items ?? [];
  const totalPages = data?.totalPages ?? 0;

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
                  Check-in History
                </h1>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-2 sm:gap-3">
              <Link
                to="/admin/scanner"
                className="inline-flex min-h-11 items-center gap-1.5 rounded-full bg-[#C8102E] px-3 text-xs font-bold text-white transition hover:bg-[#a60d26] sm:gap-2 sm:px-4"
              >
                <QrCode className="h-3.5 w-3.5" aria-hidden="true" />
                <span className="hidden min-[380px]:inline sm:hidden">Scan</span>
                <span className="hidden sm:inline">Open Scanner</span>
              </Link>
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
          {/* Summary Banner */}
          <section className="flex flex-col justify-between gap-4 rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] sm:flex-row sm:items-center">
            <div>
              <h2 className="font-display text-base font-extrabold text-[#171717]">
                Verified Donor Check-ins
              </h2>
              <p className="mt-1 text-xs text-[#666666]">
                Chronological arrival check-in audit log (separate from medical donation completion).
              </p>
            </div>
            <div className="flex items-center gap-3 rounded-2xl bg-emerald-50 px-5 py-3 text-emerald-900">
              <CheckCircle2 className="h-6 w-6 text-emerald-700" aria-hidden="true" />
              <div>
                <p className="text-[10px] font-bold tracking-wider uppercase">
                  Total Checked-in
                </p>
                <p className="font-display text-2xl font-extrabold">
                  {data ? data.totalCheckedInCount : '—'}
                </p>
              </div>
            </div>
          </section>

          {/* Search & Filters */}
          <section className="rounded-2xl border border-[#171717]/10 bg-white p-4 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] sm:p-5">
            <form onSubmit={handleSearchSubmit} className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-12">
              <div className="sm:col-span-2 lg:col-span-4">
                <label htmlFor="checkin-search" className="sr-only">
                  Search donor or reference
                </label>
                <div className="relative">
                  <Search className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#666666]" />
                  <input
                    id="checkin-search"
                    type="text"
                    placeholder="Donor name, REG-..., or DOH-..."
                    value={searchInput}
                    onChange={(e) => setSearchInput(e.target.value)}
                    className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] py-2 pr-3 pl-10 text-base text-[#171717] placeholder:text-[#888888] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                  />
                </div>
              </div>

              <div className="lg:col-span-3">
                <label htmlFor="checkin-slot-filter" className="sr-only">
                  Time slot filter
                </label>
                <select
                  id="checkin-slot-filter"
                  value={filters.slotId}
                  onChange={(e) => {
                    setPageIndex(0);
                    setFilters((prev) => ({ ...prev, slotId: e.target.value }));
                  }}
                  className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 text-base font-semibold text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                >
                  <option value="">All Time Slots</option>
                  {(data?.slotOptions || []).map((opt) => (
                    <option key={opt.slotId} value={opt.slotId}>
                      {opt.slotLabel || opt.slotId}
                    </option>
                  ))}
                </select>
              </div>

              <div className="lg:col-span-2">
                <label htmlFor="checkin-method-filter" className="sr-only">
                  Check-in method filter
                </label>
                <select
                  id="checkin-method-filter"
                  value={filters.method}
                  onChange={(e) => {
                    setPageIndex(0);
                    setFilters((prev) => ({
                      ...prev,
                      method: e.target.value as CheckInMethod | '',
                    }));
                  }}
                  className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 text-base font-semibold text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                >
                  <option value="">All Methods</option>
                  <option value="QR_SCAN">QR Scan</option>
                  <option value="MANUAL_ENTRY">Manual Entry</option>
                </select>
              </div>

              <div className="flex flex-col gap-2 sm:col-span-2 sm:flex-row lg:col-span-3">
                <input
                  type="text"
                  placeholder="Staff email/name"
                  aria-label="Staff email or name filter"
                  value={staffInput}
                  onChange={(e) => setStaffInput(e.target.value)}
                  className="block min-h-11 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3 text-base text-[#171717] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-xs"
                />
                <div className="flex gap-2">
                  <button
                    type="submit"
                    className="min-h-11 flex-1 rounded-xl bg-[#171717] px-4 text-xs font-bold text-white hover:bg-[#C8102E] sm:flex-none"
                  >
                    Filter
                  </button>
                  <button
                    type="button"
                    onClick={handleReset}
                    className="min-h-11 flex-1 rounded-xl border border-[#171717]/15 px-3 text-xs font-bold text-[#171717] sm:flex-none"
                  >
                    Reset
                  </button>
                </div>
              </div>
            </form>
          </section>

          {/* Table / Results */}
          <section className="overflow-hidden rounded-2xl border border-[#171717]/10 bg-white shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
            {error ? (
              <div className="flex flex-col items-center gap-3 px-6 py-12 text-center text-xs text-[#991B1B]">
                <AlertCircle className="h-6 w-6 text-[#C8102E]" />
                <p>{error}</p>
                <button
                  type="button"
                  onClick={() => void loadHistory()}
                  className="rounded-full border border-[#171717]/15 px-4 py-1.5 font-bold text-[#171717]"
                >
                  Retry
                </button>
              </div>
            ) : loading && items.length === 0 ? (
              <div className="space-y-3 p-6">
                {Array.from({ length: 4 }).map((_, i) => (
                  <div key={i} className="h-12 animate-pulse rounded-xl bg-[#FAF9F7]" />
                ))}
              </div>
            ) : items.length === 0 ? (
              <div className="flex flex-col items-center gap-2 px-6 py-14 text-center">
                <History className="h-6 w-6 text-[#666666]" aria-hidden="true" />
                <p className="font-display text-sm font-bold text-[#171717]">
                  No check-ins recorded matching your filters
                </p>
                <p className="text-xs text-[#666666]">
                  Use the QR Scanner page to check in arriving donors on campaign day.
                </p>
              </div>
            ) : (
              <>
                <div className="hidden overflow-x-auto md:block">
                  <table className="w-full border-collapse text-left text-xs">
                    <thead>
                      <tr className="border-b border-[#171717]/8 bg-[#FAF9F7] text-[10px] font-bold tracking-[0.12em] text-[#666666] uppercase">
                        <th className="px-6 py-3.5">Donor</th>
                        <th className="px-4 py-3.5">Reg Reference</th>
                        <th className="px-4 py-3.5">Ticket</th>
                        <th className="px-4 py-3.5">Assigned Slot</th>
                        <th className="px-4 py-3.5">Checked-in At</th>
                        <th className="px-4 py-3.5">Staff Identity</th>
                        <th className="px-6 py-3.5">Method</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[#171717]/8">
                      {items.map((item) => (
                        <tr key={item.checkInId} className="hover:bg-[#FAF9F7]/70">
                          <td className="px-6 py-3.5 font-semibold text-[#171717]">
                            {item.donorName}
                          </td>
                          <td className="px-4 py-3.5 font-mono font-semibold text-[#C8102E]">
                            {item.registrationReference}
                          </td>
                          <td className="px-4 py-3.5 font-mono text-[#4A4A4A]">
                            {item.ticketReference}
                          </td>
                          <td className="px-4 py-3.5 text-[#171717]">
                            {item.assignedSlotLabel || 'Unassigned'}
                          </td>
                          <td className="px-4 py-3.5 text-[#4A4A4A]">
                            {formatTimestamp(item.checkedInAt)}
                          </td>
                          <td className="px-4 py-3.5 text-[#171717]">
                            <span className="font-semibold">
                              {item.checkedInByName || item.checkedInByEmail}
                            </span>
                            {item.checkedInByName &&
                              item.checkedInByName !== item.checkedInByEmail ? (
                              <span className="block text-[11px] text-[#666666]">
                                {item.checkedInByEmail}
                              </span>
                            ) : null}
                          </td>
                          <td className="px-6 py-3.5">
                            <span className="rounded-full bg-[#FAF9F7] px-2.5 py-0.5 text-[10px] font-bold text-[#171717] ring-1 ring-[#171717]/10">
                              {item.checkInMethod}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="divide-y divide-[#171717]/8 md:hidden">
                  {items.map((item) => (
                    <div key={item.checkInId} className="space-y-1.5 p-4 text-xs">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-bold text-[#171717]">{item.donorName}</span>
                        <span className="font-mono font-semibold text-[#C8102E]">
                          {item.registrationReference}
                        </span>
                      </div>
                      <p className="text-[#4A4A4A]">
                        Slot: <strong>{item.assignedSlotLabel || 'Unassigned'}</strong>
                      </p>
                      <p className="text-[#666666]">
                        {formatTimestamp(item.checkedInAt)} · By{' '}
                        {item.checkedInByName || item.checkedInByEmail}
                      </p>
                    </div>
                  ))}
                </div>

                {totalPages > 1 ? (
                  <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[#171717]/8 px-4 py-3.5 text-xs text-[#666666] sm:px-6">
                    <span>
                      Page {pageIndex + 1} of {totalPages} ({data?.totalItems} matching)
                    </span>
                    <div className="flex gap-2">
                      <button
                        type="button"
                        disabled={pageIndex <= 0 || loading}
                        onClick={() => setPageIndex((p) => p - 1)}
                        className="inline-flex min-h-9 items-center gap-1 rounded-full border border-[#171717]/15 px-3 font-bold text-[#171717] disabled:opacity-45"
                      >
                        <ChevronLeft className="h-3.5 w-3.5" />
                        Prev
                      </button>
                      <button
                        type="button"
                        disabled={pageIndex + 1 >= totalPages || loading}
                        onClick={() => setPageIndex((p) => p + 1)}
                        className="inline-flex min-h-9 items-center gap-1 rounded-full border border-[#171717]/15 px-3 font-bold text-[#171717] disabled:opacity-45"
                      >
                        Next
                        <ChevronRight className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                ) : null}
              </>
            )}
          </section>
        </main>
      </div>
    </div>
  );
}
