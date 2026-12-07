import { useEffect, useMemo, useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { Camera } from 'lucide-react';
import { DropsOfHopeLogoSvg } from '@/components/preloader/DropsOfHopeLogoSvg';
import {
  COLLAGE_SLOTS,
  COLLAGE_TIMING,
  type CollageSlotConfig,
} from '@/data/collageConfig';

interface ColumnGeometry {
  key: string;
  left: string;
  width: string;
  clipPath: string;
  responsiveVisibility: string;
  slots: Array<{ id: string; heightClass: string }>;
}

/**
 * Diagonal column layout matching the panoramic reference composition:
 * - Desktop (lg+): 3 left slanted columns (5 slots) + fixed center + 3 right slanted columns (5 slots)
 * - Tablet (md..lg): 2 left slanted columns (3 slots) + fixed center + 2 right slanted columns (3 slots)
 * - Mobile (<md): 1 left slanted column + wide center + 1 right slanted column
 *
 * Constant pixel slants keep all diagonal 4px pure-white separators strictly parallel.
 */
const COLLAGE_COLUMNS: ColumnGeometry[] = [
  // Desktop Left (0% .. 32%)
  {
    key: 'd-left-1',
    left: '0%',
    width: 'calc(7.5% + 48px)',
    clipPath: 'polygon(0 0, calc(100% - 48px - 2px) 0, calc(100% - 2px) 100%, 0 100%)',
    responsiveVisibility: 'hidden lg:flex',
    slots: [{ id: 'left-01', heightClass: 'h-full' }],
  },
  {
    key: 'd-left-2',
    left: '7.5%',
    width: 'calc(12.5% + 48px)',
    clipPath: 'polygon(2px 0, calc(100% - 48px - 2px) 0, calc(100% - 2px) 100%, 50px 100%)',
    responsiveVisibility: 'hidden lg:flex',
    slots: [
      { id: 'left-02-top', heightClass: 'h-[48%]' },
      { id: 'left-02-bottom', heightClass: 'flex-1' },
    ],
  },
  {
    key: 'd-left-3',
    left: '20%',
    width: 'calc(12% + 48px)',
    clipPath: 'polygon(2px 0, calc(100% - 48px - 2px) 0, calc(100% - 2px) 100%, 50px 100%)',
    responsiveVisibility: 'hidden lg:flex',
    slots: [
      { id: 'left-03-top', heightClass: 'h-[46%]' },
      { id: 'left-03-bottom', heightClass: 'flex-1' },
    ],
  },

  // Desktop Right (68% .. 100%)
  {
    key: 'd-right-1',
    left: 'calc(68% - 48px)',
    width: 'calc(12% + 48px)',
    clipPath: 'polygon(50px 0, calc(100% - 2px) 0, calc(100% - 48px - 2px) 100%, 2px 100%)',
    responsiveVisibility: 'hidden lg:flex',
    slots: [
      { id: 'right-01-top', heightClass: 'h-[45%]' },
      { id: 'right-01-bottom', heightClass: 'flex-1' },
    ],
  },
  {
    key: 'd-right-2',
    left: 'calc(80% - 48px)',
    width: 'calc(12.5% + 48px)',
    clipPath: 'polygon(50px 0, calc(100% - 2px) 0, calc(100% - 48px - 2px) 100%, 2px 100%)',
    responsiveVisibility: 'hidden lg:flex',
    slots: [
      { id: 'right-02-top', heightClass: 'h-[40%]' },
      { id: 'right-02-bottom', heightClass: 'flex-1' },
    ],
  },
  {
    key: 'd-right-3',
    left: 'calc(92.5% - 48px)',
    width: 'calc(7.5% + 48px)',
    clipPath: 'polygon(50px 0, 100% 0, 100% 100%, 2px 100%)',
    responsiveVisibility: 'hidden lg:flex',
    slots: [{ id: 'right-03', heightClass: 'h-full' }],
  },

  // Tablet Left & Right (md..lg)
  {
    key: 't-left-1',
    left: '0%',
    width: 'calc(15% + 36px)',
    clipPath: 'polygon(0 0, calc(100% - 36px - 2px) 0, calc(100% - 2px) 100%, 0 100%)',
    responsiveVisibility: 'hidden md:flex lg:hidden',
    slots: [{ id: 'left-01', heightClass: 'h-full' }],
  },
  {
    key: 't-left-2',
    left: '15%',
    width: 'calc(17% + 36px)',
    clipPath: 'polygon(2px 0, calc(100% - 36px - 2px) 0, calc(100% - 2px) 100%, 38px 100%)',
    responsiveVisibility: 'hidden md:flex lg:hidden',
    slots: [
      { id: 'left-03-top', heightClass: 'h-[47%]' },
      { id: 'left-03-bottom', heightClass: 'flex-1' },
    ],
  },
  {
    key: 't-right-1',
    left: 'calc(68% - 36px)',
    width: 'calc(17% + 36px)',
    clipPath: 'polygon(38px 0, calc(100% - 2px) 0, calc(100% - 36px - 2px) 100%, 2px 100%)',
    responsiveVisibility: 'hidden md:flex lg:hidden',
    slots: [
      { id: 'right-01-top', heightClass: 'h-[45%]' },
      { id: 'right-01-bottom', heightClass: 'flex-1' },
    ],
  },
  {
    key: 't-right-2',
    left: 'calc(85% - 36px)',
    width: 'calc(15% + 36px)',
    clipPath: 'polygon(38px 0, 100% 0, 100% 100%, 2px 100%)',
    responsiveVisibility: 'hidden md:flex lg:hidden',
    slots: [{ id: 'right-03', heightClass: 'h-full' }],
  },

  // Mobile Left & Right (<md)
  {
    key: 'm-left-1',
    left: '0%',
    width: 'calc(18% + 22px)',
    clipPath: 'polygon(0 0, calc(100% - 22px - 2px) 0, calc(100% - 2px) 100%, 0 100%)',
    responsiveVisibility: 'flex md:hidden',
    slots: [{ id: 'left-01', heightClass: 'h-full' }],
  },
  {
    key: 'm-right-1',
    left: 'calc(82% - 22px)',
    width: 'calc(18% + 22px)',
    clipPath: 'polygon(24px 0, 100% 0, 100% 100%, 2px 100%)',
    responsiveVisibility: 'flex md:hidden',
    slots: [{ id: 'right-03', heightClass: 'h-full' }],
  },
];

interface CollageSlotViewProps {
  slot: CollageSlotConfig;
  heightClass: string;
  activeIndex: number;
}

function CollageSlotView({ slot, heightClass, activeIndex }: CollageSlotViewProps) {
  const prefersReducedMotion = useReducedMotion();
  const [failedSrcs, setFailedSrcs] = useState<Record<string, true>>({});

  const validPhotos = slot.photos.filter((p) => !failedSrcs[p.src]);
  const hasPhotos = validPhotos.length > 0;
  const currentIdx = hasPhotos ? activeIndex % validPhotos.length : 0;
  const currentPhoto = hasPhotos ? validPhotos[currentIdx] : null;
  const prevPhoto =
    hasPhotos && validPhotos.length > 1
      ? validPhotos[(currentIdx - 1 + validPhotos.length) % validPhotos.length]
      : null;

  return (
    <div
      className={`relative w-full overflow-hidden ${heightClass}`}
      style={{ backgroundColor: slot.neutralTone }}
      data-collage-panel={slot.id}
    >
      {currentPhoto ? (
        <>
          {prevPhoto ? (
            <img
              src={prevPhoto.src}
              alt=""
              aria-hidden="true"
              className="absolute inset-0 h-full w-full object-cover"
              style={{ objectPosition: prevPhoto.objectPosition ?? '50% 40%' }}
              draggable={false}
            />
          ) : null}

          <motion.img
            key={currentPhoto.src}
            src={currentPhoto.src}
            alt={currentPhoto.alt}
            initial={prefersReducedMotion ? false : { opacity: 0, scale: 1.05 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{
              duration: prefersReducedMotion ? 0 : COLLAGE_TIMING.transitionDurationSec,
              ease: [0.22, 1, 0.36, 1],
            }}
            onError={() =>
              setFailedSrcs((prev) => ({
                ...prev,
                [currentPhoto.src]: true,
              }))
            }
            className="relative z-10 h-full w-full object-cover"
            style={{ objectPosition: currentPhoto.objectPosition ?? '50% 40%' }}
            draggable={false}
          />
        </>
      ) : (
        <div
          className="flex h-full w-full flex-col items-center justify-center p-2 text-center"
          style={{ backgroundColor: slot.neutralTone }}
        >
          <div className="flex flex-col items-center gap-1 opacity-50">
            <Camera className="h-3.5 w-3.5 text-ink-muted" aria-hidden="true" />
            <span className="font-display text-[10px] font-semibold tracking-[0.2em] text-ink-muted uppercase">
              {slot.slotNumber}
            </span>
          </div>
        </div>
      )}
    </div>
  );
}

/**
 * Full-width panoramic diagonal photographic collage with fixed central Drops of Hope branding.
 */
export function DiagonalCollageSection() {
  const prefersReducedMotion = useReducedMotion();
  const [isHovered, setIsHovered] = useState(false);
  const [isTabHidden, setIsTabHidden] = useState(
    () => typeof document !== 'undefined' && document.hidden,
  );
  const [slotIndices, setSlotIndices] = useState<Record<string, number>>(() =>
    Object.fromEntries(COLLAGE_SLOTS.map((s) => [s.id, 0])),
  );

  const slotMap = useMemo(
    () => Object.fromEntries(COLLAGE_SLOTS.map((s) => [s.id, s])),
    [],
  );

  const isPaused = isHovered || isTabHidden || Boolean(prefersReducedMotion);

  useEffect(() => {
    const onVisibilityChange = () => {
      setIsTabHidden(document.hidden);
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => document.removeEventListener('visibilitychange', onVisibilityChange);
  }, []);

  useEffect(() => {
    if (isPaused) return;

    const staggerTimers: number[] = [];

    const intervalId = window.setInterval(() => {
      COLLAGE_SLOTS.forEach((slot, index) => {
        if (slot.photos.length <= 1) return;

        const timerId = window.setTimeout(() => {
          setSlotIndices((prev) => ({
            ...prev,
            [slot.id]: ((prev[slot.id] ?? 0) + 1) % slot.photos.length,
          }));
        }, index * COLLAGE_TIMING.staggerStepMs);

        staggerTimers.push(timerId);
      });
    }, COLLAGE_TIMING.intervalMs);

    return () => {
      window.clearInterval(intervalId);
      staggerTimers.forEach((id) => window.clearTimeout(id));
    };
  }, [isPaused]);

  return (
    <div
      id="our-journey"
      aria-label="Drops of Hope Campaign Panoramic Collage"
      className="relative w-full overflow-hidden bg-surface select-none"
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={() => setIsHovered(false)}
    >
      <div className="relative h-[210px] w-full bg-surface min-[375px]:h-[235px] sm:h-[280px] md:h-[310px] lg:h-[clamp(260px,42svh,365px)]">
        {COLLAGE_COLUMNS.map((col) => (
          <div
            key={col.key}
            className={`absolute inset-y-0 flex-col gap-[4px] bg-surface ${col.responsiveVisibility}`}
            style={{
              left: col.left,
              width: col.width,
              clipPath: col.clipPath,
            }}
          >
            {col.slots.map((slotRef) => {
              const slot = slotMap[slotRef.id];
              if (!slot) return null;
              return (
                <CollageSlotView
                  key={`${col.key}-${slot.id}`}
                  slot={slot}
                  heightClass={slotRef.heightClass}
                  activeIndex={slotIndices[slot.id] ?? 0}
                />
              );
            })}
          </div>
        ))}

        {/* Fixed Central Drops of Hope Branding Panel */}
        {/* Mobile (<md) */}
        <div
          className="absolute inset-y-0 left-[18%] z-20 flex w-[64%] items-center justify-center md:hidden"
          style={{
            clipPath: 'polygon(2px 0, calc(100% - 2px) 0, calc(100% - 24px) 100%, 24px 100%)',
          }}
        >
          <CenterBrandingContent />
        </div>

        {/* Tablet (md..lg) */}
        <div
          className="absolute inset-y-0 left-[32%] z-20 hidden w-[36%] items-center justify-center md:flex lg:hidden"
          style={{
            clipPath: 'polygon(2px 0, calc(100% - 2px) 0, calc(100% - 38px) 100%, 38px 100%)',
          }}
        >
          <CenterBrandingContent />
        </div>

        {/* Desktop (lg+) */}
        <div
          className="absolute inset-y-0 left-[32%] z-20 hidden w-[36%] items-center justify-center lg:flex"
          style={{
            clipPath: 'polygon(2px 0, calc(100% - 2px) 0, calc(100% - 50px) 100%, 50px 100%)',
          }}
        >
          <CenterBrandingContent />
        </div>
      </div>
    </div>
  );
}

function CenterBrandingContent() {
  return (
    <div className="relative flex h-full w-full flex-col items-center justify-center overflow-hidden bg-ink px-6 text-center">
      {/* Stationary original campaign group photograph */}
      <img
        src="/assets/gallery/drops-of-hope-team-group.jpg"
        alt="Drops of Hope FCSC SLIIT organizing team at the campaign entrance"
        className="pointer-events-none absolute inset-0 h-full w-full object-cover object-[50%_38%]"
        draggable={false}
      />

      {/* Subtle blur + radial contrast overlay for crisp logo readability without hiding the photo */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 backdrop-blur-[1.5px]"
        style={{
          background:
            'radial-gradient(ellipse 62% 54% at 50% 48%, rgba(255,255,255,0.92) 0%, rgba(255,255,255,0.78) 38%, rgba(255,255,255,0.16) 72%, rgba(18,12,14,0.34) 100%)',
        }}
      />

      <div className="relative z-10 flex flex-col items-center">
        <DropsOfHopeLogoSvg className="!h-auto !w-[122px] min-[360px]:!w-[145px] sm:!w-[195px] lg:!w-[235px]" />
        <p className="mt-2 font-display text-[10px] font-semibold tracking-[0.24em] text-ink/85 uppercase sm:text-[11px]">
          FCSC · SLIIT
        </p>
      </div>
    </div>
  );
}
