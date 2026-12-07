import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import gsap from 'gsap';
import { ArrowRight } from 'lucide-react';
import { buttonBaseClass, buttonSizes, buttonVariants } from '@/components/common/Button';
import { Container } from '@/components/common/Container';
import { HERO_PHRASE_INTERVAL_MS, HERO_ROTATING_PHRASES } from '@/data/collageConfig';
import { DiagonalCollageSection } from '@/features/landing/DiagonalCollageSection';
import { useGsapContext } from '@/hooks/useGsapContext';
import { useIsIntroActive } from '@/hooks/useIntroState';
import { cn } from '@/utils/cn';

/**
 * Redesigned Hero Section:
 * - Panoramic diagonal photo collage sits flush beneath the sticky Navbar.
 * - Clean pure-white editorial band directly underneath holds the animated
 *   "DROPS OF HOPE" + rotating phrase headline without obstructing collage faces or logo.
 */
export function HeroSection() {
  const heroBandRef = useRef<HTMLDivElement>(null);
  const isIntroActive = useIsIntroActive();
  const prefersReducedMotion = useReducedMotion();

  const [phraseIndex, setPhraseIndex] = useState(0);
  const [isTabHidden, setIsTabHidden] = useState(
    () => typeof document !== 'undefined' && document.hidden,
  );

  // Pause headline phrase rotation while tab is hidden
  useEffect(() => {
    const onVisibilityChange = () => setIsTabHidden(document.hidden);
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => document.removeEventListener('visibilitychange', onVisibilityChange);
  }, []);

  // Rotate phrase every ~3 seconds once preloader finishes
  useEffect(() => {
    if (isIntroActive || prefersReducedMotion || isTabHidden) return;

    const timerId = window.setInterval(() => {
      setPhraseIndex((prev) => (prev + 1) % HERO_ROTATING_PHRASES.length);
    }, HERO_PHRASE_INTERVAL_MS);

    return () => window.clearInterval(timerId);
  }, [isIntroActive, prefersReducedMotion, isTabHidden]);

  // Subtle initial editorial reveal of the headline band when preloader completes
  useGsapContext(
    heroBandRef,
    () => {
      if (isIntroActive) return;

      gsap.from('.hero-editorial-item', {
        y: 18,
        opacity: 0,
        duration: 0.75,
        stagger: 0.09,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
      });
    },
    [isIntroActive],
  );

  const currentPhrase = HERO_ROTATING_PHRASES[phraseIndex];

  return (
    <section id="home" className="flex w-full flex-col bg-surface lg:min-h-[calc(100svh-4rem)]">
      {/* Panoramic Diagonal Photographic Collage (flush beneath Navbar) */}
      <DiagonalCollageSection />

      {/* Clean White Editorial Hero Headline Band */}
      <div
        ref={heroBandRef}
        className="flex flex-1 items-center border-b border-border/70 bg-surface py-5 sm:py-7 lg:py-6"
      >
        <Container>
          <div className="mx-auto max-w-3xl text-center">
            <h1 className="hero-editorial-item font-display text-[1.35rem] leading-[1.08] font-extrabold tracking-[-0.025em] text-ink uppercase min-[360px]:text-[1.65rem] sm:text-4xl lg:text-[2.65rem] xl:text-[2.9rem]">
              <span className="block">DROPS OF HOPE</span>

              {/* Fixed-height container guarantees zero layout shift across phrase changes */}
              <span
                className="relative mt-0.5 flex h-[1.2em] items-center justify-center overflow-hidden text-crimson"
                aria-live="polite"
              >
                {prefersReducedMotion ? (
                  <span>{HERO_ROTATING_PHRASES[0]}</span>
                ) : (
                  <AnimatePresence mode="wait" initial={false}>
                    <motion.span
                      key={currentPhrase}
                      initial={{ y: 16, opacity: 0, filter: 'blur(6px)' }}
                      animate={{ y: 0, opacity: 1, filter: 'blur(0px)' }}
                      exit={{ y: -16, opacity: 0, filter: 'blur(6px)' }}
                      transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
                      className="inline-block max-w-full whitespace-nowrap"
                    >
                      {currentPhrase}
                    </motion.span>
                  </AnimatePresence>
                )}
              </span>
            </h1>

            <p className="hero-editorial-item mx-auto mt-3 max-w-xl text-xs leading-relaxed text-ink-muted sm:mt-3.5 sm:text-sm lg:text-[15px]">
              Drops of Hope is an annual blood donation campaign organized by the Faculty of
              Computing Student Community at SLIIT. Join us in making every drop count.
            </p>

            <div className="hero-editorial-item mt-4 flex flex-col items-center justify-center gap-3 sm:mt-5 sm:flex-row">
              <Link
                to="/register"
                className={cn(
                  buttonBaseClass,
                  buttonVariants.primary,
                  buttonSizes.md,
                  'w-full px-7 font-semibold sm:w-auto',
                )}
              >
                <span>Register to Donate</span>
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Link>
            </div>
          </div>
        </Container>
      </div>
    </section>
  );
}
