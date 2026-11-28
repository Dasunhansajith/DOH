import { useCallback, useEffect, useLayoutEffect, useRef } from 'react';
import gsap from 'gsap';
import { DropsOfHopeLogoSvg } from '@/components/preloader/DropsOfHopeLogoSvg';
import { FcscLogoSvg } from '@/components/preloader/FcscLogoSvg';
import './preloader.css';

export const INTRO_STORAGE_KEY = 'doh_intro_completed';

const INTRO_ECG_PATH_D =
  'M 0 60 L 210 60 ' +
  'C 222 60 228 50 238 50 C 248 50 254 60 266 60 ' +
  'L 292 60 L 302 70 L 318 14 L 334 94 L 346 60 ' +
  'L 372 60 C 386 60 394 42 408 42 C 422 42 430 60 444 60 ' +
  'L 640 60';

export function hasCompletedIntro(): boolean {
  if (import.meta.env.DEV) {
    return false;
  }
  try {
    return typeof window !== 'undefined' && window.sessionStorage.getItem(INTRO_STORAGE_KEY) === '1';
  } catch {
    return false;
  }
}

export function markIntroCompleted(): void {
  if (import.meta.env.DEV) {
    return;
  }
  try {
    if (typeof window !== 'undefined') {
      window.sessionStorage.setItem(INTRO_STORAGE_KEY, '1');
    }
  } catch {
    // Ignore unavailable storage (e.g., restricted privacy mode)
  }
}

export function prefersReducedMotion(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false;
  }
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

interface PreloaderProps {
  onComplete: () => void;
}

