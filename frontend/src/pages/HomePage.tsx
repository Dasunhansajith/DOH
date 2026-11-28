import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import { OurJourneySection } from '@/features/gallery/OurJourneySection';
import { AboutSection } from '@/features/landing/AboutSection';
import { ContactSection } from '@/features/landing/ContactSection';
import { EventDetailsSection } from '@/features/landing/EventDetailsSection';
import { HeroSection } from '@/features/landing/HeroSection';
import { useIsIntroActive } from '@/hooks/useIntroState';
import type { HomepageSectionId } from '@/hooks/useScrollSpy';
import { getPreferredScrollBehavior, scrollToHomepageSection } from '@/utils/scrollToSection';

const HASH_TARGETS: ReadonlySet<string> = new Set<HomepageSectionId>([
  'home',
  'about',
  'journey',
  'event-details',
  'contact',
]);

/**
 * Homepage:
 * 1. Panoramic Diagonal Photo Collage + Animated Hero Headline (#home)
 * 2. Editorial About Section + Animated Impact Statistics (#about)
 * 3. Our Journey Interactive Photo Gallery (#journey)
 * 4. Event Details & Live/Coming-Soon Countdown (#event-details)
 */
export function HomePage() {
  const { hash } = useLocation();
  const isIntroActive = useIsIntroActive();

  useEffect(() => {
    if (isIntroActive || !hash) return;
    const rawId = hash.replace(/^#/, '');
    if (!HASH_TARGETS.has(rawId)) return;

    const behavior = getPreferredScrollBehavior();
    let timerId = 0;
    const rafId = window.requestAnimationFrame(() => {
      // Allow newly mounted sections & ScrollTrigger layout to settle
      timerId = window.setTimeout(() => {
        scrollToHomepageSection(rawId as HomepageSectionId, behavior);
      }, 40);
    });

    return () => {
      window.cancelAnimationFrame(rafId);
      if (timerId) window.clearTimeout(timerId);
    };
  }, [hash, isIntroActive]);

  return (
    <>
      <HeroSection />
      <AboutSection />
      <OurJourneySection />
      <EventDetailsSection />
      <ContactSection />
    </>
  );
}
