import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { ArrowRight } from 'lucide-react';
import { buttonBaseClass, buttonSizes, buttonVariants } from '@/components/common/Button';
import { Container } from '@/components/common/Container';
import { CAMPAIGN_CONFIG } from '@/data/campaignConfig';
import {
  formatPublicEventDate,
  formatPublicTimeWindow,
} from '@/features/public/publicEventApi';
import { usePublicEvent } from '@/features/public/PublicEventContext';
import { useGsapContext } from '@/hooks/useGsapContext';
import { useIsIntroActive } from '@/hooks/useIntroState';
import { cn } from '@/utils/cn';

gsap.registerPlugin(ScrollTrigger);

/**
 * Full-width editorial PQRST ECG path trace spanning a 1200x160 coordinate canvas.
 * Connects the campaign announcement above with event details below.
 */
const ECG_WAVEFORM_PATH =
  'M 0 88 L 190 88 Q 204 88 214 78 Q 224 68 234 88 L 268 88 L 278 102 L 292 22 L 306 138 L 318 88 L 348 88 Q 368 62 390 88 L 535 88 Q 550 88 560 76 Q 570 64 580 88 L 608 88 L 620 108 L 636 12 L 652 146 L 666 88 L 698 88 Q 722 56 748 88 L 895 88 Q 908 88 916 80 Q 924 72 932 88 L 958 88 L 966 98 L 976 42 L 986 122 L 996 88 L 1020 88 Q 1038 70 1056 88 L 1200 88';

type CountdownState =
  | { status: 'unconfirmed' }
  | { status: 'expired' }
  | {
      status: 'active';
      days: number;
      hours: number;
      minutes: number;
      seconds: number;
    };

