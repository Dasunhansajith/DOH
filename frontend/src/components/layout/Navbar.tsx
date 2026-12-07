import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { AnimatePresence, motion } from 'framer-motion';
import { ArrowRight, Menu, X } from 'lucide-react';
import { buttonBaseClass, buttonSizes, buttonVariants } from '@/components/common/Button';
import { Container } from '@/components/common/Container';
import { DropsOfHopeLogoSvg } from '@/components/preloader/DropsOfHopeLogoSvg';
import { useScrollSpy, type HomepageSectionId } from '@/hooks/useScrollSpy';
import { cn } from '@/utils/cn';
import { getPreferredScrollBehavior, scrollToHomepageSection } from '@/utils/scrollToSection';

interface NavItem {
  label: string;
  to: string;
  sectionId?: HomepageSectionId;
  scrollTarget?: HomepageSectionId;
}

const NAV_ITEMS: NavItem[] = [
  { label: 'Home', to: '/#home', sectionId: 'home', scrollTarget: 'home' },
  { label: 'About', to: '/#about', sectionId: 'about', scrollTarget: 'about' },
  {
    label: 'Our Journey',
    to: '/#journey',
    sectionId: 'journey',
    scrollTarget: 'journey',
  },
  {
    label: 'Event Details',
    to: '/#event-details',
    sectionId: 'event-details',
    scrollTarget: 'event-details',
  },
  {
    label: 'Contact',
    to: '/#contact',
    sectionId: 'contact',
    scrollTarget: 'contact',
  },
];

