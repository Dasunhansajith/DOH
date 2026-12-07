import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  Calendar,
  CalendarClock,
  CheckCircle2,
  ExternalLink,
  History,
  LogOut,
  MapPin,
  Menu,
  QrCode,
  RefreshCw,
} from 'lucide-react';
import { AdminSidebar } from '@/features/admin/AdminSidebar';
import { AdminStatsCards } from '@/features/admin/AdminStatsCards';
import { RecentRegistrationsTable } from '@/features/admin/RecentRegistrationsTable';
import {
  AdminApiError,
  fetchAdminDashboardOverview,
  fetchAdminRecentRegistrations,
  type AdminDashboardOverview,
  type AdminRecentRegistrationsPage,
} from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import { cn } from '@/utils/cn';

function formatEventDate(eventDate: string | null): string {
  if (!eventDate) {
    return 'To Be Announced';
  }
  const parsed = new Date(`${eventDate}T00:00:00`);
  if (Number.isNaN(parsed.getTime())) {
    return eventDate;
  }
  return new Intl.DateTimeFormat('en-US', {
    weekday: 'short',
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  }).format(parsed);
}

export function AdminDashboardPage() {
  const navigate = useNavigate();
  const { admin, signOut, markUnauthenticated } = useAdminAuth();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [overview, setOverview] = useState<AdminDashboardOverview | null>(null);
  const [overviewLoading, setOverviewLoading] = useState(true);
  const [overviewError, setOverviewError] = useState<string | null>(null);

  const [recentPage, setRecentPage] = useState<AdminRecentRegistrationsPage | null>(null);
  const [recentLoading, setRecentLoading] = useState(true);
  const [recentError, setRecentError] = useState<string | null>(null);
  const [pageIndex, setPageIndex] = useState(0);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  const handleUnauthorized = useCallback(() => {
    markUnauthenticated();
    navigate('/admin/login', { replace: true });
  }, [markUnauthenticated, navigate]);

  const loadDashboardData = useCallback(
    async (targetPage: number) => {
      setOverviewLoading(true);
      setRecentLoading(true);
      setOverviewError(null);
      setRecentError(null);

      try {
        const [overviewResult, recentResult] = await Promise.allSettled([
          fetchAdminDashboardOverview(),
          fetchAdminRecentRegistrations(targetPage, 10),
        ]);

        if (overviewResult.status === 'fulfilled') {
          setOverview(overviewResult.value);
        } else {
          const err = overviewResult.reason;
          if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
            handleUnauthorized();
            return;
          }
          setOverviewError(
            err instanceof Error ? err.message : 'Unable to load campaign overview.',
          );
        }

        if (recentResult.status === 'fulfilled') {
          setRecentPage(recentResult.value);
        } else {
          const err = recentResult.reason;
          if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
            handleUnauthorized();
            return;
          }
          setRecentError(
            err instanceof Error ? err.message : 'Unable to load recent registrations.',
          );
        }
      } finally {
        setOverviewLoading(false);
        setRecentLoading(false);
      }
    },
    [handleUnauthorized],
  );

  useEffect(() => {
    void loadDashboardData(pageIndex);

    // Gentle visibility-aware refresh every 30s without excessive background polling
    const interval = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        void loadDashboardData(pageIndex);
      }
    }, 30_000);

    const handleFocus = () => {
      void loadDashboardData(pageIndex);
    };
    window.addEventListener('focus', handleFocus);

    return () => {
      window.clearInterval(interval);
      window.removeEventListener('focus', handleFocus);
    };
  }, [loadDashboardData, pageIndex]);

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
                  Organizer Overview
                </h1>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-2 sm:gap-3">
              <button
                type="button"
                onClick={() => void loadDashboardData(pageIndex)}
                disabled={overviewLoading || recentLoading}
                aria-label="Refresh overview"
                className="inline-flex min-h-11 items-center gap-2 rounded-full border border-[#171717]/12 bg-white px-3 py-2 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E] disabled:opacity-60 sm:px-4"
              >
                <RefreshCw
                  className={cn(
                    'h-3.5 w-3.5',
                    (overviewLoading || recentLoading) && 'animate-spin',
                  )}
                  aria-hidden="true"
                />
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

        {/* Dashboard Body */}
        <main className="mx-auto w-full max-w-7xl flex-1 space-y-6 px-4 py-6 pb-[calc(2rem+env(safe-area-inset-bottom))] sm:px-6 lg:px-8 lg:py-8">
          {/* Welcome & Event Overview Banner */}
          <section className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] lg:col-span-2">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <p className="text-[11px] font-bold tracking-[0.2em] text-[#C8102E] uppercase">
                    FCSC &mdash; SLIIT CAMPAIGN CONSOLE
                  </p>
                  <h2 className="mt-1 font-display text-2xl font-extrabold tracking-tight text-[#171717]">
                    Welcome back{admin ? `, ${admin.fullName}` : ''}
                  </h2>
                  <p className="mt-1.5 max-w-2xl text-sm text-[#666666]">
                    Live registration counts and campaign readiness metrics pulled directly from
                    the Drops of Hope database.
                  </p>
                </div>

                {overview ? (
                  <span
                    className={cn(
                      'inline-flex items-center rounded-full border px-3 py-1 text-xs font-bold',
                      overview.registrationOpen
                        ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
                        : 'border-amber-200 bg-amber-50 text-amber-800',
                    )}
                  >
                    Registration: {overview.registrationOpen ? 'Open' : 'Closed'}
                  </span>
                ) : null}
              </div>

              <div className="mt-5 grid grid-cols-1 gap-3 border-t border-[#171717]/8 pt-4 sm:grid-cols-3">
                <div className="flex items-start gap-2.5">
                  <Calendar className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
                  <div>
                    <p className="text-[10px] font-bold tracking-[0.16em] text-[#666666] uppercase">
                      Event Date
                    </p>
                    <p className="mt-0.5 text-sm font-semibold text-[#171717]">
                      {overview ? formatEventDate(overview.eventDate) : 'Loading...'}
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-2.5">
                  <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
                  <div>
                    <p className="text-[10px] font-bold tracking-[0.16em] text-[#666666] uppercase">
                      Venue
                    </p>
                    <p className="mt-0.5 text-sm font-semibold text-[#171717]">
                      {overview ? overview.venue || 'To Be Announced' : 'Loading...'}
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-2.5">
                  <CalendarClock
                    className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]"
                    aria-hidden="true"
                  />
                  <div>
                    <p className="text-[10px] font-bold tracking-[0.16em] text-[#666666] uppercase">
                      Active Time Slots
                    </p>
                    <p className="mt-0.5 text-sm font-semibold text-[#171717]">
                      {overview
                        ? overview.activeTimeSlotCount === 0
                          ? 'Not Configured'
                          : `${overview.activeTimeSlotCount} windows (${overview.totalSlotAllocated}/${overview.totalSlotCapacity} used)`
                        : 'Loading...'}
                    </p>
                  </div>
                </div>
              </div>
            </div>

            {/* Quick Actions */}
            <div className="flex flex-col justify-between rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)]">
              <div>
                <h2 className="font-display text-base font-extrabold text-[#171717]">
                  Quick Actions
                </h2>
                <p className="mt-1 text-xs text-[#666666]">
                  Operational shortcuts for campaign coordinators.
                </p>
              </div>

              <div className="mt-4 space-y-2.5">
                <Link
                  to="/register"
                  className="flex min-h-11 items-center justify-between rounded-xl border border-[#171717]/12 bg-[#FAF9F7] px-4 py-2.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
                >
                  <span>Open Donor Registration Page</span>
                  <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>

                <Link
                  to="/admin/scanner"
                  className="flex min-h-11 items-center justify-between rounded-xl bg-[#C8102E] px-4 py-2.5 text-xs font-bold text-white shadow-xs transition hover:bg-[#a60d26]"
                >
                  <span className="flex items-center gap-2">
                    <QrCode className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Launch QR Check-in Scanner</span>
                  </span>
                  <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>

                <Link
                  to="/admin/check-ins"
                  className="flex min-h-11 items-center justify-between rounded-xl border border-[#171717]/12 bg-[#FAF9F7] px-4 py-2.5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
                >
                  <span className="flex items-center gap-2">
                    <History className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
                    <span>View Check-in History</span>
                  </span>
                  <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                </Link>
              </div>
            </div>
          </section>

          {overviewError ? (
            <div
              role="alert"
              className="flex items-center justify-between gap-3 rounded-2xl border border-[#C8102E]/25 bg-[#C8102E]/6 px-5 py-4 text-sm text-[#991B1B]"
            >
              <div className="flex items-center gap-2.5">
                <AlertCircle className="h-5 w-5 shrink-0 text-[#C8102E]" aria-hidden="true" />
                <span>{overviewError}</span>
              </div>
              <button
                type="button"
                onClick={() => void loadDashboardData(pageIndex)}
                className="shrink-0 rounded-full bg-white px-3.5 py-1.5 text-xs font-bold text-[#171717] shadow-2xs"
              >
                Retry
              </button>
            </div>
          ) : null}

          {/* Operational Readiness Prompt when schedule/slots/registration need setup */}
          {overview && (!overview.registrationOpen || overview.activeTimeSlotCount === 0) ? (
            <section
              role="status"
              className="flex flex-col justify-between gap-4 rounded-2xl border border-amber-300/70 bg-amber-50/90 p-5 text-amber-950 sm:flex-row sm:items-center"
            >
              <div className="space-y-1">
                <p className="text-[11px] font-bold tracking-[0.16em] text-amber-800 uppercase">
                  Campaign Setup Status
                </p>
                <p className="text-sm font-bold text-[#171717]">
                  {overview.activeTimeSlotCount === 0
                    ? 'Event date, venue, and time slots have not been activated yet.'
                    : 'Time slots are configured, but public donor registration is currently closed.'}
                </p>
                <p className="text-xs text-amber-900">
                  Use Time Slots to configure event date, time, venue, generate 30-minute windows,
                  confirm schedule, and open donor registration.
                </p>
              </div>
              <div className="flex shrink-0 flex-wrap gap-2.5">
                <Link
                  to="/admin/slots"
                  className="inline-flex min-h-10 items-center gap-2 rounded-full bg-[#C8102E] px-4 text-xs font-bold text-white transition hover:bg-[#A50D26]"
                >
                  <CalendarClock className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Configure Event &amp; Slots</span>
                </Link>
                <Link
                  to="/admin/settings"
                  className="inline-flex min-h-10 items-center rounded-full border border-amber-800/25 bg-white px-4 text-xs font-bold text-[#171717] transition hover:border-[#C8102E] hover:text-[#C8102E]"
                >
                  <span>Registration Settings</span>
                </Link>
              </div>
            </section>
          ) : null}

          {/* Statistics Cards */}
          <AdminStatsCards overview={overview} isLoading={overviewLoading} />

          {/* Live Check-in Analytics: By Time Slot + Recent Check-ins */}
          {overview &&
          (overview.slotCheckInBreakdown.length > 0 || overview.recentCheckIns.length > 0) ? (
            <section className="grid grid-cols-1 gap-6 lg:grid-cols-12">
              <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] lg:col-span-6">
                <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 pb-3">
                  <div>
                    <h2 className="font-display text-sm font-extrabold text-[#171717]">
                      Check-ins by Time Slot
                    </h2>
                    <p className="text-xs text-[#666666]">
                      Arrivals vs assigned donors for each active slot
                    </p>
                  </div>
                  <Link
                    to="/admin/slots"
                    className="text-xs font-bold text-[#C8102E] hover:underline"
                  >
                    Manage Slots &rarr;
                  </Link>
                </div>

                {overview.slotCheckInBreakdown.length === 0 ? (
                  <p className="py-6 text-xs text-[#666666]">No active time slots configured.</p>
                ) : (
                  <div className="mt-4 space-y-3">
                    {overview.slotCheckInBreakdown.map((item) => {
                      const pct =
                        item.assignedCount > 0
                          ? Math.min(
                              100,
                              Math.round((item.checkedInCount / item.assignedCount) * 100),
                            )
                          : 0;
                      return (
                        <div key={item.slotId} className="space-y-1 text-xs">
                          <div className="flex items-center justify-between font-semibold">
                            <span className="text-[#171717]">
                              {item.slotLabel || 'Slot Window'}
                            </span>
                            <span className="font-mono text-[#171717]">
                              {item.checkedInCount} / {item.assignedCount} checked in
                            </span>
                          </div>
                          <div className="h-2 w-full overflow-hidden rounded-full bg-[#FAF9F7]">
                            <div
                              className="h-full rounded-full bg-emerald-600 transition-all"
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>

              <div className="rounded-2xl border border-[#171717]/10 bg-white p-6 shadow-[0_10px_28px_-22px_rgba(23,23,23,0.18)] lg:col-span-6">
                <div className="flex items-center justify-between gap-2 border-b border-[#171717]/8 pb-3">
                  <div>
                    <h2 className="font-display text-sm font-extrabold text-[#171717]">
                      Recent Check-ins
                    </h2>
                    <p className="text-xs text-[#666666]">
                      Latest donors checked in via QR Scanner
                    </p>
                  </div>
                  <Link
                    to="/admin/check-ins"
                    className="text-xs font-bold text-[#C8102E] hover:underline"
                  >
                    View All &rarr;
                  </Link>
                </div>

                {overview.recentCheckIns.length === 0 ? (
                  <div className="flex flex-col items-center gap-2 py-8 text-center text-xs text-[#666666]">
                    <CheckCircle2 className="h-5 w-5 text-[#999999]" aria-hidden="true" />
                    <span>No donor check-ins recorded yet.</span>
                  </div>
                ) : (
                  <div className="mt-3 divide-y divide-[#171717]/8">
                    {overview.recentCheckIns.map((ci) => (
                      <div
                        key={ci.checkInId}
                        className="flex items-center justify-between gap-3 py-2.5 text-xs"
                      >
                        <div className="min-w-0">
                          <p className="truncate font-bold text-[#171717]">{ci.donorName}</p>
                          <p className="text-[11px] text-[#666666]">
                            <span className="font-mono text-[#C8102E]">
                              {ci.registrationReference}
                            </span>{' '}
                            · {ci.slotLabel || 'Assigned Slot'}
                          </p>
                        </div>
                        <div className="shrink-0 text-right text-[11px] text-[#666666]">
                          <p className="font-semibold text-emerald-700">Checked In</p>
                          <p>{ci.checkedInByName || ci.checkedInByEmail}</p>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </section>
          ) : null}

          {/* Recent Donor Registrations */}
          <RecentRegistrationsTable
            data={recentPage}
            isLoading={recentLoading}
            errorMessage={recentError}
            onRetry={() => void loadDashboardData(pageIndex)}
            onPageChange={(nextPage) => setPageIndex(nextPage)}
          />
        </main>
      </div>
    </div>
  );
}