export function Preloader({ onComplete }: PreloaderProps) {
  const overlayRef = useRef<HTMLDivElement>(null);
  const introEcgLayerRef = useRef<HTMLDivElement>(null);
  const introEcgPathRef = useRef<SVGPathElement>(null);
  const dohLayerRef = useRef<HTMLDivElement>(null);
  const fcscLayerRef = useRef<HTMLDivElement>(null);

  const masterTlRef = useRef<gsap.core.Timeline | null>(null);
  const exitStartedRef = useRef(false);
  const onCompleteRef = useRef(onComplete);
  onCompleteRef.current = onComplete;

  const finishIntro = useCallback(() => {
    markIntroCompleted();
    onCompleteRef.current();
  }, []);

  // Preload official assets without blocking the UI if unavailable
  useEffect(() => {
    const img1 = new Image();
    img1.src = '/assets/logos/drops-of-hope.png';
    const img2 = new Image();
    img2.src = '/assets/logos/fcsc.png';
  }, []);

  // Prevent background scrolling while intro is active
  useEffect(() => {
    const prevHtmlOverflow = document.documentElement.style.overflow;
    const prevBodyOverflow = document.body.style.overflow;
    document.documentElement.style.overflow = 'hidden';
    document.body.style.overflow = 'hidden';

    return () => {
      document.documentElement.style.overflow = prevHtmlOverflow;
      document.body.style.overflow = prevBodyOverflow;
    };
  }, []);

  const handleSkip = useCallback(() => {
    if (exitStartedRef.current) return;
    exitStartedRef.current = true;

    masterTlRef.current?.kill();
    masterTlRef.current = null;
    markIntroCompleted();

    const overlay = overlayRef.current;
    if (!overlay) {
      onCompleteRef.current();
      return;
    }

    gsap.to(overlay, {
      opacity: 0,
      y: -12,
      duration: 0.35,
      ease: 'power2.inOut',
      onComplete: () => onCompleteRef.current(),
    });
  }, []);

  // Allow keyboard Escape to dismiss gracefully
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        handleSkip();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [handleSkip]);

  // Coordinated 5.0-second GSAP master timeline
  useLayoutEffect(() => {
    if (prefersReducedMotion()) {
      finishIntro();
      return;
    }

    const overlay = overlayRef.current;
    const introEcgPath = introEcgPathRef.current;
    if (!overlay || !introEcgPath) {
      finishIntro();
      return;
    }

    exitStartedRef.current = false;

    const ctx = gsap.context(() => {
      const q = gsap.utils.selector(overlay);
      const pathLen = (el: Element | null, fallback: number) =>
        el && 'getTotalLength' in el && typeof (el as SVGGeometryElement).getTotalLength === 'function'
          ? (el as SVGGeometryElement).getTotalLength()
          : fallback;

      const introLen = pathLen(introEcgPath, 760);
      const dohEcgEl = q('.doh-ecg-connector')[0] ?? null;
      const dohEcgLen = pathLen(dohEcgEl, 180);

      const fcscFigureStroke = q('.fcsc-mask-figure')[0] ?? null;
      const fcscFStroke = q('.fcsc-mask-f')[0] ?? null;
      const fcscC1Stroke = q('.fcsc-mask-c1')[0] ?? null;
      const fcscSStroke = q('.fcsc-mask-s')[0] ?? null;
      const fcscC2Stroke = q('.fcsc-mask-c2')[0] ?? null;

      const figLen = pathLen(fcscFigureStroke, 240);
      const fLen = pathLen(fcscFStroke, 220);
      const c1Len = pathLen(fcscC1Stroke, 180);
      const sLen = pathLen(fcscSStroke, 290);
      const c2Len = pathLen(fcscC2Stroke, 180);

      // Initial deterministic states (pure #FFFFFF screen)
      gsap.set(overlay, { opacity: 1, y: 0 });
      gsap.set(introEcgLayerRef.current, { opacity: 1, scaleX: 1 });
      gsap.set(introEcgPath, {
        strokeDasharray: introLen,
        strokeDashoffset: introLen,
      });

      gsap.set(dohLayerRef.current, { opacity: 1, y: 0 });
      gsap.set(dohEcgEl, {
        strokeDasharray: dohEcgLen,
        strokeDashoffset: dohEcgLen,
        opacity: 1,
      });
      gsap.set(q('.doh-drop-mask-rect'), { attr: { y: 74, height: 0 } });
      gsap.set(q('.doh-drop-group'), { scale: 0.94, transformOrigin: '50% 60%' });
      gsap.set(q('.doh-letter-seq'), { opacity: 0, y: 5 });
      gsap.set(q('.doh-heart-core'), { opacity: 0, scale: 0.7, transformOrigin: '50% 50%' });
      gsap.set(q('.doh-support-item'), { opacity: 0, y: 4 });

      gsap.set(fcscLayerRef.current, { opacity: 0, y: 0 });
      gsap.set(fcscFigureStroke, { strokeDasharray: figLen, strokeDashoffset: figLen });
      gsap.set(q('.fcsc-figure-head'), { opacity: 0, scale: 0.78, transformOrigin: '50% 50%' });
      gsap.set(fcscFStroke, { strokeDasharray: fLen, strokeDashoffset: fLen });
      gsap.set(fcscC1Stroke, { strokeDasharray: c1Len, strokeDashoffset: c1Len });
      gsap.set(fcscSStroke, { strokeDasharray: sLen, strokeDashoffset: sLen });
      gsap.set(fcscC2Stroke, { strokeDasharray: c2Len, strokeDashoffset: c2Len });
      gsap.set(q('.fcsc-sliit-mask-rect'), { attr: { width: 0 } });
      gsap.set(q('.fcsc-tagline-mask-rect'), { attr: { width: 0 } });
      gsap.set([q('.fcsc-sliit-group'), q('.fcsc-tagline-group')], { opacity: 0, y: 4 });

      const tl = gsap.timeline({
        defaults: { overwrite: 'auto' },
        onComplete: () => {
          if (!exitStartedRef.current) {
            exitStartedRef.current = true;
            finishIntro();
          }
        },
      });

      masterTlRef.current = tl;

      // ------------------------------------------------------------------
      // 0.0 – 1.0s — HEARTBEAT
      // ------------------------------------------------------------------
      tl.to(
        introEcgPath,
        {
          strokeDashoffset: 0,
          duration: 0.92,
          ease: 'power2.inOut',
        },
        0,
      )

        // ------------------------------------------------------------------
        // 1.0 – 2.6s — DROPS OF HOPE LOGO ASSEMBLY
        // ------------------------------------------------------------------
        .to(
          introEcgLayerRef.current,
          {
            opacity: 0,
            scaleX: 0.45,
            duration: 0.35,
            ease: 'power2.inOut',
          },
          0.95,
        )
        .to(
          dohEcgEl,
          {
            strokeDashoffset: 0,
            duration: 0.55,
            ease: 'power2.out',
          },
          1.0,
        )
        // Blood drop symbol revealed via clean vector mask
        .to(
          q('.doh-drop-mask-rect'),
          {
            attr: { y: 22, height: 52 },
            duration: 0.5,
            ease: 'power3.out',
          },
          1.12,
        )
        .to(
          q('.doh-drop-group'),
          {
            scale: 1,
            duration: 0.5,
            ease: 'power3.out',
          },
          1.12,
        )
        // Sequential letterform reveals (DR, PS, OF, H, O, PE)
        .to(
          q('.doh-letter-seq'),
          {
            opacity: 1,
            y: 0,
            duration: 0.36,
            stagger: 0.055,
            ease: 'power2.out',
          },
          1.26,
        )
        .to(
          q('.doh-heart-core'),
          {
            opacity: 1,
            scale: 1,
            duration: 0.32,
            ease: 'power2.out',
          },
          1.56,
        )
        .to(
          q('.doh-support-item'),
          {
            opacity: 1,
            y: 0,
            duration: 0.3,
            stagger: 0.07,
            ease: 'power2.out',
          },
          1.68,
        )

        // ------------------------------------------------------------------
        // 2.6 – 4.2s — FCSC LOGO ASSEMBLY
        // ------------------------------------------------------------------
        .to(
          dohLayerRef.current,
          {
            opacity: 0,
            y: -8,
            duration: 0.32,
            ease: 'power2.inOut',
          },
          2.55,
        )
        .set(fcscLayerRef.current, { opacity: 1 }, 2.8)
        // Orange human figure path drawing + head reveal
        .to(
          fcscFigureStroke,
          {
            strokeDashoffset: 0,
            duration: 0.45,
            ease: 'power2.out',
          },
          2.82,
        )
        .to(
          q('.fcsc-figure-head'),
          {
            opacity: 1,
            scale: 1,
            duration: 0.28,
            ease: 'power2.out',
          },
          3.04,
        )
        // Choreographed sequential F-C-S-C path drawing
        .to(
          fcscFStroke,
          { strokeDashoffset: 0, duration: 0.32, ease: 'power2.inOut' },
          3.12,
        )
        .to(
          fcscC1Stroke,
          { strokeDashoffset: 0, duration: 0.3, ease: 'power2.inOut' },
          3.26,
        )
        .to(
          fcscSStroke,
          { strokeDashoffset: 0, duration: 0.34, ease: 'power2.inOut' },
          3.38,
        )
        .to(
          fcscC2Stroke,
          { strokeDashoffset: 0, duration: 0.3, ease: 'power2.inOut' },
          3.54,
        )
        // SLIIT lettering and tagline reveal
        .to(
          q('.fcsc-sliit-group'),
          { opacity: 1, y: 0, duration: 0.28, ease: 'power2.out' },
          3.68,
        )
        .to(
          q('.fcsc-sliit-mask-rect'),
          { attr: { width: 76 }, duration: 0.3, ease: 'power2.out' },
          3.68,
        )
        .to(
          q('.fcsc-tagline-group'),
          { opacity: 1, y: 0, duration: 0.3, ease: 'power2.out' },
          3.84,
        )
        .to(
          q('.fcsc-tagline-mask-rect'),
          { attr: { width: 352 }, duration: 0.34, ease: 'power2.out' },
          3.84,
        )

        // ------------------------------------------------------------------
        // 4.2 – 5.0s — HOMEPAGE TRANSITION (hold briefly, then clean lift)
        // ------------------------------------------------------------------
        .to(
          fcscLayerRef.current,
          {
            opacity: 0,
            y: -14,
            duration: 0.42,
            ease: 'power2.inOut',
          },
          4.48,
        )
        .to(
          overlay,
          {
            opacity: 0,
            duration: 0.44,
            ease: 'power2.inOut',
          },
          4.56,
        );
    }, overlay);

    return () => {
      masterTlRef.current = null;
      ctx.revert();
    };
  }, [finishIntro]);

  return (
    <div
      ref={overlayRef}
      className="doh-preloader"
      role="dialog"
      aria-modal="true"
      aria-label="Drops of Hope and FCSC Brand Introduction"
    >
      <div className="doh-preloader__stage">
        {/* Phase 01: Thin Crimson ECG Heartbeat Line */}
        <div ref={introEcgLayerRef} className="doh-preloader__ecg-layer">
          <svg viewBox="0 0 640 120" className="doh-preloader__ecg-svg" aria-hidden="true">
            <path ref={introEcgPathRef} d={INTRO_ECG_PATH_D} className="doh-preloader__ecg-path" />
          </svg>
        </div>

        {/* Phase 02: Drops of Hope Official Vector Logo */}
        <div ref={dohLayerRef} className="doh-preloader__logo-layer">
          <DropsOfHopeLogoSvg />
        </div>

        {/* Phase 03: FCSC — SLIIT Official Vector Logo */}
        <div ref={fcscLayerRef} className="doh-preloader__logo-layer">
          <FcscLogoSvg />
        </div>
      </div>

      {/* Keyboard & screen-reader accessible skip control without visual clutter */}
      <button type="button" onClick={handleSkip} className="doh-preloader__skip-sr">
        Skip Intro
      </button>
    </div>
  );
}