export function Navbar() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const menuButtonRef = useRef<HTMLButtonElement>(null);
  const location = useLocation();
  const navigate = useNavigate();
  const isHomePage = location.pathname === '/';
  const activeSection = useScrollSpy(isHomePage);

  useEffect(() => {
    const onScroll = () => {
      setScrolled(window.scrollY > 12);
    };
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  // Close mobile menu on Escape and restore toggle focus
  useEffect(() => {
    if (!mobileOpen) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setMobileOpen(false);
        requestAnimationFrame(() => menuButtonRef.current?.focus());
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [mobileOpen]);

  const handleNavClick = (item: NavItem, event: React.MouseEvent<HTMLAnchorElement>) => {
    setMobileOpen(false);
    const behavior = getPreferredScrollBehavior();

    if (item.scrollTarget) {
      event.preventDefault();
      if (isHomePage) {
        if (location.hash !== `#${item.scrollTarget}`) {
          navigate(item.to, { replace: true });
        }
        window.requestAnimationFrame(() => {
          scrollToHomepageSection(item.scrollTarget!, behavior);
        });
      } else {
        navigate(item.to);
      }
    }
  };

  const isNavItemActive = (item: NavItem, routerIsActive: boolean): boolean => {
    if (isHomePage) {
      return item.sectionId === activeSection;
    }
    return item.scrollTarget ? false : routerIsActive;
  };

  return (
    <header
      className={cn(
        'sticky top-0 z-40 pt-[env(safe-area-inset-top)] transition-all duration-300',
        scrolled
          ? 'border-b border-border/90 bg-surface/92 shadow-[0_8px_28px_-16px_rgba(23,23,23,0.12)] backdrop-blur-md'
          : 'border-b border-border/60 bg-ivory/90 backdrop-blur-md',
      )}
    >
      <Container>
        <div id="primary-navbar-bar" className="flex h-14 items-center justify-between gap-4 sm:h-16">
          {/* Left: Official Drops of Hope Logo */}
          <Link
            to="/#home"
            onClick={(e) => handleNavClick({ label: 'Home', to: '/#home', sectionId: 'home', scrollTarget: 'home' }, e)}
            className="flex shrink-0 items-center py-1 transition-opacity hover:opacity-90 focus-visible:rounded-lg"
            aria-label="Drops of Hope Home"
          >
            <DropsOfHopeLogoSvg className="!h-9 !w-auto sm:!h-11" />
          </Link>

          {/* Center: Navigation Links */}
          <nav className="hidden items-center gap-1 lg:flex" aria-label="Primary">
            {NAV_ITEMS.map((item) => (
              <NavLink
                key={item.label}
                to={item.to}
                end={item.to === '/'}
                onClick={(e) => handleNavClick(item, e)}
                className={({ isActive }) => {
                  const active = isNavItemActive(item, isActive);
                  return cn(
                    'group relative px-4 py-2 text-sm font-medium transition-colors duration-200 focus-visible:rounded-md',
                    active ? 'text-crimson font-semibold' : 'text-ink-muted hover:text-ink',
                  );
                }}
              >
                {({ isActive }) => {
                  const active = isNavItemActive(item, isActive);
                  return (
                    <>
                      <span>{item.label}</span>
                      <span
                        aria-hidden="true"
                        className={cn(
                          'absolute inset-x-4 bottom-1 h-0.5 origin-left rounded-full bg-crimson transition-transform duration-200',
                          active ? 'scale-x-100' : 'scale-x-0 group-hover:scale-x-100',
                        )}
                      />
                    </>
                  );
                }}
              </NavLink>
            ))}
          </nav>

          {/* Right: Prominent Crimson CTA */}
          <div className="hidden items-center lg:flex">
            <Link
              to="/register"
              className={cn(
                buttonBaseClass,
                buttonVariants.primary,
                buttonSizes.md,
                'px-6 font-semibold',
              )}
            >
              <span>Register Now</span>
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>
          </div>

          {/* Mobile Hamburger Toggle */}
          <button
            ref={menuButtonRef}
            type="button"
            className="inline-flex h-11 w-11 items-center justify-center rounded-full border border-border bg-surface text-ink transition-colors hover:border-crimson/40 hover:text-crimson lg:hidden"
            onClick={() => setMobileOpen((prev) => !prev)}
            aria-expanded={mobileOpen}
            aria-controls="mobile-primary-nav"
            aria-label={mobileOpen ? 'Close navigation menu' : 'Open navigation menu'}
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </Container>

      {/* Mobile Navigation Drawer */}
      <AnimatePresence>
        {mobileOpen ? (
          <motion.div
            id="mobile-primary-nav"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={{ opacity: 0, height: 0 }}
            transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
            className="absolute inset-x-0 top-full z-40 max-h-[calc(100dvh-3.75rem)] overflow-y-auto border-t border-border bg-surface shadow-[0_18px_36px_-14px_rgba(23,23,23,0.16)] lg:hidden"
          >
            <Container className="py-5 pb-[max(1.25rem,env(safe-area-inset-bottom))]">
              <nav className="flex flex-col gap-1" aria-label="Mobile Primary">
                {NAV_ITEMS.map((item) => (
                  <NavLink
                    key={item.label}
                    to={item.to}
                    end={item.to === '/'}
                    onClick={(e) => handleNavClick(item, e)}
                    className={({ isActive }) => {
                      const active = isNavItemActive(item, isActive);
                      return cn(
                        'rounded-xl px-4 py-3 text-sm font-medium transition-colors',
                        active
                          ? 'bg-crimson-soft text-crimson-deep font-semibold'
                          : 'text-ink-muted hover:bg-ivory-warm hover:text-ink',
                      );
                    }}
                  >
                    {item.label}
                  </NavLink>
                ))}
              </nav>

              <div className="mt-4 border-t border-border pt-4">
                <Link
                  to="/register"
                  onClick={() => setMobileOpen(false)}
                  className={cn(
                    buttonBaseClass,
                    buttonVariants.primary,
                    buttonSizes.md,
                    'w-full justify-center font-semibold',
                  )}
                >
                  <span>Register Now</span>
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
              </div>
            </Container>
          </motion.div>
        ) : null}
      </AnimatePresence>
    </header>
  );
}
