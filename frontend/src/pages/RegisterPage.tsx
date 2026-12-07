import { useRef } from 'react';
import { Link } from 'react-router-dom';
import gsap from 'gsap';
import { ArrowLeft, Calendar, ShieldAlert } from 'lucide-react';
import { Container } from '@/components/common/Container';
import { DropsOfHopeLogoSvg } from '@/components/preloader/DropsOfHopeLogoSvg';
import {
  formatPublicEventDate,
  formatPublicTimeWindow,
} from '@/features/public/publicEventApi';
import { usePublicEvent } from '@/features/public/PublicEventContext';
import { DonorRegistrationForm } from '@/features/registration/DonorRegistrationForm';
import { useGsapContext } from '@/hooks/useGsapContext';
import { useIsIntroActive } from '@/hooks/useIntroState';

/**
 * Subtle decorative geometric teardrop SVG accents (no ECG / heartbeat graphics).
 */
function DecorativeBloodDrops() {
  return (
    <div aria-hidden="true" className="pointer-events-none absolute inset-0 overflow-hidden select-none">
      <svg
        viewBox="0 0 120 160"
        className="reg-drop-float absolute top-2 right-2 h-40 w-30 text-[#C8102E]/[0.055]"
        fill="currentColor"
      >
        <path d="M60 8C60 8 12 68 12 104C12 130.5 33.5 152 60 152C86.5 152 108 130.5 108 104C108 68 60 8 60 8Z" />
      </svg>

      <svg
        viewBox="0 0 80 110"
        className="reg-drop-float-slow absolute bottom-8 -left-4 h-24 w-18 text-[#C8102E]/[0.06]"
        fill="currentColor"
      >
        <path d="M40 6C40 6 8 46 8 71C8 88.7 22.3 103 40 103C57.7 103 72 88.7 72 71C72 46 40 6 40 6Z" />
      </svg>
    </div>
  );
}

/**
 * Step 08 Modern Bento Donor Registration Page (/register)
 * White + Crimson + Warm Ivory + Charcoal editorial layout.
 */
