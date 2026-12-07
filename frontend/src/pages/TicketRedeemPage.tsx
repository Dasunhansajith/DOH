import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  Download,
  HeartPulse,
  Loader2,
  Lock,
  MailCheck,
  QrCode,
  ShieldAlert,
  ShieldCheck,
} from 'lucide-react';
import { TicketPassCard } from '@/features/donor-pass/TicketPassCard';
import {
  TicketVerificationError,
  redeemEmailQrTicket,
  type TicketRedemptionApiResponse,
} from '@/features/donor-pass/ticketApi';

function readInitialRedemptionCode(): string | null {
  if (typeof window === 'undefined') {
    return null;
  }
  const raw = new URLSearchParams(window.location.search).get('code');
  const trimmed = raw?.trim() ?? '';
  return trimmed.length > 0 ? trimmed : null;
}

export function TicketRedeemPage() {
  const [code] = useState<string | null>(() => readInitialRedemptionCode());
  const [emailInput, setEmailInput] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [redeemedTicket, setRedeemedTicket] = useState<TicketRedemptionApiResponse | null>(null);

  useEffect(() => {
    if (typeof window === 'undefined') {
      return;
    }
    if (window.location.search.includes('code=')) {
      window.history.replaceState(window.history.state, '', '/ticket/redeem');
    }
  }, []);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!code) return;

    const trimmedEmail = emailInput.trim();
    if (!trimmedEmail) {
      setErrorMessage('Please enter the email address you used when registering.');
      return;
    }

    setErrorMessage(null);
    setIsSubmitting(true);
    try {
      const response = await redeemEmailQrTicket(code, trimmedEmail);
      setRedeemedTicket(response);
    } catch (error) {
      if (error instanceof TicketVerificationError) {
        setErrorMessage(
          error.retryAfterSeconds != null
            ? `${error.message} Please retry in about ${error.retryAfterSeconds}s.`
            : error.message,
        );
      } else {
        setErrorMessage('Unable to unlock your QR ticket right now. Please try again shortly.');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleDownloadQrPass = () => {
    if (!redeemedTicket?.qrCodeDataUrl?.startsWith('data:image/png;base64,')) {
      return;
    }
    const base64Data = redeemedTicket.qrCodeDataUrl.slice('data:image/png;base64,'.length);
    const binaryString = window.atob(base64Data);
    const bytes = new Uint8Array(binaryString.length);
    for (let i = 0; i < binaryString.length; i += 1) {
      bytes[i] = binaryString.charCodeAt(i);
    }
    const blob = new Blob([bytes], { type: 'image/png' });
    const objectUrl = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = objectUrl;
    link.download = `drops-of-hope-2027-${redeemedTicket.ticketReference}.png`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(objectUrl);
  };

  return (
    <div className="relative flex min-h-dvh flex-col overflow-x-clip bg-gradient-to-b from-[#051510] via-[#072019] to-[#04120D] text-[#FAF9F7]">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-40 left-1/2 h-[420px] w-[420px] -translate-x-1/2 rounded-full bg-emerald-400/12 blur-[120px]"
      />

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
            className="inline-flex min-h-11 items-center gap-1.5 rounded-full border border-emerald-200/20 bg-emerald-950/60 px-4 py-2 text-xs font-semibold text-emerald-100 transition hover:border-emerald-200/40 hover:bg-emerald-900/70"
          >
            <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Home</span>
          </Link>
        </div>
      </header>

      <section className="relative z-10 flex flex-1 flex-col items-center justify-center px-4 py-8 pb-[calc(2rem+env(safe-area-inset-bottom))] sm:px-6 sm:py-12">
        {!code ? (
          <div
            role="alert"
            className="mx-auto w-full max-w-md overflow-hidden rounded-[28px] border border-emerald-200/15 bg-[#FAF9F7] p-7 text-[#171717] shadow-[0_28px_75px_-24px_rgba(0,0,0,0.68)] sm:p-8"
          >
            <div className="flex items-start gap-3">
              <ShieldAlert className="mt-0.5 h-6 w-6 shrink-0 text-[#C8102E]" aria-hidden="true" />
              <div className="space-y-2">
                <h2 className="font-display text-xl font-extrabold text-[#171717]">
                  No Redemption Code Provided
                </h2>
                <p className="text-sm leading-relaxed text-[#555555]">
                  Open this page directly from the one-time link inside your Drops of Hope
                  confirmation email.
                </p>
              </div>
            </div>
            <div className="mt-6">
              <Link
                to="/"
                className="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-full border border-[#171717]/15 bg-white px-5 py-2.5 text-sm font-bold text-[#171717] transition hover:bg-[#171717]/5"
              >
                <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                Back to Home
              </Link>
            </div>
          </div>
        ) : redeemedTicket ? (
          <div className="w-full max-w-md space-y-5">
            <TicketPassCard ticket={redeemedTicket} />

            {redeemedTicket.qrCodeDataUrl ? (
              <div className="rounded-[28px] border border-emerald-200/15 bg-[#FAF9F7] p-6 text-center text-[#171717] shadow-[0_24px_60px_-24px_rgba(0,0,0,0.6)]">
                <div className="inline-flex items-center gap-1.5 text-[11px] font-bold tracking-[0.18em] text-[#0E4A3A] uppercase">
                  <QrCode className="h-4 w-4" aria-hidden="true" />
                  YOUR SCANNABLE QR TICKET
                </div>
                <div className="mx-auto mt-4 w-fit rounded-2xl border border-[#171717]/10 bg-white p-3 shadow-xs">
                  <img
                    src={redeemedTicket.qrCodeDataUrl}
                    alt="Drops of Hope 2027 Official Donor QR Pass"
                    width={192}
                    height={192}
                    className="h-48 w-48 object-contain"
                  />
                </div>
                <p className="mt-3 text-xs leading-relaxed text-[#555555]">
                  Save this QR pass now — for security, the one-time email link has been
                  consumed and cannot be reopened.
                </p>
                <button
                  type="button"
                  onClick={handleDownloadQrPass}
                  className="mt-4 inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-full bg-[#0E4A3A] px-5 py-2.5 text-sm font-bold text-white transition hover:bg-[#0B3B2E]"
                >
                  <Download className="h-4 w-4" aria-hidden="true" />
                  Download QR Ticket
                </button>
              </div>
            ) : null}

            <div className="flex justify-center">
              <Link
                to="/"
                className="inline-flex min-h-11 items-center gap-2 rounded-full border border-emerald-200/20 bg-emerald-950/55 px-6 py-2.5 text-sm font-semibold text-emerald-100 backdrop-blur-md transition hover:border-emerald-200/40"
              >
                <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                Back to Home
              </Link>
            </div>
          </div>
        ) : (
          <div className="mx-auto w-full max-w-md overflow-hidden rounded-[28px] border border-emerald-200/15 bg-[#FAF9F7] text-[#171717] shadow-[0_28px_75px_-24px_rgba(0,0,0,0.68)]">
            <div className="bg-gradient-to-br from-[#0B3B2E] via-[#0E4A3A] to-[#082A20] px-6 py-7 text-[#FAF9F7] sm:px-8">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <p className="text-[11px] font-bold tracking-[0.2em] text-emerald-200/80 uppercase">
                    ONE-TIME PASS UNLOCK
                  </p>
                  <h1 className="mt-1 font-display text-2xl font-extrabold tracking-[-0.02em] text-white">
                    Confirm Your Email
                  </h1>
                </div>
                <span className="inline-flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border border-emerald-300/30 bg-emerald-400/15 text-emerald-200">
                  <MailCheck className="h-6 w-6" aria-hidden="true" />
                </span>
              </div>
              <p className="mt-2.5 text-xs leading-relaxed text-emerald-50/80 sm:text-sm">
                Enter your registered donor email address to unlock and download your personal
                Drops of Hope 2027 QR pass.
              </p>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4 px-6 py-6 sm:px-8" noValidate>
              <div>
                <label
                  htmlFor="donor-redemption-email"
                  className="block text-xs font-bold tracking-[0.14em] text-[#444444] uppercase"
                >
                  Registered Email Address
                </label>
                <input
                  id="donor-redemption-email"
                  type="email"
                  autoComplete="email"
                  required
                  value={emailInput}
                  onChange={(e) => setEmailInput(e.target.value)}
                  placeholder="name@example.com"
                  className="mt-2 block min-h-12 w-full rounded-xl border border-[#171717]/15 bg-white px-4 py-2.5 text-base text-[#171717] placeholder:text-[#999999] focus:border-[#0E4A3A] focus:outline-none sm:min-h-11 sm:text-sm"
                />
              </div>

              {errorMessage ? (
                <div
                  role="alert"
                  className="rounded-xl border border-rose-500/25 bg-rose-50 px-3.5 py-2.5 text-xs leading-relaxed text-rose-900"
                >
                  {errorMessage}
                </div>
              ) : null}

              <button
                type="submit"
                disabled={isSubmitting}
                className="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-full bg-[#0E4A3A] px-5 py-2.5 text-sm font-bold text-white transition hover:bg-[#0B3B2E] disabled:opacity-60"
              >
                {isSubmitting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    Unlocking QR Pass...
                  </>
                ) : (
                  <>
                    <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                    Unlock My QR Ticket
                  </>
                )}
              </button>
            </form>
          </div>
        )}
      </section>

      <footer className="relative z-10 border-t border-emerald-200/10 bg-[#051610]/85 px-4 py-6 text-center backdrop-blur-md sm:px-6">
        <div className="mx-auto max-w-2xl space-y-2">
          <p className="font-display text-sm font-bold tracking-wide text-[#FAF9F7]">
            Every Drop Counts. Every Life Matters.
          </p>
          <p className="inline-flex items-center justify-center gap-1.5 text-xs text-emerald-100/75">
            <Lock className="h-3.5 w-3.5 text-emerald-300" aria-hidden="true" />
            Your personal information is protected.
          </p>
        </div>
      </footer>
    </div>
  );
}

