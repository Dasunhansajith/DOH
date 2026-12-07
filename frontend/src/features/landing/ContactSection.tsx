import { useRef } from 'react';
import { Link } from 'react-router-dom';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { ArrowRight, HandHeart, Mail, Phone } from 'lucide-react';
import { Container } from '@/components/common/Container';
import { CAMPAIGN_CONFIG } from '@/data/campaignConfig';
import { usePublicEvent } from '@/features/public/PublicEventContext';
import { useGsapContext } from '@/hooks/useGsapContext';
import { useIsIntroActive } from '@/hooks/useIntroState';

gsap.registerPlugin(ScrollTrigger);

/** Clean Lucide-style Instagram mark (omitted in newer lucide-react major builds). */
function InstagramGlyph({ className }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
      aria-hidden="true"
    >
      <rect width="20" height="20" x="2" y="2" rx="5" ry="5" />
      <path d="M16 11.37A4 4 0 1 1 12.63 8 4 4 0 0 1 16 11.37z" />
      <line x1="17.5" x2="17.51" y1="6.5" y2="6.5" />
    </svg>
  );
}

/**
 * Step 07 Editorial Contact Section (#contact)
 * Warm ivory canvas (#FAFAF8) with crimson accents (#C8102E) and charcoal typography (#171717).
 */
