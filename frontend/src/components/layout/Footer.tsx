import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowRight, ArrowUpRight } from 'lucide-react';
import { Container } from '@/components/common/Container';
import { DropsOfHopeLogoSvg } from '@/components/preloader/DropsOfHopeLogoSvg';
import { CAMPAIGN_CONFIG } from '@/data/campaignConfig';
import { usePublicEvent } from '@/features/public/PublicEventContext';
import type { HomepageSectionId } from '@/hooks/useScrollSpy';
import { getPreferredScrollBehavior, scrollToHomepageSection } from '@/utils/scrollToSection';

const FOOTER_NAV_LINKS: Array<{
  label: string;
  to: string;
  sectionId?: HomepageSectionId;
}> = [
  { label: 'Home', to: '/#home', sectionId: 'home' },
  { label: 'About', to: '/#about', sectionId: 'about' },
  { label: 'Our Journey', to: '/#journey', sectionId: 'journey' },
  { label: 'Event Details', to: '/#event-details', sectionId: 'event-details' },
  { label: 'Contact', to: '/#contact', sectionId: 'contact' },
];

/**
 * Step 07 Modern Curved Branded Footer (#111114)
 */
export function Footer() {
  const location = useLocation();
  const navigate = useNavigate();
  const isHomePage = location.pathname === '/';
  const { event: liveEvent } = usePublicEvent();
  const officialEmail = liveEvent?.publicContactEmail || CAMPAIGN_CONFIG.officialEmail;
  const editionYear = liveEvent?.editionYear ?? CAMPAIGN_CONFIG.campaignYear;
  const eventDisplayName = liveEvent?.eventName || `Drops of Hope ${editionYear}`;

  const handleSectionNavigation = (
    link: { to: string; sectionId?: HomepageSectionId },
    event: React.MouseEvent<HTMLAnchorElement>,
  ) => {
    if (!link.sectionId) return;
    event.preventDefault();
    const behavior = getPreferredScrollBehavior();

    if (isHomePage) {
      if (location.hash !== `#${link.sectionId}`) {
        navigate(link.to, { replace: true });
      }
      window.requestAnimationFrame(() => {
        scrollToHomepageSection(link.sectionId!, behavior);
      });
    } else {
      navigate(link.to);
    }
  };

  const hasSocialLinks = CAMPAIGN_CONFIG.socialLinks.length > 0;

  return (
    <div className="bg-ivory">
      <footer className="relative overflow-hidden rounded-t-[28px] border-t border-white/10 bg-[#111114] text-white sm:rounded-t-[40px] lg:rounded-t-[52px]">
        {/* Subtle atmospheric crimson top-right highlight */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 right-0 h-72 w-96 rounded-full bg-[radial-gradient(circle,rgba(200,16,46,0.14)_0%,transparent_70%)] blur-2xl"
        />

        <Container className="relative z-10 py-14 pb-[calc(3.5rem+env(safe-area-inset-bottom))] sm:py-16 lg:py-20">
          <div className="grid gap-12 lg:grid-cols-12 lg:gap-10">
            {/* Left Identity & Statement Column */}
            <div className="lg:col-span-6">
              <div className="flex flex-wrap items-center gap-4">
                <Link
                  to="/#home"
                  onClick={(e) => handleSectionNavigation({ to: '/#home', sectionId: 'home' }, e)}
                  aria-label="Drops of Hope Home"
                  className="inline-flex items-center rounded-2xl bg-white px-4 py-2.5 shadow-sm transition-transform duration-200 hover:scale-[1.02] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#C8102E]"
                >
                  <DropsOfHopeLogoSvg className="!h-10 !w-auto sm:!h-11" />
                </Link>

                <div>
                  <p className="text-[10px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
                    ORGANIZED BY
                  </p>
                  <p className="mt-0.5 font-display text-sm font-semibold tracking-wide text-white">
                    FCSC — SLIIT
                  </p>
                  <p className="text-xs text-[#9E9EA6]">{CAMPAIGN_CONFIG.organizer}</p>
                </div>
              </div>

              <p className="mt-8 font-display text-3xl leading-[1.02] font-extrabold tracking-[-0.025em] text-white uppercase sm:text-4xl lg:text-[2.75rem]">
                <span className="block">EVERY DROP.</span>
                <span className="mt-1 block text-[#C8102E]">EVERY HOPE.</span>
              </p>

              <p className="mt-4 max-w-md text-xs leading-relaxed text-[#A1A1AA] sm:text-sm">
                Drops of Hope is the annual student-led blood donation campaign organized by the{' '}
                {CAMPAIGN_CONFIG.organizerFullLabel}, uniting our campus community in the mission to
                save lives.
              </p>
            </div>

            {/* Right Navigation & Campaign Channels */}
            <div className="grid grid-cols-1 gap-10 sm:grid-cols-2 lg:col-span-6 lg:justify-items-end">
              {/* Navigation Column */}
              <div>
                <p className="text-[11px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
                  NAVIGATION
                </p>
                <nav aria-label="Footer Navigation" className="mt-4 flex flex-col gap-2.5">
                  {FOOTER_NAV_LINKS.map((link) => (
                    <Link
                      key={link.label}
                      to={link.to}
                      onClick={(e) => handleSectionNavigation(link, e)}
                      className="group relative inline-flex w-fit items-center text-sm font-medium text-[#D4D4D8] transition-colors hover:text-white focus-visible:rounded-sm"
                    >
                      <span>{link.label}</span>
                      <span
                        aria-hidden="true"
                        className="absolute inset-x-0 -bottom-0.5 h-px origin-left scale-x-0 bg-[#C8102E] transition-transform duration-200 group-hover:scale-x-100"
                      />
                    </Link>
                  ))}
                  <Link
                    to="/register"
                    className="group mt-1 inline-flex w-fit items-center gap-1.5 text-sm font-semibold text-[#E11D48] transition-colors hover:text-white"
                  >
                    <span>Register Now</span>
                    <ArrowRight
                      className="h-3.5 w-3.5 transition-transform duration-200 group-hover:translate-x-1"
                      aria-hidden="true"
                    />
                  </Link>
                </nav>
              </div>

              {/* Official Channels & Campaign Year Column */}
              <div>
                <p className="text-[11px] font-bold tracking-[0.22em] text-[#C8102E] uppercase">
                  FCSC — SLIIT
                </p>

                <div className="mt-4 space-y-3.5 text-sm text-[#D4D4D8]">
                  {hasSocialLinks ? (
                    <div className="flex flex-wrap gap-2">
                      {CAMPAIGN_CONFIG.socialLinks.map((social) => (
                        <a
                          key={social.href}
                          href={social.href}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="group inline-flex items-center gap-2 rounded-full border border-white/14 bg-white/[0.04] px-4 py-2 text-xs font-semibold tracking-wide text-white transition-all duration-200 hover:border-[#C8102E] hover:bg-[#C8102E]"
                        >
                          <span>{social.label}</span>
                          <ArrowUpRight
                            className="h-3.5 w-3.5 text-[#E11D48] transition-colors group-hover:text-white"
                            aria-hidden="true"
                          />
                        </a>
                      ))}
                    </div>
                  ) : null}

                  {officialEmail ? (
                    <a
                      href={`mailto:${officialEmail}`}
                      className="inline-flex max-w-full items-center gap-1.5 break-all transition-colors hover:text-white sm:break-normal"
                    >
                      <span>{officialEmail}</span>
                      <ArrowUpRight className="h-3.5 w-3.5 shrink-0 text-[#C8102E]" aria-hidden="true" />
                    </a>
                  ) : (
                    <p className="text-xs leading-relaxed text-[#A1A1AA]">
                      {hasSocialLinks
                        ? 'Official campaign email coming soon.'
                        : 'Official email & social media channels coming soon.'}
                    </p>
                  )}

                  <div className="border-t border-white/10 pt-3">
                    <p className="text-[10px] font-bold tracking-[0.2em] text-[#71717A] uppercase">
                      UPCOMING CAMPAIGN
                    </p>
                    <p className="mt-1 font-display text-sm font-semibold text-white">
                      {eventDisplayName}
                    </p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Bottom Copyright Bar */}
          <div className="mt-12 flex flex-col gap-3 border-t border-white/10 pt-6 text-xs text-[#8E8E96] sm:flex-row sm:items-center sm:justify-between">
            <p>
              &copy; {editionYear} {CAMPAIGN_CONFIG.campaignName} &middot;{' '}
              {CAMPAIGN_CONFIG.organizerFullLabel}. All rights reserved.
            </p>
            <p className="text-[11px] tracking-[0.14em] text-[#71717A] uppercase">
              Donate Blood &middot; Donate Life
            </p>
          </div>
        </Container>
      </footer>
    </div>
  );
}
