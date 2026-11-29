import { HeartPulse, ShieldCheck } from 'lucide-react';
import { motion, useReducedMotion } from 'framer-motion';

export function TicketVerificationSkeleton() {
  const prefersReducedMotion = useReducedMotion();

  return (
    <div
      role="status"
      aria-live="polite"
      className="mx-auto w-full max-w-md overflow-hidden rounded-[28px] border border-emerald-200/15 bg-[#0B2B21]/85 shadow-[0_28px_70px_-24px_rgba(0,0,0,0.65)] backdrop-blur-xl"
    >
      <div className="border-b border-emerald-200/12 px-6 pt-8 pb-7 text-center sm:px-8">
        <div className="relative mx-auto mb-5 flex h-16 w-16 items-center justify-center rounded-2xl border border-emerald-300/25 bg-emerald-400/10 text-emerald-300">
          {!prefersReducedMotion ? (
            <motion.span
              aria-hidden="true"
              className="absolute inset-0 rounded-2xl border border-emerald-300/35"
              animate={{ scale: [1, 1.18, 1], opacity: [0.65, 0, 0.65] }}
              transition={{ duration: 1.8, repeat: Number.POSITIVE_INFINITY, ease: 'easeInOut' }}
            />
          ) : null}
          <div className="relative flex items-center justify-center">
            <ShieldCheck className="h-8 w-8 text-emerald-300" aria-hidden="true" />
            <HeartPulse
              className="absolute -right-2 -bottom-1.5 h-4 w-4 rounded-full bg-[#0B2B21] p-0.5 text-emerald-200"
              aria-hidden="true"
            />
          </div>
        </div>

        <p className="text-[11px] font-bold tracking-[0.22em] text-emerald-300/90 uppercase">
          CRYPTOGRAPHIC PASS CHECK
        </p>
        <h2 className="mt-2 font-display text-2xl font-bold tracking-[-0.02em] text-[#FAF9F7]">
          Verifying Your Ticket...
        </h2>
        <p className="mt-1.5 text-xs leading-relaxed text-emerald-100/70 sm:text-sm">
          Validating pass authenticity securely with Drops of Hope.
        </p>

        <div className="mx-auto mt-5 h-1.5 w-full max-w-xs overflow-hidden rounded-full bg-emerald-950/90">
          {prefersReducedMotion ? (
            <div className="h-full w-2/3 rounded-full bg-emerald-400/80" />
          ) : (
            <motion.div
              className="h-full w-1/2 rounded-full bg-gradient-to-r from-emerald-400/40 via-emerald-300 to-teal-300/40"
              animate={{ x: ['-100%', '220%'] }}
              transition={{ duration: 1.35, repeat: Number.POSITIVE_INFINITY, ease: 'easeInOut' }}
            />
          )}
        </div>
      </div>

      {/* Responsive ticket skeleton rows */}
      <div className="space-y-4 bg-[#FAF9F7]/98 px-6 py-6 sm:px-8">
        <div className="flex items-center justify-between border-b border-[#171717]/8 pb-4">
          <div className="h-3 w-24 rounded-full bg-[#171717]/10" />
          <div className="h-5 w-28 rounded-full bg-emerald-900/12" />
        </div>
        <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
          <div className="space-y-2 rounded-2xl border border-[#171717]/8 bg-white p-3.5">
            <div className="h-2.5 w-16 rounded-full bg-[#171717]/10" />
            <div className="h-4 w-28 rounded-full bg-[#171717]/15" />
          </div>
          <div className="space-y-2 rounded-2xl border border-[#171717]/8 bg-white p-3.5">
            <div className="h-2.5 w-20 rounded-full bg-[#171717]/10" />
            <div className="h-4 w-24 rounded-full bg-[#171717]/15" />
          </div>
          <div className="space-y-2 rounded-2xl border border-[#171717]/8 bg-white p-3.5 sm:col-span-2">
            <div className="h-2.5 w-24 rounded-full bg-[#171717]/10" />
            <div className="h-4 w-44 rounded-full bg-[#171717]/15" />
          </div>
        </div>
      </div>
    </div>
  );
}