export function ContactSection() {
  const sectionRef = useRef<HTMLElement>(null);
  const contentRef = useRef<HTMLDivElement>(null);
  const isIntroActive = useIsIntroActive();

  useGsapContext(
    sectionRef,
    () => {
      if (isIntroActive || !contentRef.current) return;

      const tl = gsap.timeline({
        scrollTrigger: {
          trigger: contentRef.current,
          start: 'top 92%',
          once: true,
        },
      });

      tl.from('.contact-heading-reveal', {
        y: 16,
        opacity: 0,
        duration: 0.48,
        stagger: 0.06,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
      }).from(
        '.contact-row',
        {
          y: 14,
          opacity: 0,
          duration: 0.42,
          stagger: 0.07,
          ease: 'power2.out',
          clearProps: 'transform,opacity',
        },
        '-=0.3',
      );

      ScrollTrigger.refresh();
    },
    [isIntroActive],
  );

  const { event: liveEvent } = usePublicEvent();
  const effectiveEmail = liveEvent?.publicContactEmail || CAMPAIGN_CONFIG.officialEmail;
  const effectivePhone = liveEvent?.publicContactPhone || null;
  const effectiveYear = liveEvent?.editionYear ?? CAMPAIGN_CONFIG.campaignYear;
  const hasOfficialEmail = Boolean(effectiveEmail);
  const hasSocialLinks = CAMPAIGN_CONFIG.socialLinks.length > 0;

  return (
    <section
      ref={sectionRef}
      id="contact"
      aria-labelledby="contact-heading"
      className="scroll-mt-14 bg-[#FAFAF8] py-16 text-[#171717] sm:scroll-mt-16 sm:py-22 lg:py-26"
    >
      <Container>
        <div
          ref={contentRef}
          className="grid items-start gap-12 lg:grid-cols-12 lg:gap-16"
        >
          {/* Left Editorial Column */}
          <div className="lg:col-span-5">
            <p className="contact-heading-reveal text-xs font-bold tracking-[0.22em] text-[#C8102E] uppercase">
              GET IN TOUCH • FCSC SLIIT
            </p>

            <h2
              id="contact-heading"
              className="contact-heading-reveal mt-3.5 font-display text-3xl leading-[1.04] font-extrabold tracking-[-0.025em] text-[#171717] uppercase sm:text-4xl lg:text-[2.85rem] xl:text-[3.1rem]"
            >
              <span className="block">LET&apos;S MAKE</span>
              <span className="mt-1 block text-[#C8102E]">HOPE HAPPEN.</span>
            </h2>

            <div
              aria-hidden="true"
              className="contact-heading-reveal mt-5 h-[2px] w-12 bg-[#C8102E]"
            />

            <p className="contact-heading-reveal mt-5 max-w-md text-sm leading-relaxed text-[#555555] sm:text-base">
              Have a question about Drops of Hope {effectiveYear}? Want to
              volunteer, collaborate, or support the campaign? We&apos;d love to hear from you.
            </p>
          </div>

          {/* Right Editorial Interactive Contact Rows */}
          <div className="lg:col-span-7">
            <div className="divide-y divide-[#171717]/12 border-y border-[#171717]/12">
              {/* Row 1: EMAIL US */}
              <div className="contact-row py-6 sm:py-7">
                {hasOfficialEmail ? (
                  <a
                    href={`mailto:${effectiveEmail}`}
                    className="group flex items-center justify-between gap-4 rounded-lg focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-[#C8102E]"
                  >
                    <div className="flex min-w-0 flex-1 items-start gap-3.5 sm:gap-5">
                      <span className="mt-0.5 inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#171717]/12 bg-white text-[#C8102E] transition-colors duration-200 group-hover:border-[#C8102E] group-hover:bg-[#C8102E] group-hover:text-white">
                        <Mail className="h-4.5 w-4.5" aria-hidden="true" />
                      </span>
                      <div className="min-w-0 flex-1">
                        <p className="text-[11px] font-bold tracking-[0.22em] text-[#737373] uppercase">
                          EMAIL US
                        </p>
                        <p className="relative mt-1.5 inline-block max-w-full font-display text-base font-semibold break-all text-[#171717] transition-colors group-hover:text-[#C8102E] min-[375px]:text-lg sm:text-xl sm:break-normal">
                          <span>{effectiveEmail}</span>
                          <span
                            aria-hidden="true"
                            className="absolute inset-x-0 -bottom-0.5 h-[1.5px] origin-left scale-x-0 bg-[#C8102E] transition-transform duration-300 group-hover:scale-x-100"
                          />
                        </p>
                      </div>
                    </div>
                    <ArrowRight
                      className="h-5 w-5 shrink-0 text-[#737373] transition-all duration-200 group-hover:translate-x-1.5 group-hover:text-[#C8102E]"
                      aria-hidden="true"
                    />
                  </a>
                ) : (
                  <div className="flex items-start justify-between gap-4">
                    <div className="flex items-start gap-4 sm:gap-5">
                      <span className="mt-0.5 inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#171717]/12 bg-white text-[#C8102E]">
                        <Mail className="h-4.5 w-4.5" aria-hidden="true" />
                      </span>
                      <div>
                        <p className="text-[11px] font-bold tracking-[0.22em] text-[#737373] uppercase">
                          EMAIL US
                        </p>
                        <p className="mt-1.5 font-display text-lg font-semibold text-[#171717] sm:text-xl">
                          Details coming soon
                        </p>
                        <p className="mt-0.5 text-xs text-[#666666]">
                          Official FCSC — SLIIT campaign email will be shared once confirmed.
                        </p>
                      </div>
                    </div>
                  </div>
                )}
              </div>

              {/* Row 1b: CALL SUPPORT (when published) */}
              {effectivePhone ? (
                <div className="contact-row py-6 sm:py-7">
                  <a
                    href={`tel:${effectivePhone.replace(/\s+/g, '')}`}
                    className="group flex items-center justify-between gap-4 rounded-lg focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-[#C8102E]"
                  >
                    <div className="flex min-w-0 flex-1 items-start gap-3.5 sm:gap-5">
                      <span className="mt-0.5 inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#171717]/12 bg-white text-[#C8102E] transition-colors duration-200 group-hover:border-[#C8102E] group-hover:bg-[#C8102E] group-hover:text-white">
                        <Phone className="h-4.5 w-4.5" aria-hidden="true" />
                      </span>
                      <div className="min-w-0 flex-1">
                        <p className="text-[11px] font-bold tracking-[0.22em] text-[#737373] uppercase">
                          CAMPAIGN HOTLINE
                        </p>
                        <p className="relative mt-1.5 inline-block font-display text-lg font-semibold text-[#171717] transition-colors group-hover:text-[#C8102E] sm:text-xl">
                          <span>{effectivePhone}</span>
                          <span
                            aria-hidden="true"
                            className="absolute inset-x-0 -bottom-0.5 h-[1.5px] origin-left scale-x-0 bg-[#C8102E] transition-transform duration-300 group-hover:scale-x-100"
                          />
                        </p>
                      </div>
                    </div>
                    <ArrowRight
                      className="h-5 w-5 shrink-0 text-[#737373] transition-all duration-200 group-hover:translate-x-1.5 group-hover:text-[#C8102E]"
                      aria-hidden="true"
                    />
                  </a>
                </div>
              ) : null}

              {/* Row 2: FOLLOW OUR JOURNEY */}
              <div className="contact-row py-6 sm:py-7">
                {hasSocialLinks ? (
                  <div className="flex items-start gap-4 sm:gap-5">
                    <span className="mt-0.5 inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#171717]/12 bg-white text-[#C8102E]">
                      <InstagramGlyph className="h-4.5 w-4.5" />
                    </span>
                    <div className="flex-1">
                      <p className="text-[11px] font-bold tracking-[0.22em] text-[#737373] uppercase">
                        FOLLOW OUR JOURNEY
                      </p>
                      <div className="mt-2 flex flex-wrap gap-x-6 gap-y-2">
                        {CAMPAIGN_CONFIG.socialLinks.map((social) => (
                          <a
                            key={social.href}
                            href={social.href}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="group relative inline-flex items-center gap-1.5 font-display text-lg font-semibold text-[#171717] transition-colors hover:text-[#C8102E] sm:text-xl"
                          >
                            <span>{social.label}</span>
                            <ArrowRight
                              className="h-4 w-4 transition-transform duration-200 group-hover:translate-x-1"
                              aria-hidden="true"
                            />
                            <span
                              aria-hidden="true"
                              className="absolute inset-x-0 -bottom-0.5 h-[1.5px] origin-left scale-x-0 bg-[#C8102E] transition-transform duration-300 group-hover:scale-x-100"
                            />
                          </a>
                        ))}
                      </div>
                    </div>
                  </div>
                ) : (
                  <div className="flex items-start justify-between gap-4">
                    <div className="flex items-start gap-4 sm:gap-5">
                      <span className="mt-0.5 inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#171717]/12 bg-white text-[#C8102E]">
                        <InstagramGlyph className="h-4.5 w-4.5" />
                      </span>
                      <div>
                        <p className="text-[11px] font-bold tracking-[0.22em] text-[#737373] uppercase">
                          FOLLOW OUR JOURNEY
                        </p>
                        <p className="mt-1.5 font-display text-lg font-semibold text-[#171717] sm:text-xl">
                          Details coming soon
                        </p>
                        <p className="mt-0.5 text-xs text-[#666666]">
                          Official FCSC — SLIIT social media handles will be linked here soon.
                        </p>
                      </div>
                    </div>
                  </div>
                )}
              </div>

              {/* Row 3: BE PART OF THE CAMPAIGN -> /register */}
              <div className="contact-row py-6 sm:py-7">
                <Link
                  to="/register"
                  className="group flex items-center justify-between gap-4 rounded-lg focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-[#C8102E]"
                >
                  <div className="flex min-w-0 flex-1 items-start gap-3.5 sm:gap-5">
                    <span className="mt-0.5 inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#C8102E]/25 bg-[#C8102E] text-white transition-transform duration-200 group-hover:scale-105">
                      <HandHeart className="h-4.5 w-4.5" aria-hidden="true" />
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className="text-[11px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
                        BE PART OF THE CAMPAIGN
                      </p>
                      <p className="relative mt-1.5 inline-block font-display text-lg font-semibold text-[#171717] transition-colors group-hover:text-[#C8102E] sm:text-xl">
                        <span>Register as a donor</span>
                        <span
                          aria-hidden="true"
                          className="absolute inset-x-0 -bottom-0.5 h-[1.5px] origin-left scale-x-0 bg-[#C8102E] transition-transform duration-300 group-hover:scale-x-100"
                        />
                      </p>
                      <p className="mt-0.5 text-xs text-[#666666]">
                        Proceed to donor registration for Drops of Hope{' '}
                        {CAMPAIGN_CONFIG.campaignYear}.
                      </p>
                    </div>
                  </div>
                  <ArrowRight
                    className="h-5 w-5 shrink-0 text-[#C8102E] transition-transform duration-200 group-hover:translate-x-1.5"
                    aria-hidden="true"
                  />
                </Link>
              </div>
            </div>
          </div>
        </div>
      </Container>
    </section>
  );
}