function computeCountdownState(targetIso: string | null, nowMs: number): CountdownState {
  if (!targetIso) return { status: 'unconfirmed' };

  const targetMs = Date.parse(targetIso);
  if (!Number.isFinite(targetMs)) {
    return { status: 'unconfirmed' };
  }

  const diffMs = targetMs - nowMs;
  if (diffMs <= 0) {
    return { status: 'expired' };
  }

  const totalSeconds = Math.floor(diffMs / 1000);
  const days = Math.floor(totalSeconds / 86400);
  const hours = Math.floor((totalSeconds % 86400) / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;

  return { status: 'active', days, hours, minutes, seconds };
}

function padTwo(value: number): string {
  return String(value).padStart(2, '0');
}

function useEventCountdown(targetIso: string | null): CountdownState {
  const [state, setState] = useState<CountdownState>(() =>
    computeCountdownState(targetIso, Date.now()),
  );

  useEffect(() => {
    const update = () => {
      setState(computeCountdownState(targetIso, Date.now()));
    };

    update();

    if (!targetIso) return;
    const targetMs = Date.parse(targetIso);
    if (!Number.isFinite(targetMs) || targetMs <= Date.now()) return;

    const timerId = window.setInterval(update, 1000);
    return () => window.clearInterval(timerId);
  }, [targetIso]);

  return state;
}

export function EventDetailsSection() {
  const sectionRef = useRef<HTMLElement>(null);
  const ecgDrawPathRef = useRef<SVGPathElement>(null);
  const ecgPulseTracerRef = useRef<SVGPathElement>(null);
  const ecgGlowAuraRef = useRef<SVGPathElement>(null);

  const isIntroActive = useIsIntroActive();
  const { event: liveEvent } = usePublicEvent();

  const effectiveTargetIso = liveEvent
    ? liveEvent.countdownTargetIso
    : CAMPAIGN_CONFIG.eventDateIso;
  const countdown = useEventCountdown(effectiveTargetIso);

  const dateDisplay = liveEvent
    ? formatPublicEventDate(liveEvent.eventDate, liveEvent.timeZone)
    : CAMPAIGN_CONFIG.eventDateLabel;
  const timeDisplay = liveEvent
    ? formatPublicTimeWindow(liveEvent.startTime, liveEvent.endTime)
    : CAMPAIGN_CONFIG.timeWindowLabel;
  const venueDisplay = liveEvent
    ? liveEvent.venue?.trim() || 'To Be Announced'
    : CAMPAIGN_CONFIG.venueLabel;
  const venueAddressDisplay =
    liveEvent?.venueAddress && liveEvent.venueAddress.trim() !== venueDisplay
      ? liveEvent.venueAddress.trim()
      : null;

  const eventColumns = [
    { label: 'DATE', value: dateDisplay, subValue: null },
    { label: 'TIME', value: timeDisplay, subValue: null },
    { label: 'VENUE', value: venueDisplay, subValue: venueAddressDisplay },
  ] as const;

  useGsapContext(
    sectionRef,
    () => {
      if (isIntroActive || !sectionRef.current) return;

      const drawPath = ecgDrawPathRef.current;
      const pulseTracer = ecgPulseTracerRef.current;
      const glowAura = ecgGlowAuraRef.current;

      let totalLength = 1600;
      if (drawPath) {
        totalLength = drawPath.getTotalLength();
        gsap.set(drawPath, {
          strokeDasharray: totalLength,
          strokeDashoffset: totalLength,
        });
      }

      if (glowAura) {
        gsap.set(glowAura, {
          strokeDasharray: totalLength,
          strokeDashoffset: totalLength,
          opacity: 0,
        });
      }

      if (pulseTracer) {
        gsap.set(pulseTracer, {
          strokeDasharray: `140 ${totalLength + 160}`,
          strokeDashoffset: 160,
          opacity: 0,
        });
      }

      const tl = gsap.timeline({
        scrollTrigger: {
          trigger: sectionRef.current,
          start: 'top 82%',
          once: true,
        },
      });

      // 1. Editorial heading reveal
      tl.from('.pulse-heading-reveal', {
        y: 18,
        opacity: 0,
        duration: 0.55,
        stagger: 0.06,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
      });

      // 2. Progressive ECG heartbeat line draw
      if (drawPath) {
        tl.to(
          drawPath,
          {
            strokeDashoffset: 0,
            duration: 1.25,
            ease: 'power2.inOut',
          },
          '-=0.3',
        );
      }

      if (glowAura) {
        tl.to(
          glowAura,
          {
            strokeDashoffset: 0,
            opacity: 0.38,
            duration: 1.25,
            ease: 'power2.inOut',
          },
          '<',
        );
      }

      // 3. Staggered 3-column event information & bottom bar reveal
      tl.from(
        '.pulse-info-col',
        {
          y: 14,
          opacity: 0,
          duration: 0.45,
          stagger: 0.06,
          ease: 'power2.out',
          clearProps: 'transform,opacity',
        },
        '-=0.65',
      ).from(
        '.pulse-footer-reveal',
        {
          y: 12,
          opacity: 0,
          duration: 0.45,
          stagger: 0.06,
          ease: 'power2.out',
          clearProps: 'transform,opacity',
        },
        '-=0.4',
      );

      // 4. Subtle continuous living heartbeat pulse after initial draw
      if (pulseTracer) {
        tl.set(pulseTracer, { opacity: 0.92 }).fromTo(
          pulseTracer,
          { strokeDashoffset: 160 },
          {
            strokeDashoffset: -(totalLength + 160),
            duration: 2.6,
            ease: 'power1.inOut',
            repeat: -1,
            repeatDelay: 0.85,
          },
        );
      }

      if (glowAura) {
        tl.to(
          glowAura,
          {
            opacity: 0.62,
            duration: 1.3,
            ease: 'sine.inOut',
            repeat: -1,
            yoyo: true,
          },
          '<',
        );
      }

      ScrollTrigger.refresh();
    },
    [isIntroActive],
  );

  return (
    <section
      ref={sectionRef}
      id="event-details"
      aria-labelledby="event-details-heading"
      className="relative scroll-mt-14 overflow-hidden bg-[#101014] py-14 text-white sm:scroll-mt-16 sm:py-16 lg:flex lg:min-h-[calc(100svh-4rem)] lg:items-center lg:py-12"
    >
      {/* Subtle atmospheric crimson luminance behind ECG centerpiece */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute top-[45%] left-1/2 h-[300px] w-[760px] -translate-x-1/2 -translate-y-1/2 rounded-full bg-[radial-gradient(ellipse_at_center,rgba(200,16,46,0.13)_0%,rgba(225,29,72,0.04)_42%,transparent_72%)] blur-2xl"
      />

      <Container className="relative z-10">
        {/* Top Announcement Header */}
        <div className="max-w-4xl">
          <p className="pulse-heading-reveal text-xs font-bold tracking-[0.26em] text-[#E11D48] uppercase">
            DROPS OF HOPE / 2027
          </p>

          <h2
            id="event-details-heading"
            className="pulse-heading-reveal mt-3 font-display text-3xl leading-[0.98] font-extrabold tracking-[-0.03em] text-white uppercase sm:text-5xl lg:text-[3.25rem] xl:text-[3.75rem]"
          >
            <span className="block">A NEW YEAR.</span>
            <span className="mt-1 block text-[#C8102E]">A NEW HEARTBEAT.</span>
          </h2>

          <p className="pulse-heading-reveal mt-3.5 max-w-xl text-sm leading-relaxed text-[#B4B4B8] sm:text-base">
            A new year. Another opportunity to give. Be part of the next Drops of Hope blood
            donation campaign.
          </p>
        </div>

        {/* Living ECG Heartbeat Centerpiece */}
        <div
          aria-hidden="true"
          className="relative my-7 w-full overflow-x-clip sm:my-9 lg:my-8"
        >
          {/* Subtle quiet monitor grid reference line */}
          <div className="pointer-events-none absolute inset-x-0 top-[55%] h-px bg-white/[0.05]" />

          <svg
            viewBox="0 0 1200 160"
            preserveAspectRatio="none"
            className="h-[88px] w-full overflow-visible sm:h-[108px] lg:h-[118px]"
          >
            <defs>
              <linearGradient id="pulse-ecg-gradient" x1="0%" y1="0%" x2="100%" y2="0%">
                <stop offset="0%" stopColor="#C8102E" stopOpacity="0.25" />
                <stop offset="18%" stopColor="#C8102E" stopOpacity="0.9" />
                <stop offset="53%" stopColor="#E11D48" stopOpacity="1" />
                <stop offset="85%" stopColor="#C8102E" stopOpacity="0.85" />
                <stop offset="100%" stopColor="#C8102E" stopOpacity="0.25" />
              </linearGradient>

              <filter id="pulse-ecg-glow" x="-10%" y="-40%" width="120%" height="180%">
                <feGaussianBlur stdDeviation="4" result="blur" />
                <feMerge>
                  <feMergeNode in="blur" />
                  <feMergeNode in="SourceGraphic" />
                </feMerge>
              </filter>
            </defs>

            {/* Quiet baseline trace */}
            <path
              d={ECG_WAVEFORM_PATH}
              fill="none"
              stroke="rgba(200, 16, 46, 0.16)"
              strokeWidth="1.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              vectorEffect="non-scaling-stroke"
            />

            {/* Soft crimson glow aura underneath primary trace */}
            <path
              ref={ecgGlowAuraRef}
              d={ECG_WAVEFORM_PATH}
              fill="none"
              stroke="#E11D48"
              strokeWidth="4.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              vectorEffect="non-scaling-stroke"
              filter="url(#pulse-ecg-glow)"
              opacity="0.35"
            />

            {/* Primary drawn ECG trace */}
            <path
              ref={ecgDrawPathRef}
              d={ECG_WAVEFORM_PATH}
              fill="none"
              stroke="url(#pulse-ecg-gradient)"
              strokeWidth="2.25"
              strokeLinecap="round"
              strokeLinejoin="round"
              vectorEffect="non-scaling-stroke"
            />

            {/* Traveling subtle pulse highlight */}
            <path
              ref={ecgPulseTracerRef}
              d={ECG_WAVEFORM_PATH}
              fill="none"
              stroke="#FFFFFF"
              strokeWidth="2.4"
              strokeLinecap="round"
              strokeLinejoin="round"
              vectorEffect="non-scaling-stroke"
              opacity="0"
              style={{ filter: 'drop-shadow(0 0 6px rgba(225, 29, 72, 0.9))' }}
            />
          </svg>
        </div>

        {/* Three Minimal Editorial Event Information Columns */}
        <div className="grid grid-cols-1 gap-6 sm:grid-cols-3 lg:gap-12">
          {eventColumns.map((col) => (
            <div key={col.label} className="pulse-info-col border-t border-white/15 pt-4">
              <p className="text-[11px] font-bold tracking-[0.24em] text-[#B4B4B8] uppercase">
                {col.label}
              </p>
              <p className="mt-1.5 font-display text-lg font-semibold tracking-tight text-white sm:text-xl lg:text-[1.35rem]">
                {col.value}
              </p>
              {col.subValue ? (
                <p className="mt-1 text-xs leading-relaxed text-[#B4B4B8]">{col.subValue}</p>
              ) : null}
            </div>
          ))}
        </div>

        {/* Subtle Organizer Credit */}
        <p className="pulse-footer-reveal mt-5 text-[11px] font-medium tracking-[0.16em] text-[#B4B4B8] uppercase">
          Organized by FCSC — SLIIT
        </p>

        {/* Bottom Bar: Countdown + Register Now CTA */}
        <div className="pulse-footer-reveal mt-6 flex flex-col items-stretch justify-between gap-6 border-t border-white/12 pt-6 sm:flex-row sm:items-end">
          <div>
            <p className="text-[11px] font-bold tracking-[0.24em] text-[#E11D48] uppercase">
              COUNTDOWN TO HOPE
            </p>

            {countdown.status === 'active' ? (
              <div
                aria-live="polite"
                className="mt-3 grid grid-cols-4 gap-2.5 sm:flex sm:flex-wrap sm:items-baseline sm:gap-9"
              >
                {[
                  { unit: 'DAYS', value: String(countdown.days).padStart(2, '0') },
                  { unit: 'HOURS', value: padTwo(countdown.hours) },
                  { unit: 'MINUTES', value: padTwo(countdown.minutes) },
                  { unit: 'SECONDS', value: padTwo(countdown.seconds) },
                ].map((segment) => (
                  <div key={segment.unit}>
                    <p className="font-display text-2xl font-bold tracking-tight text-white tabular-nums min-[360px]:text-3xl sm:text-4xl">
                      {segment.value}
                    </p>
                    <p className="mt-0.5 text-[9px] font-semibold tracking-[0.14em] text-[#B4B4B8] uppercase min-[360px]:text-[10px] sm:tracking-[0.22em]">
                      {segment.unit}
                    </p>
                  </div>
                ))}
              </div>
            ) : countdown.status === 'expired' ? (
              <p className="mt-2 font-display text-2xl font-bold tracking-[0.06em] text-white uppercase sm:text-3xl">
                CAMPAIGN WINDOW REACHED
              </p>
            ) : (
              <p className="mt-2 font-display text-2xl font-bold tracking-[0.08em] text-white uppercase sm:text-3xl">
                COMING SOON
              </p>
            )}
          </div>

          <Link
            to="/register"
            className={cn(
              buttonBaseClass,
              buttonVariants.primary,
              buttonSizes.lg,
              'group w-full justify-center px-8 font-semibold shadow-[0_14px_34px_-12px_rgba(200,16,46,0.6)] transition-all duration-200 hover:bg-[#E11D48] sm:w-auto focus-visible:ring-offset-2 focus-visible:ring-offset-[#101014]',
            )}
          >
            <span>Register Now</span>
            <ArrowRight
              className="h-4 w-4 transition-transform duration-200 group-hover:translate-x-1"
              aria-hidden="true"
            />
          </Link>
        </div>
      </Container>
    </section>
  );
}