export function RegisterPage() {
  const pageRef = useRef<HTMLElement>(null);
  const isIntroActive = useIsIntroActive();
  const { event: liveEvent } = usePublicEvent();

  const hasPublishedSchedule = Boolean(
    liveEvent?.eventDate || liveEvent?.venue || liveEvent?.startTime,
  );
  const scheduleDateLabel = liveEvent
    ? formatPublicEventDate(liveEvent.eventDate, liveEvent.timeZone)
    : 'To Be Announced';
  const scheduleTimeLabel = liveEvent
    ? formatPublicTimeWindow(liveEvent.startTime, liveEvent.endTime)
    : 'To Be Announced';
  const scheduleVenueLabel = liveEvent?.venue?.trim() || 'To Be Announced';
  const scheduleAddressLabel =
    liveEvent?.venueAddress && liveEvent.venueAddress.trim() !== scheduleVenueLabel
      ? liveEvent.venueAddress.trim()
      : null;

  useGsapContext(
    pageRef,
    () => {
      if (isIntroActive || !pageRef.current) return;

      const tl = gsap.timeline();

      tl.from('.reg-brand-reveal', {
        y: 14,
        opacity: 0,
        duration: 0.42,
        stagger: 0.05,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
      }).from(
        '.reg-form-card',
        {
          y: 16,
          opacity: 0,
          duration: 0.45,
          ease: 'power3.out',
          clearProps: 'transform,opacity',
        },
        0.05,
      );

      gsap.to('.reg-drop-float', {
        y: -10,
        duration: 3.4,
        ease: 'sine.inOut',
        repeat: -1,
        yoyo: true,
      });

      gsap.to('.reg-drop-float-slow', {
        y: 8,
        duration: 4.2,
        ease: 'sine.inOut',
        repeat: -1,
        yoyo: true,
      });
    },
    [isIntroActive],
  );

  return (
    <section
      ref={pageRef}
      aria-labelledby="register-page-heading"
      className="relative overflow-x-clip bg-[#FAF9F7] py-10 text-[#171717] sm:py-12 lg:py-14"
    >
      {/* Full-bleed campaign background matched cleanly with warm-ivory editorial veil */}
      <div aria-hidden="true" className="pointer-events-none absolute inset-0 z-0 overflow-hidden">
        <img
          src="/assets/backgrounds/register-bg.jpg"
          alt=""
          loading="eager"
          decoding="async"
          className="h-full w-full scale-[1.06] object-cover object-[50%_32%] opacity-85"
        />
        <div className="absolute inset-0 bg-gradient-to-br from-[#FAF9F7]/92 via-[#FAF9F7]/82 to-[#FAF9F7]/78 backdrop-blur-[2px]" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top_left,rgba(250,249,247,0.7)_0%,transparent_60%)]" />
      </div>

      {/* Subtle architectural crimson radial wash */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-24 -left-24 z-0 h-96 w-96 rounded-full bg-[radial-gradient(circle,rgba(200,16,46,0.06)_0%,transparent_70%)] blur-2xl"
      />

      <Container className="relative z-10">
        {/* Clean Top Breadcrumb + Logo Header Row */}
        <div className="reg-brand-reveal mb-8 flex flex-wrap items-center justify-between gap-4 border-b border-[#171717]/8 pb-5">
          <Link
            to="/"
            className="group inline-flex items-center gap-2 rounded-full border border-[#171717]/12 bg-white px-4 py-2 text-xs font-semibold tracking-wide text-[#171717] shadow-2xs transition-all duration-200 hover:border-[#C8102E] hover:text-[#C8102E]"
          >
            <ArrowLeft
              className="h-3.5 w-3.5 transition-transform duration-200 group-hover:-translate-x-1"
              aria-hidden="true"
            />
            <span>Back to Home</span>
          </Link>

          <span className="inline-flex items-center gap-2 rounded-full bg-white px-3.5 py-1.5 text-[11px] font-bold tracking-[0.18em] text-[#C8102E] uppercase shadow-2xs border border-[#171717]/8">
            <span className="h-1.5 w-1.5 rounded-full bg-[#C8102E]" aria-hidden="true" />
            {liveEvent?.eventName || 'Drops of Hope 2027'}
          </span>
        </div>

        <div className="grid items-start gap-8 lg:grid-cols-12 lg:gap-12">
          {/* Left Branding & Editorial Inspiration Panel */}
          <div className="relative lg:sticky lg:top-24 lg:col-span-5">
            <DecorativeBloodDrops />

            <div className="relative z-10 flex flex-col items-start gap-6">
              {/* Official Campaign Logo */}
              <div className="reg-brand-reveal inline-flex items-center rounded-2xl border border-[#171717]/8 bg-white px-4 py-2.5 shadow-xs">
                <DropsOfHopeLogoSvg className="!h-10 !w-auto sm:!h-11" />
              </div>

              <div>
                <p className="reg-brand-reveal text-[11px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
                  FACULTY OF COMPUTING STUDENT COMMUNITY &middot; SLIIT
                </p>

                <h1
                  id="register-page-heading"
                  className="reg-brand-reveal mt-3 font-display text-[1.65rem] leading-[1.03] font-extrabold tracking-[-0.03em] text-[#171717] uppercase min-[360px]:text-3xl sm:text-4xl lg:text-[2.75rem]"
                >
                  <span className="block">BE THE REASON</span>
                  <span className="mt-1 block text-[#C8102E]">SOMEONE SMILES AGAIN.</span>
                </h1>

                <div
                  aria-hidden="true"
                  className="reg-brand-reveal mt-5 h-[2px] w-12 bg-[#C8102E]"
                />

                <p className="reg-brand-reveal mt-4 max-w-md text-sm leading-relaxed font-medium text-[#4A4A4A] sm:text-base">
                  Every drop counts. Take the first step toward making a difference alongside
                  students, staff, and medical professionals at SLIIT.
                </p>
              </div>

              {/* Sleek Charcoal Bento Summary Card */}
              <div className="reg-brand-reveal w-full rounded-3xl bg-[#171717] p-6 text-white shadow-[0_20px_50px_-24px_rgba(23,23,23,0.45)]">
                <p className="text-[10px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
                  CAMPAIGN GUIDELINES
                </p>

                <div className="mt-4 space-y-4 text-xs text-white/75">
                  <div className="flex items-start gap-3">
                    <span className="mt-0.5 inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-white/10 text-[#C8102E]">
                      <Calendar className="h-3.5 w-3.5" aria-hidden="true" />
                    </span>
                    <div className="leading-relaxed">
                      <strong className="block font-semibold text-white">
                        {liveEvent?.editionYear ?? 2027} Schedule
                      </strong>
                      {hasPublishedSchedule ? (
                        <div className="mt-1 space-y-0.5 text-white/85">
                          <p>
                            <span className="text-white/60">Date:</span> {scheduleDateLabel}
                          </p>
                          <p>
                            <span className="text-white/60">Hours:</span> {scheduleTimeLabel}
                          </p>
                          <p>
                            <span className="text-white/60">Venue:</span> {scheduleVenueLabel}
                            {scheduleAddressLabel ? ` (${scheduleAddressLabel})` : ''}
                          </p>
                        </div>
                      ) : (
                        <p>
                          Exact date, time slots, and SLIIT campus venue are pending official
                          announcement.
                        </p>
                      )}
                    </div>
                  </div>

                  <div className="flex items-start gap-3 border-t border-white/10 pt-3.5">
                    <span className="mt-0.5 inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-white/10 text-[#C8102E]">
                      <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
                    </span>
                    <p className="leading-relaxed">
                      <strong className="block font-semibold text-white">Medical Screening</strong>
                      Health eligibility is determined exclusively on-site by qualified
                      healthcare professionals.
                    </p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Right Modular Bento Registration Form */}
          <div className="reg-form-card lg:col-span-7">
            <DonorRegistrationForm />
          </div>
        </div>
      </Container>
    </section>
  );
}
