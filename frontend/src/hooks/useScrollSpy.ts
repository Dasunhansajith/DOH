import { useEffect, useState } from 'react';
import { getNavbarBarHeight } from '@/utils/scrollToSection';

const CANDIDATE_SECTION_IDS = [
  'home',
  'about',
  'journey',
  'event-details',
  'contact',
] as const;

export type HomepageSectionId = (typeof CANDIDATE_SECTION_IDS)[number];

/**
 * Tracks the currently active homepage section accounting for the sticky navbar height.
 * Only evaluates sections that independently exist in the DOM (ignoring sub-elements
 * nested inside `#home`, such as the collage inside the Hero).
 */
export function useScrollSpy(enabled: boolean): HomepageSectionId {
  const [activeId, setActiveId] = useState<HomepageSectionId>('home');

  useEffect(() => {
    if (!enabled || typeof window === 'undefined') {
      setActiveId('home');
      return;
    }

    let rafId = 0;

    const getObservedSections = (): Array<{ id: HomepageSectionId; el: HTMLElement }> => {
      const homeEl = document.getElementById('home');
      const items: Array<{ id: HomepageSectionId; el: HTMLElement }> = [];

      for (const id of CANDIDATE_SECTION_IDS) {
        const el = document.getElementById(id);
        if (!el) continue;
        // Skip nested markers inside #home so Hero highlights "Home" cleanly
        if (id !== 'home' && homeEl && homeEl.contains(el)) continue;
        items.push({ id, el });
      }

      return items;
    };

    const computeActiveSection = () => {
      rafId = 0;
      const sections = getObservedSections();
      if (sections.length === 0) return;

      if (window.scrollY <= 12) {
        setActiveId(sections[0].id);
        return;
      }

      const headerHeight = getNavbarBarHeight();
      const activationY = headerHeight + window.innerHeight * 0.35;

      let current: HomepageSectionId = sections[0].id;
      for (const section of sections) {
        const rect = section.el.getBoundingClientRect();
        if (rect.top <= activationY) {
          current = section.id;
        }
      }

      // If scrolled to the very bottom, activate the last section meaningfully visible below navbar
      const nearBottom =
        window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - 4;
      if (nearBottom) {
        const last = sections[sections.length - 1];
        if (last.el.getBoundingClientRect().top <= headerHeight + window.innerHeight * 0.65) {
          current = last.id;
        }
      }

      setActiveId((prev) => (prev === current ? prev : current));
    };

    const scheduleCompute = () => {
      if (rafId) return;
      rafId = window.requestAnimationFrame(computeActiveSection);
    };

    const observer =
      typeof IntersectionObserver !== 'undefined'
        ? new IntersectionObserver(scheduleCompute, {
            rootMargin: '-15% 0px -45% 0px',
            threshold: [0, 0.2, 0.5, 0.8],
          })
        : null;

    const observeAll = () => {
      if (!observer) return;
      observer.disconnect();
      getObservedSections().forEach(({ el }) => observer.observe(el));
    };

    observeAll();
    const mutationObserver =
      typeof MutationObserver !== 'undefined'
        ? new MutationObserver(() => {
            observeAll();
            scheduleCompute();
          })
        : null;
    const mainEl = document.getElementById('main-content');
    if (mutationObserver && mainEl) {
      mutationObserver.observe(mainEl, { childList: true, subtree: false });
    }

    computeActiveSection();
    window.addEventListener('scroll', scheduleCompute, { passive: true });
    window.addEventListener('resize', scheduleCompute, { passive: true });

    return () => {
      if (rafId) window.cancelAnimationFrame(rafId);
      observer?.disconnect();
      mutationObserver?.disconnect();
      window.removeEventListener('scroll', scheduleCompute);
      window.removeEventListener('resize', scheduleCompute);
    };
  }, [enabled]);

  return activeId;
}

