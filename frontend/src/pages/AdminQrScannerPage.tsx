import { useCallback, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  AlertTriangle,
  CalendarClock,
  CheckCircle2,
  KeyRound,
  Loader2,
  LogOut,
  Menu,
  QrCode,
  RotateCcw,
  UserCheck,
} from 'lucide-react';
import { AdminApiError } from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import { AdminSidebar } from '@/features/admin/AdminSidebar';
import {
  CheckInApiError,
  confirmDonorCheckIn,
  verifyAdminQrTicket,
  type AdminCheckInConfirmResult,
  type AdminTicketScanVerifyResult,
  type CheckInMethod,
} from '@/features/admin/checkInApi';
import { QrCameraViewport } from '@/features/admin/scanner/QrCameraViewport';
import { parseQrTicketInput } from '@/features/admin/scanner/qrTokenParser';

function formatTimestamp(iso: string | null): string {
  if (!iso) return '—';
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return iso;
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Asia/Colombo',
  }).format(parsed);
}

export function AdminQrScannerPage() {
  const navigate = useNavigate();
  const { admin, signOut, markUnauthenticated } = useAdminAuth();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  const [scannerPaused, setScannerPaused] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [verifyError, setVerifyError] = useState<string | null>(null);
  const [verifiedDonor, setVerifiedDonor] = useState<AdminTicketScanVerifyResult | null>(null);
  const [activeMethod, setActiveMethod] = useState<CheckInMethod>('QR_SCAN');

  const verifyingRef = useRef(false);
  const confirmingRef = useRef(false);

  const [manualInput, setManualInput] = useState('');
  const [confirming, setConfirming] = useState(false);
  const [checkInError, setCheckInError] = useState<string | null>(null);
  const [checkedInResult, setCheckedInResult] = useState<AdminCheckInConfirmResult | null>(null);

  const handleApiError = useCallback(
    (err: unknown, setter: (msg: string) => void, fallback: string) => {
      if (err instanceof AdminApiError && err.code === 'UNAUTHORIZED') {
        markUnauthenticated();
        navigate('/admin/login', { replace: true });
        return;
      }
      setter(err instanceof Error ? err.message : fallback);
    },
    [markUnauthenticated, navigate],
  );

  const runVerification = useCallback(
    async (rawValue: string, method: CheckInMethod) => {
      if (verifyingRef.current) return;

      const parsed = parseQrTicketInput(rawValue);
      setScannerPaused(true);
      setVerifyError(null);
      setCheckInError(null);
      setCheckedInResult(null);
      setVerifiedDonor(null);
      setActiveMethod(method);

      if (!parsed.valid) {
        setVerifyError(parsed.message);
        return;
      }

      verifyingRef.current = true;
      setVerifying(true);

      try {
        const result = await verifyAdminQrTicket(parsed.submitValue);
        setVerifiedDonor(result);
      } catch (err) {
        handleApiError(err, setVerifyError, 'Unable to verify this QR ticket.');
      } finally {
        verifyingRef.current = false;
        setVerifying(false);
      }
    },
    [handleApiError],
  );

  const handleCameraDetected = useCallback(
    (rawValue: string) => {
      void runVerification(rawValue, 'QR_SCAN');
    },
    [runVerification],
  );

  const handleManualSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!manualInput.trim()) {
      setVerifyError('Please enter a ticket token, QR link, DOH-XXXXXXXX, or REG-XXXXXXXX code.');
      return;
    }
    void runVerification(manualInput.trim(), 'MANUAL_ENTRY');
  };

  const handleConfirmCheckIn = async () => {
    if (!verifiedDonor || confirmingRef.current) return;
    confirmingRef.current = true;
    setConfirming(true);
    setCheckInError(null);
    try {
      const confirmed = await confirmDonorCheckIn({
        registrationId: verifiedDonor.registrationId,
        ticketId: verifiedDonor.ticketId,
        checkInMethod: activeMethod,
      });
      setCheckedInResult(confirmed);
      setVerifiedDonor({
        ...verifiedDonor,
        registrationStatus: confirmed.registrationStatus,
        ticketStatus: 'CHECKED_IN',
        eligibleForCheckIn: false,
        alreadyCheckedIn: true,
        checkedInAt: confirmed.checkedInAt,
        checkedInByName: confirmed.checkedInByName,
        checkedInByEmail: confirmed.checkedInByEmail,
      });
    } catch (err) {
      if (err instanceof CheckInApiError && err.serverCode === 'ALREADY_CHECKED_IN') {
        const priorAt = err.details?.checkedInAt || null;
        const priorStaff = err.details?.checkedInByEmail || 'Admin Staff';
        setVerifiedDonor({
          ...verifiedDonor,
          eligibleForCheckIn: false,
          alreadyCheckedIn: true,
          checkedInAt: priorAt,
          checkedInByEmail: priorStaff,
        });
        setCheckInError(
          priorAt
            ? `Donor is already checked in (recorded at ${formatTimestamp(priorAt)} by ${priorStaff}).`
            : err.message,
        );
        return;
      }
      handleApiError(err, setCheckInError, 'Unable to confirm donor check-in.');
    } finally {
      confirmingRef.current = false;
      setConfirming(false);
    }
  };

  const handleScanNext = () => {
    setVerifiedDonor(null);
    setCheckedInResult(null);
    setVerifyError(null);
    setCheckInError(null);
    setManualInput('');
    setScannerPaused(false);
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
                  QR Ticket Scanner &amp; Check-in
                </h1>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-2 sm:gap-3">
              <Link
                to="/admin/check-ins"
                className="hidden min-h-11 items-center rounded-full border border-[#171717]/12 bg-white px-4 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E] sm:inline-flex"
              >
                Check-in History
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

        <main className="mx-auto w-full max-w-6xl flex-1 px-3.5 py-4 pb-[calc(2rem+env(safe-area-inset-bottom))] sm:px-6 sm:py-6 lg:px-8">
          <div className="grid grid-cols-1 gap-5 sm:gap-6 lg:grid-cols-12">
            {/* Left Column: Camera Viewport + Manual Ticket Entry Fallback */}
            <div className="min-w-0 space-y-5 sm:space-y-6 lg:col-span-7">
              <section className="rounded-2xl border border-[#171717]/10 bg-white p-4 shadow-[0_12px_32px_-24px_rgba(23,23,23,0.18)] sm:rounded-3xl sm:p-6">
                <div className="mb-3.5 flex items-center justify-between gap-2 sm:mb-4">
                  <div className="flex min-w-0 items-center gap-2.5">
                    <QrCode className="h-5 w-5 shrink-0 text-[#C8102E]" aria-hidden="true" />
                    <div className="min-w-0">
                      <h2 className="font-display text-base font-extrabold text-[#171717]">
                        Live Camera Scanner
                      </h2>
                      <p className="text-xs text-[#666666]">
                        Automatically pauses upon detection; never checks in without confirmation.
                      </p>
                    </div>
                  </div>
                </div>

                <QrCameraViewport
                  paused={scannerPaused || verifying}
                  onDetected={handleCameraDetected}
                  onScanAgain={handleScanNext}
                />
              </section>

              {/* Manual Fallback */}
              <section className="rounded-2xl border border-[#171717]/10 bg-white p-4 shadow-[0_12px_32px_-24px_rgba(23,23,23,0.18)] sm:rounded-3xl sm:p-6">
                <div className="flex items-center gap-2.5">
                  <KeyRound className="h-4 w-4 text-[#C8102E]" aria-hidden="true" />
                  <h2 className="font-display text-sm font-extrabold text-[#171717]">
                    Manual Ticket Code Fallback
                  </h2>
                </div>
                <p className="mt-1 text-xs text-[#666666]">
                  Enter ticket reference (<code>DOH-XXXXXXXX</code>), registration reference (
                  <code>REG-XXXXXXXX</code>), or paste a QR verification URL/token.
                </p>

                <form onSubmit={handleManualSubmit} className="mt-4 flex flex-col gap-2.5 sm:flex-row">
                  <label htmlFor="manual-ticket-code" className="sr-only">
                    Manual ticket reference or token
                  </label>
                  <input
                    id="manual-ticket-code"
                    type="text"
                    placeholder="e.g. DOH-A1B2C3D4 or REG-1234ABCD"
                    value={manualInput}
                    onChange={(e) => setManualInput(e.target.value)}
                    className="block min-h-12 flex-1 rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-3.5 text-base text-[#171717] placeholder:text-[#888888] focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-sm"
                  />
                  <button
                    type="submit"
                    disabled={verifying}
                    className="min-h-12 w-full rounded-xl bg-[#171717] px-5 text-xs font-bold text-white transition hover:bg-[#C8102E] disabled:opacity-50 sm:w-auto"
                  >
                    {verifying ? 'Verifying...' : 'Verify Ticket'}
                  </button>
                </form>
              </section>
            </div>

            {/* Right Column: Verified Donor Details & Confirm Check-in Action */}
            <div className="min-w-0 lg:col-span-5">
              <section className="rounded-2xl border border-[#171717]/10 bg-white p-5 shadow-[0_12px_32px_-24px_rgba(23,23,23,0.18)] sm:rounded-3xl sm:p-6 lg:sticky lg:top-24">
                <h2 className="font-display text-base font-extrabold text-[#171717]">
                  Verification &amp; Check-in Details
                </h2>

                {verifying ? (
                  <div className="flex flex-col items-center gap-3 py-14 text-xs font-semibold text-[#666666]">
                    <Loader2 className="h-7 w-7 animate-spin text-[#C8102E]" aria-hidden="true" />
                    <span>Validating ticket against campaign records...</span>
                  </div>
                ) : verifyError ? (
                  <div className="mt-4 space-y-4">
                    <div
                      role="alert"
                      className="flex items-start gap-3 rounded-2xl border border-[#C8102E]/25 bg-[#C8102E]/8 p-4 text-xs font-semibold text-[#991B1B]"
                    >
                      <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-[#C8102E]" />
                      <div>
                        <p className="font-bold">Ticket Verification Failed</p>
                        <p className="mt-1 font-normal">{verifyError}</p>
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={handleScanNext}
                      className="inline-flex min-h-12 w-full items-center justify-center gap-2 rounded-xl border border-[#171717]/15 bg-[#FAF9F7] text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
                    >
                      <RotateCcw className="h-4 w-4" aria-hidden="true" />
                      <span>Scan Again</span>
                    </button>
                  </div>
                ) : verifiedDonor ? (
                  <div className="mt-4 space-y-4">
                    {checkedInResult ? (
                      <div
                        role="status"
                        className="rounded-2xl border border-emerald-600/25 bg-emerald-50 p-4 text-xs text-emerald-950"
                      >
                        <div className="flex items-center gap-2 font-bold text-emerald-800">
                          <CheckCircle2 className="h-5 w-5 shrink-0" aria-hidden="true" />
                          <span>Donor Checked In Successfully</span>
                        </div>
                        <p className="mt-1.5 text-emerald-900">
                          Checked in at <strong>{formatTimestamp(checkedInResult.checkedInAt)}</strong>{' '}
                          by <strong>{checkedInResult.checkedInByName || checkedInResult.checkedInByEmail}</strong>.
                        </p>
                        <p className="mt-1 text-[11px] text-emerald-800">
                          Arrival check-in does not automatically mark blood donation completed.
                        </p>
                      </div>
                    ) : verifiedDonor.alreadyCheckedIn ? (
                      <div
                        role="alert"
                        className="rounded-2xl border border-amber-300 bg-amber-50 p-4 text-xs text-amber-950"
                      >
                        <div className="flex items-center gap-2 font-bold text-amber-800">
                          <AlertTriangle className="h-5 w-5 shrink-0" aria-hidden="true" />
                          <span>Donor Already Checked In</span>
                        </div>
                        <p className="mt-1.5">
                          Original check-in:{' '}
                          <strong>{formatTimestamp(verifiedDonor.checkedInAt)}</strong>
                          {verifiedDonor.checkedInByEmail
                            ? ` by ${verifiedDonor.checkedInByName || verifiedDonor.checkedInByEmail}`
                            : ''}
                          .
                        </p>
                      </div>
                    ) : !verifiedDonor.eligibleForCheckIn ? (
                      <div
                        role="alert"
                        className="flex items-start gap-2.5 rounded-2xl border border-[#C8102E]/25 bg-[#C8102E]/8 p-4 text-xs text-[#991B1B]"
                      >
                        <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-[#C8102E]" />
                        <span>{verifiedDonor.statusMessage}</span>
                      </div>
                    ) : null}

                    {/* Verified Donor Info */}
                    <div className="space-y-3 rounded-2xl border border-[#171717]/10 bg-[#FAF9F7] p-4 text-xs">
                      <div className="flex flex-wrap items-start justify-between gap-2 border-b border-[#171717]/8 pb-3">
                        <div className="min-w-0">
                          <p className="text-[10px] font-bold tracking-[0.14em] text-[#666666] uppercase">
                            Donor Full Name
                          </p>
                          <p className="mt-0.5 font-display text-base font-extrabold break-words text-[#171717]">
                            {verifiedDonor.donorFullName}
                          </p>
                        </div>
                        <span className="shrink-0 rounded-full bg-white px-2.5 py-1 text-[10px] font-bold text-[#171717] ring-1 ring-[#171717]/12">
                          {verifiedDonor.ticketStatus}
                        </span>
                      </div>

                      <div className="grid grid-cols-2 gap-3">
                        <div className="min-w-0">
                          <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                            Registration Ref
                          </p>
                          <p className="mt-0.5 font-mono font-bold break-all text-[#171717]">
                            {verifiedDonor.registrationReference}
                          </p>
                        </div>
                        <div className="min-w-0">
                          <p className="text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                            Ticket Ref
                          </p>
                          <p className="mt-0.5 font-mono font-bold break-all text-[#171717]">
                            {verifiedDonor.ticketReference}
                          </p>
                        </div>
                      </div>

                      <div className="border-t border-[#171717]/8 pt-3">
                        <div className="flex items-center gap-1.5 text-[10px] font-bold tracking-wider text-[#666666] uppercase">
                          <CalendarClock className="h-3.5 w-3.5 text-[#C8102E]" />
                          <span>Assigned Date &amp; Time Slot</span>
                        </div>
                        <p className="mt-1 font-bold text-[#171717]">
                          {verifiedDonor.eventDate || 'TBA'} ·{' '}
                          {verifiedDonor.assignedSlotLabel || verifiedDonor.registrationStatus}
                        </p>
                        {verifiedDonor.venue ? (
                          <p className="mt-0.5 text-[#666666]">{verifiedDonor.venue}</p>
                        ) : null}
                      </div>
                    </div>

                    {checkInError ? (
                      <p role="alert" className="text-xs font-semibold text-[#C8102E]">
                        {checkInError}
                      </p>
                    ) : null}

                    <div className="space-y-2.5 pt-1">
                      {verifiedDonor.eligibleForCheckIn && !checkedInResult ? (
                        <button
                          type="button"
                          disabled={confirming}
                          onClick={() => void handleConfirmCheckIn()}
                          className="inline-flex min-h-14 w-full items-center justify-center gap-2 rounded-2xl bg-[#C8102E] px-6 text-sm font-extrabold text-white shadow-sm transition hover:bg-[#a60d26] disabled:opacity-55"
                        >
                          <UserCheck className="h-5 w-5" aria-hidden="true" />
                          <span>{confirming ? 'Recording Check-in...' : 'Confirm Check-in'}</span>
                        </button>
                      ) : null}

                      <button
                        type="button"
                        onClick={handleScanNext}
                        className="inline-flex min-h-12 w-full items-center justify-center gap-2 rounded-2xl border border-[#171717]/15 bg-[#FAF9F7] px-5 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
                      >
                        <RotateCcw className="h-4 w-4" aria-hidden="true" />
                        <span>{checkedInResult ? 'Scan Next Donor' : 'Reset & Scan Another'}</span>
                      </button>
                    </div>
                  </div>
                ) : (
                  <div className="mt-4 rounded-2xl border border-dashed border-[#171717]/15 bg-[#FAF9F7] p-8 text-center text-xs text-[#666666]">
                    Scan a donor&apos;s official QR pass or enter their code manually to review
                    eligibility before check-in.
                  </div>
                )}
              </section>
            </div>
          </div>
        </main>
      </div>
    </div>
  );
}
