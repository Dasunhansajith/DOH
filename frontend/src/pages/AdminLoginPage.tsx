import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import {
  AlertCircle,
  ArrowLeft,
  Eye,
  EyeOff,
  Loader2,
  Lock,
  ShieldCheck,
} from 'lucide-react';
import { AdminApiError, isLeadAdminRole } from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import { cn } from '@/utils/cn';

export function AdminLoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const prefersReducedMotion = useReducedMotion();
  const { admin, status, signIn } = useAdminAuth();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const resolvePostLoginRoute = (profile: typeof admin): string => {
    const requestedFrom =
      typeof (location.state as { from?: unknown } | null)?.from === 'string'
        ? ((location.state as { from: string }).from)
        : null;
    if (isLeadAdminRole(profile)) {
      if (
        requestedFrom &&
        requestedFrom.startsWith('/admin/') &&
        requestedFrom !== '/admin/login'
      ) {
        return requestedFrom;
      }
      return '/admin/dashboard';
    }
    if (requestedFrom === '/admin/scanner' || requestedFrom === '/admin/check-ins') {
      return requestedFrom;
    }
    return '/admin/scanner';
  };

  useEffect(() => {
    if (status === 'authenticated') {
      navigate(resolvePostLoginRoute(admin), { replace: true });
    }
  }, [status, admin, navigate, location.state]);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trimmedEmail = email.trim();
    if (!trimmedEmail || !password) {
      setErrorMessage('Please enter both your organizer email and password.');
      return;
    }

    setErrorMessage(null);
    setIsSubmitting(true);
    try {
      const profile = await signIn(trimmedEmail, password);
      setPassword('');
      navigate(resolvePostLoginRoute(profile), {
        replace: true,
      });
    } catch (err) {
      if (err instanceof AdminApiError) {
        setErrorMessage(err.message);
      } else {
        setErrorMessage('Unable to sign in right now. Please try again.');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="relative flex min-h-dvh flex-col justify-between overflow-x-clip bg-[#FAF9F7] text-[#171717]">
      {/* Subtle architectural accent background */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-36 right-[-10%] h-[380px] w-[380px] rounded-full bg-[#C8102E]/6 blur-[100px]"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -bottom-32 left-[-8%] h-[320px] w-[320px] rounded-full bg-[#171717]/5 blur-[90px]"
      />

      {/* Minimal Header */}
      <header className="relative z-10 mx-auto flex w-full max-w-5xl items-center justify-between gap-2 px-4 py-5 pt-[max(1.25rem,env(safe-area-inset-top))] sm:px-6">
        <Link
          to="/"
          className="inline-flex min-h-11 items-center gap-2 rounded-full border border-[#171717]/12 bg-white px-4 py-2 text-xs font-semibold text-[#171717] shadow-2xs transition hover:border-[#C8102E]/35 hover:text-[#C8102E] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#C8102E]"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Public Website</span>
        </Link>

        <span className="inline-flex items-center gap-1.5 text-[11px] font-bold tracking-[0.18em] text-[#666666] uppercase">
          <Lock className="h-3.5 w-3.5 text-[#C8102E]" aria-hidden="true" />
          Organizer Portal
        </span>
      </header>

      {/* Centered Login Card */}
      <main className="relative z-10 flex flex-1 items-center justify-center px-4 py-6 sm:px-6">
        <motion.div
          initial={prefersReducedMotion ? false : { opacity: 0, y: 16 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
          className="w-full max-w-md overflow-hidden rounded-[28px] border border-[#171717]/10 bg-white shadow-[0_24px_64px_-28px_rgba(23,23,23,0.16)]"
        >
          {/* Card Brand Strip */}
          <div className="border-b border-[#171717]/8 bg-[#FFFFFF] px-5 pt-7 pb-5 sm:px-9 sm:pt-8 sm:pb-6">
            <div className="flex items-center gap-3.5">
              <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border border-[#171717]/10 bg-[#FAF9F7] p-2">
                <img
                  src="/assets/logos/drops-of-hope.png"
                  alt="Drops of Hope"
                  className="h-full w-full object-contain"
                />
              </div>
              <div>
                <p className="text-[11px] font-bold tracking-[0.2em] text-[#C8102E] uppercase">
                  FCSC &mdash; SLIIT
                </p>
                <h1 className="font-display text-xl font-extrabold tracking-[-0.02em] text-[#171717] sm:text-2xl">
                  Drops of Hope 2027
                </h1>
              </div>
            </div>

            <div className="mt-5 space-y-1">
              <h2 className="font-display text-lg font-bold text-[#171717]">
                Organizer Sign In
              </h2>
              <p className="text-xs leading-relaxed text-[#666666] sm:text-sm">
                Sign in with your authorized organizer credentials to access the campaign
                operations dashboard.
              </p>
            </div>
          </div>

          {/* Login Form */}
          <form onSubmit={handleSubmit} noValidate className="space-y-5 px-5 py-6 sm:px-9 sm:py-7">
            <div>
              <label
                htmlFor="admin-email"
                className="block text-xs font-bold tracking-[0.14em] text-[#444444] uppercase"
              >
                Admin Email
              </label>
              <input
                id="admin-email"
                type="email"
                autoComplete="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="organizer@sliit.lk"
                disabled={isSubmitting}
                className={cn(
                  'mt-2 block min-h-12 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] px-4 py-2.5 text-base text-[#171717] placeholder:text-[#999999] transition focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-sm',
                )}
              />
            </div>

            <div>
              <label
                htmlFor="admin-password"
                className="block text-xs font-bold tracking-[0.14em] text-[#444444] uppercase"
              >
                Password
              </label>
              <div className="relative mt-2">
                <input
                  id="admin-password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter your password"
                  disabled={isSubmitting}
                  className="block min-h-12 w-full rounded-xl border border-[#171717]/15 bg-[#FAF9F7] py-2.5 pr-12 pl-4 text-base text-[#171717] placeholder:text-[#999999] transition focus:border-[#C8102E] focus:bg-white focus:outline-none sm:text-sm"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  className="absolute top-1/2 right-1.5 flex h-10 w-10 -translate-y-1/2 items-center justify-center rounded-lg text-[#666666] transition hover:bg-[#171717]/6 hover:text-[#171717] focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-[#C8102E]"
                >
                  {showPassword ? (
                    <EyeOff className="h-4 w-4" aria-hidden="true" />
                  ) : (
                    <Eye className="h-4 w-4" aria-hidden="true" />
                  )}
                </button>
              </div>
            </div>

            {errorMessage ? (
              <div
                role="alert"
                className="flex items-start gap-2.5 rounded-xl border border-[#C8102E]/25 bg-[#C8102E]/6 px-3.5 py-3 text-xs leading-relaxed text-[#991B1B]"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[#C8102E]" aria-hidden="true" />
                <span>{errorMessage}</span>
              </div>
            ) : null}

            <button
              type="submit"
              disabled={isSubmitting}
              className="inline-flex min-h-12 w-full items-center justify-center gap-2 rounded-full bg-[#C8102E] px-6 py-3 text-sm font-bold text-white shadow-[0_12px_28px_-14px_rgba(200,16,46,0.75)] transition hover:bg-[#A50D26] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#C8102E] disabled:opacity-60"
            >
              {isSubmitting ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                  <span>Signing In...</span>
                </>
              ) : (
                <>
                  <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                  <span>Sign In to Dashboard</span>
                </>
              )}
            </button>

            <p className="text-center text-[11px] leading-relaxed text-[#666666]">
              Restricted to authorized FCSC &mdash; SLIIT campaign administrators.
            </p>
          </form>
        </motion.div>
      </main>

      <footer className="relative z-10 px-4 py-5 pb-[calc(1.25rem+env(safe-area-inset-bottom))] text-center text-xs text-[#666666]">
        Drops of Hope 2027 &middot; Organized by Faculty of Computing Student Community (SLIIT)
      </footer>
    </div>
  );
}
