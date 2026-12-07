// @refresh reset
import { useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { ArrowDown, ArrowUp, Camera, Expand } from 'lucide-react';
import { Container } from '@/components/common/Container';
import {
  JOURNEY_COPY,
  JOURNEY_GALLERY_DATA,
  JOURNEY_LOAD_MORE_STEP,
  JOURNEY_PAGE_SIZE,
  JOURNEY_YEARS,
  type JourneyYear,
} from '@/data/journeyGalleryConfig';
import { GalleryLightbox } from '@/features/gallery/GalleryLightbox';
import { useGsapContext } from '@/hooks/useGsapContext';
import { useIsIntroActive } from '@/hooks/useIntroState';
import { cn } from '@/utils/cn';

gsap.registerPlugin(ScrollTrigger);

/**
 * Returns asymmetric editorial grid classes:
 * - First 5 photos: flush 1-screen bento (1 large 6-col x 2-row featured photo + 4 compact 3-col photos)
 * - Expanded photos (index >= 5): asymmetric 3-up editorial rows with automatic remainder handling
 */
function getEditorialSlotClasses(index: number, totalVisible: number): string {
  if (index < 5) {
    if (index === 0) {
      return 'col-span-2 lg:col-span-6 lg:row-span-2 h-[200px] min-[375px]:h-[220px] sm:h-[260px] lg:h-[388px]';
    }
    return 'col-span-1 lg:col-span-3 h-[135px] min-[375px]:h-[150px] sm:h-[180px] lg:h-[186px]';
  }

  const extraIndex = index - 5;
  const extraTotal = totalVisible - 5;

  // Avoid an awkward 1-tile orphan row (e.g., 7 extra photos -> 3-up row + 4-up balanced row)
  if (extraTotal >= 4 && extraTotal % 3 === 1 && extraIndex >= extraTotal - 4) {
    return 'col-span-1 lg:col-span-3 h-[170px] sm:h-[220px] lg:h-[240px]';
  }

  const rowIndex = Math.floor(extraIndex / 3);
  const posInRow = extraIndex % 3;
  const remainingInRow = extraTotal - rowIndex * 3;

  if (remainingInRow === 1) {
    return 'col-span-2 sm:col-span-1 lg:col-span-4 h-[190px] sm:h-[230px] lg:h-[250px]';
  }
  if (remainingInRow === 2) {
    return posInRow === 0
      ? 'col-span-2 sm:col-span-1 lg:col-span-7 h-[190px] sm:h-[240px] lg:h-[270px]'
      : 'col-span-2 sm:col-span-1 lg:col-span-5 h-[190px] sm:h-[240px] lg:h-[270px]';
  }

  const patterns = [
    ['lg:col-span-5', 'lg:col-span-3', 'lg:col-span-4'],
    ['lg:col-span-3', 'lg:col-span-5', 'lg:col-span-4'],
    ['lg:col-span-4', 'lg:col-span-5', 'lg:col-span-3'],
  ] as const;

  const rowPattern = patterns[rowIndex % patterns.length];
  const mobileSpan = posInRow === 2 ? 'col-span-2 lg:col-span-4' : 'col-span-1';

  return `${mobileSpan} ${rowPattern[posInRow]} h-[170px] sm:h-[220px] lg:h-[260px]`;
}

/**
 * Step 05 "Our Journey" Interactive Editorial Photo Gallery.
 */
export function OurJourneySection() {
  const sectionRef = useRef<HTMLElement>(null);
  const headingRef = useRef<HTMLDivElement>(null);
  const tabRefs = useRef<Array<HTMLButtonElement | null>>([]);
  const isIntroActive = useIsIntroActive();
  const prefersReducedMotion = useReducedMotion();

  const [selectedYear, setSelectedYear] = useState<JourneyYear>(2026);
  const [extraCount, setExtraCount] = useState<number>(0);
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null);

  const activeCollection = JOURNEY_GALLERY_DATA[selectedYear];
  const yearPhotos = activeCollection.photos;
  const visibleCount = Math.min(JOURNEY_PAGE_SIZE + extraCount, yearPhotos.length);
  const visiblePhotos = yearPhotos.slice(0, visibleCount);
  const hasMore = visibleCount < yearPhotos.length;
  const isExpanded = visibleCount > JOURNEY_PAGE_SIZE;

  useGsapContext(
    sectionRef,
    () => {
      if (isIntroActive || !headingRef.current) return;

      const tl = gsap.timeline({
        scrollTrigger: {
          trigger: headingRef.current,
          start: 'top 86%',
          once: true,
        },
      });

      tl.from('.journey-reveal', {
        y: 18,
        opacity: 0,
        duration: 0.7,
        stagger: 0.09,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
      });

      ScrollTrigger.refresh();
    },
    [isIntroActive],
  );

  const handleSelectYear = (year: JourneyYear) => {
    if (year === selectedYear) return;
    setSelectedYear(year);
    setExtraCount(0);
    setLightboxIndex(null);
  };

  const handleTabKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>, idx: number) => {
    let nextIdx: number | null = null;
    if (event.key === 'ArrowRight') nextIdx = (idx + 1) % JOURNEY_YEARS.length;
    else if (event.key === 'ArrowLeft')
      nextIdx = (idx - 1 + JOURNEY_YEARS.length) % JOURNEY_YEARS.length;
    else if (event.key === 'Home') nextIdx = 0;
    else if (event.key === 'End') nextIdx = JOURNEY_YEARS.length - 1;

    if (nextIdx !== null) {
      event.preventDefault();
      const targetYear = JOURNEY_YEARS[nextIdx];
      handleSelectYear(targetYear);
      tabRefs.current[nextIdx]?.focus();
    }
  };

  const handleViewMore = () => {
    setExtraCount((prev) => {
      const nextExtra = prev + JOURNEY_LOAD_MORE_STEP;
      const maxExtra = Math.max(0, yearPhotos.length - JOURNEY_PAGE_SIZE);
      return maxExtra - nextExtra <= 2 ? maxExtra : Math.min(nextExtra, maxExtra);
    });
  };

  const handleShowLess = () => {
    setExtraCount(0);
    sectionRef.current?.scrollIntoView({ behavior: prefersReducedMotion ? 'auto' : 'smooth' });
  };

  return (
    <section
      ref={sectionRef}
      id="journey"
      aria-labelledby="journey-heading"
      className="scroll-mt-14 border-t border-border bg-surface py-8 sm:scroll-mt-16 sm:py-10 lg:flex lg:min-h-[calc(100svh-4rem)] lg:flex-col lg:justify-center lg:py-7"
    >
      <Container>
        {/* Editorial Heading + Horizontal Year Selector */}
        <div
          ref={headingRef}
          className="flex flex-col gap-5 border-b border-border pb-4 lg:flex-row lg:items-end lg:justify-between"
        >
          <div className="max-w-xl">
            <p className="journey-reveal text-[11px] font-bold tracking-[0.22em] text-crimson uppercase">
              {JOURNEY_COPY.eyebrow}
            </p>
            <h2
              id="journey-heading"
              className="journey-reveal mt-1.5 font-display text-2xl leading-[1.06] font-bold tracking-[-0.025em] text-[#171717] uppercase sm:text-3xl lg:text-[2.15rem]"
            >
              {JOURNEY_COPY.heading}
            </h2>
            <p className="journey-reveal mt-2 text-xs leading-relaxed text-[#666666] sm:text-sm">
              {JOURNEY_COPY.description}
            </p>
          </div>

          {/* Horizontal Year Navigation (2026 | 2025 | 2024) */}
          <div className="journey-reveal flex flex-col items-start gap-1.5 lg:items-end">
            <div
              role="tablist"
              aria-label="Campaign gallery years"
              className="inline-flex items-center border-b border-border"
            >
              {JOURNEY_YEARS.map((year, idx) => {
                const isSelected = year === selectedYear;
                return (
                  <div key={year} className="flex items-center">
                    {idx > 0 ? (
                      <span aria-hidden="true" className="mx-1 h-3.5 w-px bg-border sm:mx-2" />
                    ) : null}
                    <button
                      ref={(el) => {
                        tabRefs.current[idx] = el;
                      }}
                      type="button"
                      role="tab"
                      id={`journey-tab-${year}`}
                      aria-selected={isSelected}
                      aria-controls={`journey-panel-${year}`}
                      tabIndex={isSelected ? 0 : -1}
                      onClick={() => handleSelectYear(year)}
                      onKeyDown={(e) => handleTabKeyDown(e, idx)}
                      className={cn(
                        'relative min-h-11 px-3 py-2 font-display text-sm font-bold tracking-[0.06em] transition-colors duration-200 cursor-pointer sm:px-4 sm:text-base focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-crimson',
                        isSelected ? 'text-crimson' : 'text-[#737373] hover:text-[#171717]',
                      )}
                    >
                      <span>{year}</span>
                      {isSelected ? (
                        <motion.span
                          layoutId="journey-year-indicator"
                          transition={{
                            duration: prefersReducedMotion ? 0 : 0.28,
                            ease: [0.22, 1, 0.36, 1],
                          }}
                          aria-hidden="true"
                          className="absolute inset-x-2 -bottom-px h-[2.5px] bg-crimson"
                        />
                      ) : null}
                    </button>
                  </div>
                );
              })}
            </div>

            <p className="text-[10px] font-semibold tracking-[0.2em] text-[#737373] uppercase">
              {activeCollection.editionLabel}
              {yearPhotos.length > 0 ? ` · ${yearPhotos.length} MOMENTS` : ''}
            </p>
          </div>
        </div>

        {/* Crossfading Year Panel */}
        <AnimatePresence mode="wait">
          <motion.div
            key={selectedYear}
            role="tabpanel"
            id={`journey-panel-${selectedYear}`}
            aria-labelledby={`journey-tab-${selectedYear}`}
            initial={prefersReducedMotion ? false : { opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={prefersReducedMotion ? { opacity: 0 } : { opacity: 0, y: -8 }}
            transition={{ duration: prefersReducedMotion ? 0 : 0.3, ease: [0.22, 1, 0.36, 1] }}
            className="mt-5"
          >
            {visiblePhotos.length > 0 ? (
              <>
                <div className="grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-12">
                  {visiblePhotos.map((photo, idx) => {
                    const tileClass = getEditorialSlotClasses(idx, visiblePhotos.length);
                    const animOrder = idx < 5 ? idx : (idx - 5) % JOURNEY_LOAD_MORE_STEP;

                    return (
                      <motion.button
                        key={photo.id}
                        type="button"
                        onClick={() => setLightboxIndex(idx)}
                        initial={prefersReducedMotion ? false : { opacity: 0, y: 14 }}
                        animate={{ opacity: 1, y: 0 }}
                        transition={{
                          duration: prefersReducedMotion ? 0 : 0.45,
                          delay: prefersReducedMotion ? 0 : animOrder * 0.05,
                          ease: [0.22, 1, 0.36, 1],
                        }}
                        aria-label={`View ${photo.alt} in fullscreen`}
                        className={cn(
                          'group relative w-full overflow-hidden bg-ivory-warm text-left cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-crimson',
                          tileClass,
                        )}
                      >
                        <img
                          src={photo.src}
                          alt={photo.alt}
                          loading={idx < 5 ? 'eager' : 'lazy'}
                          decoding="async"
                          style={{ objectPosition: photo.objectPosition ?? '50% 35%' }}
                          className="h-full w-full object-cover transition-transform duration-500 ease-out group-hover:scale-[1.04]"
                        />

                        <span
                          aria-hidden="true"
                          className="pointer-events-none absolute inset-0 bg-gradient-to-t from-black/35 via-transparent to-transparent opacity-0 transition-opacity duration-300 group-hover:opacity-100"
                        />
                        <span
                          aria-hidden="true"
                          className="pointer-events-none absolute right-2.5 bottom-2.5 inline-flex h-8 w-8 items-center justify-center rounded-full bg-white/92 text-[#171717] opacity-0 shadow-sm transition-all duration-300 group-hover:translate-y-0 group-hover:opacity-100 translate-y-1"
                        >
                          <Expand className="h-3.5 w-3.5" />
                        </span>
                      </motion.button>
                    );
                  })}
                </div>

                {/* Bottom-Right View More / Show Less Trigger */}
                {hasMore || isExpanded ? (
                  <div className="mt-4 flex justify-end gap-3">
                    {hasMore ? (
                      <button
                        type="button"
                        onClick={handleViewMore}
                        className="inline-flex min-h-11 items-center gap-2 rounded-full border border-[#171717]/20 bg-surface px-5 py-2 font-display text-[11px] font-bold tracking-[0.18em] text-[#171717] uppercase transition-all duration-200 hover:border-crimson hover:bg-crimson hover:text-white cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-crimson"
                      >
                        <span>{JOURNEY_COPY.viewMoreLabel}</span>
                        <ArrowDown className="h-3.5 w-3.5" aria-hidden="true" />
                      </button>
                    ) : (
                      <button
                        type="button"
                        onClick={handleShowLess}
                        className="inline-flex min-h-11 items-center gap-2 rounded-full border border-[#171717]/20 bg-surface px-5 py-2 font-display text-[11px] font-bold tracking-[0.18em] text-[#171717] uppercase transition-all duration-200 hover:border-crimson hover:bg-crimson hover:text-white cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-crimson"
                      >
                        <span>SHOW LESS</span>
                        <ArrowUp className="h-3.5 w-3.5" aria-hidden="true" />
                      </button>
                    )}
                  </div>
                ) : null}
              </>
            ) : (
              <div className="flex min-h-[260px] flex-col items-center justify-center border border-border bg-ivory/70 px-6 py-12 text-center sm:min-h-[340px]">
                <Camera className="h-6 w-6 text-crimson/70" aria-hidden="true" />
                <p className="mt-4 font-display text-lg font-semibold tracking-tight text-[#171717] sm:text-xl">
                  {selectedYear} Campaign Archive
                </p>
                <p className="mt-2 max-w-md text-sm text-[#666666]">
                  {JOURNEY_COPY.emptyStateMessage}
                </p>
              </div>
            )}
          </motion.div>
        </AnimatePresence>
      </Container>

      <GalleryLightbox
        photos={yearPhotos}
        activeIndex={lightboxIndex}
        year={selectedYear}
        onClose={() => setLightboxIndex(null)}
        onNavigate={setLightboxIndex}
      />
    </section>
  );
}
