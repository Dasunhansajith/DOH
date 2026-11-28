import type { HomepageSectionId } from '@/hooks/useScrollSpy';

/**
 * Returns `'auto'` when reduced-motion is requested, otherwise `'smooth'`.
 */
export function getPreferredScrollBehavior(): ScrollBehavior {
  if (
    typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  ) {
    return 'auto';
  }
  return 'smooth';
}

/**
 * Resolves the fixed height of the sticky navbar top bar (excluding any open mobile drawer).
 */
export function getNavbarBarHeight(): number {
  if (typeof window === 'undefined') return 64;
  const barEl = document.getElementById('primary-navbar-bar');
  if (barEl) return barEl.getBoundingClientRect().height;
  return window.innerWidth >= 640 ? 64 : 56;
}

/**
 * Smoothly scrolls to a homepage section while accounting for the sticky navbar height.
 */
export function scrollToHomepageSection(
  sectionId: HomepageSectionId,
  behavior: ScrollBehavior = getPreferredScrollBehavior(),
): boolean {
  if (typeof window === 'undefined') return false;

  if (sectionId === 'home') {
    window.scrollTo({ top: 0, behavior });
    return true;
  }

  const targetEl = document.getElementById(sectionId);
  if (!targetEl) return false;

  const offsetTop = Math.max(
    0,
    window.scrollY + targetEl.getBoundingClientRect().top - getNavbarBarHeight(),
  );
  window.scrollTo({ top: offsetTop, behavior });
  return true;
}

