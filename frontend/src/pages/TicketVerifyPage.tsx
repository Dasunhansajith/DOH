import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  HeartPulse,
  Lock,
  RefreshCw,
  ShieldAlert,
  ShieldCheck,
} from 'lucide-react';
import { TicketPassCard } from '@/features/donor-pass/TicketPassCard';
import { TicketVerificationSkeleton } from '@/features/donor-pass/TicketVerificationSkeleton';
import {
  TicketVerificationError,
  verifyDonorTicket,
  type TicketVerificationApiResponse,
} from '@/features/donor-pass/ticketApi';

type VerificationViewState =
  | { kind: 'loading' }
  | { kind: 'verified'; ticket: TicketVerificationApiResponse }
  | {
      kind: 'error';
      errorKind: 'MISSING_TOKEN' | 'INVALID' | 'RATE_LIMITED' | 'NETWORK';
      title: string;
      message: string;
    };

function readInitialTokenFromLocation(): string | null {
  if (typeof window === 'undefined') {
    return null;
  }
  const raw = new URLSearchParams(window.location.search).get('token');
  const trimmed = raw?.trim() ?? '';
  return trimmed.length > 0 ? trimmed : null;
}

export function TicketVerifyPage() {
  // Retain verification token solely in ephemeral component memory (never storage).
  const [token] = useState<string | null>(() => readInitialTokenFromLocation());
  const [attemptCount, setAttemptCount] = useState(0);
  const [viewState, setViewState] = useState<VerificationViewState>(() =>
    token
      ? { kind: 'loading' }
      : {
          kind: 'error',
          errorKind: 'MISSING_TOKEN',
          title: 'No Ticket Token Detected',
          message:
            'Open this page by scanning your official Drops of Hope 2027 QR ticket so we can verify your pass securely.',
        },
  );

  // Strip the raw token from the visible address bar before any verification request leaves the page.
  useEffect(() => {
    if (typeof window === 'undefined') {
      return;
    }
    if (window.location.search.includes('token=')) {
      window.history.replaceState(window.history.state, '', '/ticket/verify');
    }
  }, []);

  useEffect(() => {
    if (!token) {
      return;
    }

    let isActive = true;
    const controller = new AbortController();
    setViewState({ kind: 'loading' });

    verifyDonorTicket(token, controller.signal)
      .then((ticket) => {
        if (!isActive) return;
        setViewState({ kind: 'verified', ticket });
      })
      .catch((error: unknown) => {
        if (!isActive) return;
        if (error instanceof DOMException && error.name === 'AbortError') {
          return;
        }
        if (error instanceof TicketVerificationError) {
          if (error.kind === 'RATE_LIMITED') {
            setViewState({
              kind: 'error',
              errorKind: 'RATE_LIMITED',
              title: 'Verification Temporarily Paused',
              message:
                error.retryAfterSeconds != null
                  ? `${error.message} Please retry in about ${error.retryAfterSeconds}s.`
                  : error.message,
            });
            return;
          }
          if (error.kind === 'INVALID') {
            setViewState({
              kind: 'error',
              errorKind: 'INVALID',
              title: 'Unable to Verify Pass',
              message: error.message,
            });
            return;
          }
          setViewState({
            kind: 'error',
            errorKind: 'NETWORK',
            title: 'Connection Interrupted',
            message: error.message,
          });
          return;
        }

        setViewState({
          kind: 'error',
          errorKind: 'NETWORK',
          title: 'Verification Unavailable',
          message:
            'We could not complete pass verification right now. Please try again in a moment.',
        });
      });

    return () => {
      isActive = false;
      controller.abort();
    };
  }, [token, attemptCount]);

  const handleRetry = useCallback(() => {
    if (!token) return;
    setAttemptCount((count) => count + 1);
  }, [token]);

  return (
    <div className="relative flex min-h-dvh flex-col overflow-x-clip bg-gradient-to-b from-[#051510] via-[#072019] to-[#04120D] text-[#FAF9F7]">
      {/* Atmospheric emerald & mint ambient glows */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-40 left-1/2 h-[420px] w-[420px] -translate-x-1/2 rounded-full bg-emerald-400/12 blur-[120px]"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute right-[-10%] bottom-[-80px] h-[340px] w-[340px] rounded-full bg-teal-300/8 blur-[110px]"
      />

      {/* A. Header */}
      <header className="relative z-10 border-b border-emerald-200/10 bg-[#071D16]/70 pt-[env(safe-area-inset-top)] backdrop-blur-md">
        <div className="mx-auto flex w-full max-w-3xl items-center justify-between gap-4 px-4 py-4 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl border border-emerald-200/20 bg-white/95 p-1.5 shadow-sm">
              <img
                src="/assets/logos/drops-of-hope.png"
                alt="Drops of Hope"
                className="h-full w-full object-contain"
              />
            </div>
            <div>
              <p className="font-display text-sm font-extrabold tracking-[0.16em] text-[#FAF9F7] uppercase sm:text-base">
                DROPS OF HOPE
              </p>
              <div className="mt-0.5 flex items-center gap-1.5 text-[11px] font-semibold tracking-[0.18em] text-emerald-300 uppercase">
                <HeartPulse className="h-3.5 w-3.5 shrink-0 text-emerald-300" aria-hidden="true" />
                <span>2027 DIGITAL DONOR PASS</span>
              </div>
            </div>
          </div>

          <Link
            to="/"
            className="inline-flex min-h-11 items-center gap-1.5 rounded-full border border-emerald-200/20 bg-emerald-950/60 px-4 py-2 text-xs font-semibold text-emerald-100 transition hover:border-emerald-200/40 hover:bg-emerald-900/70 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-emerald-300"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            <span className="hidden sm:inline">Back to Home</span>
            <span className="sm:hidden">Home</span>
          </Link>
        </div>
      </header>

      {/* Main Content */}
      <section className="relative z-10 flex flex-1 flex-col items-center justify-center px-4 py-8 sm:px-6 sm:py-12">
        {viewState.kind === 'loading' ? <TicketVerificationSkeleton /> : null}

        {viewState.kind === 'verified' ? <TicketPassCard ticket={viewState.ticket} /> : null}

        {viewState.kind === 'error' ? (
          <div
            role="alert"
            className="mx-auto w-full max-w-md overflow-hidden rounded-[28px] border border-emerald-200/15 bg-[#FAF9F7] text-[#171717] shadow-[0_28px_75px_-24px_rgba(0,0,0,0.68)]"
          >
            <div className="bg-gradient-to-br from-[#2B171B] via-[#3A1B21] to-[#1D1114] px-6 py-7 text-[#FAF9F7] sm:px-8">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <p className="text-[11px] font-bold tracking-[0.2em] text-rose-200/80 uppercase">
                    PASS VERIFICATION
                  </p>
                  <h2 className="mt-1 font-display text-2xl font-extrabold tracking-[-0.02em] text-white">
                    {viewState.title}
                  </h2>
                </div>
                <span className="inline-flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border border-rose-300/25 bg-rose-400/15 text-rose-200">
                  <ShieldAlert className="h-6 w-6" aria-hidden="true" />
                </span>
              </div>
            </div>

            <div className="space-y-5 px-6 py-6 sm:px-8">
              <p className="text-sm leading-relaxed text-[#444444]">{viewState.message}</p>

              <div className="flex flex-col gap-3 sm:flex-row">
                {viewState.errorKind === 'NETWORK' && token ? (
                  <button
                    type="button"
                    onClick={handleRetry}
                    className="inline-flex min-h-11 flex-1 items-center justify-center gap-2 rounded-full bg-[#0E4A3A] px-5 py-2.5 text-sm font-bold text-white transition hover:bg-[#0B3B2E] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#0E4A3A]"
                  >
                    <RefreshCw className="h-4 w-4" aria-hidden="true" />
                    Try Again
                  </button>
                ) : null}

                <Link
                  to="/"
                  className="inline-flex min-h-11 flex-1 items-center justify-center gap-2 rounded-full border border-[#171717]/15 bg-white px-5 py-2.5 text-sm font-bold text-[#171717] transition hover:bg-[#171717]/5 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#0E4A3A]"
                >
                  <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                  Back to Home
                </Link>
              </div>
            </div>
          </div>
        ) : null}

        {/* Primary bottom navigation action on verified ticket view */}
        {viewState.kind === 'verified' ? (
          <div className="mt-6 flex justify-center">
            <Link
              to="/"
              className="inline-flex min-h-11 items-center gap-2 rounded-full border border-emerald-200/20 bg-emerald-950/55 px-6 py-2.5 text-sm font-semibold text-emerald-100 backdrop-blur-md transition hover:border-emerald-200/40 hover:bg-emerald-900/65 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-emerald-300"
            >
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
              Back to Home
            </Link>
          </div>
        ) : null}
      </section>

      {/* E. Footer */}
      <footer className="relative z-10 border-t border-emerald-200/10 bg-[#051610]/85 px-4 py-6 pb-[calc(1.5rem+env(safe-area-inset-bottom))] text-center backdrop-blur-md sm:px-6">
        <div className="mx-auto max-w-2xl space-y-2">
          <p className="font-display text-sm font-bold tracking-wide text-[#FAF9F7]">
            Every Drop Counts. Every Life Matters.
          </p>
          <p className="inline-flex items-center justify-center gap-1.5 text-xs text-emerald-100/75">
            <Lock className="h-3.5 w-3.5 text-emerald-300" aria-hidden="true" />
            Your personal information is protected.
          </p>
          <p className="flex items-center justify-center gap-1.5 text-[11px] text-emerald-200/55">
            <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
            Read-only QR verification &middot; FCSC &mdash; SLIIT
          </p>
        </div>
      </footer>
    </div>
  );
}

