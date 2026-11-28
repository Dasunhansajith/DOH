import { useId } from 'react';
import { cn } from '@/utils/cn';

interface DropsOfHopeLogoSvgProps {
  className?: string;
}

/**
 * Drops of Hope official logo rendered as 100% crisp, infinitely scalable SVG vector artwork.
 *
 * Uses unique per-instance IDs via `useId()` so multiple instances (preloader, navbar,
 * collage center panel) never collide on SVG clipPaths, masks, or gradients.
 */
export function DropsOfHopeLogoSvg({ className }: DropsOfHopeLogoSvgProps) {
  const uid = useId().replace(/:/g, '');
  const dropRevealMaskId = `${uid}-drop-reveal-mask`;
  const shellGradId = `${uid}-drop-shell-grad`;
  const coreGradId = `${uid}-drop-core-grad`;
  const glossGradId = `${uid}-gloss-grad`;
  const dropClipId = `${uid}-drop-vector-clip`;

  return (
    <svg
      viewBox="14 20 144 86"
      className={cn('doh-logo-svg', className)}
      role="img"
      aria-label="Drops of Hope by FCSC official logo"
    >
      <defs>
        {/* Clean vector reveal mask for the blood drop symbol */}
        <mask id={dropRevealMaskId}>
          <rect
            className="doh-drop-mask-rect"
            x="68"
            y="22"
            width="42"
            height="52"
            fill="white"
          />
        </mask>

        {/* Outer teardrop shading: bright crimson upper-left to deep maroon lower-right */}
        <linearGradient id={shellGradId} x1="22%" y1="12%" x2="88%" y2="92%">
          <stop offset="0%" stopColor="#D81219" />
          <stop offset="55%" stopColor="#AD0B11" />
          <stop offset="100%" stopColor="#420306" />
        </linearGradient>

        {/* Glossy inner crimson volume */}
        <radialGradient id={coreGradId} cx="42%" cy="44%" r="58%">
          <stop offset="0%" stopColor="#E3171F" />
          <stop offset="58%" stopColor="#BF0D14" />
          <stop offset="100%" stopColor="#6B0509" />
        </radialGradient>

        {/* Subtle inner white highlight sheen */}
        <linearGradient id={glossGradId} x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor="#FFFFFF" stopOpacity="0.98" />
          <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0.78" />
        </linearGradient>

        {/* Exact teardrop clip so internal shading and cradling hand hug the drop cleanly */}
        <clipPath id={dropClipId}>
          <path d="M 88 25.5 C 88 25.5 72.5 44.5 72.5 55.5 C 72.5 64.0 79.4 69.5 88.0 69.5 C 96.6 69.5 103.5 64.0 103.5 55.5 C 103.5 44.5 88 25.5 88 25.5 Z" />
        </clipPath>
      </defs>

      {/* Layer 1: Crimson ECG Connector Line linking HOPE's O to FCSC */}
      <g className="doh-ecg-layer">
        <path
          className="doh-ecg-connector"
          d="M 64.0 88.8 L 64.0 95.0 Q 64.0 97.4 66.5 97.4 L 74.8 97.4 L 76.6 94.5 L 78.4 97.4 L 80.1 100.8 L 82.2 89.8 L 84.3 101.4 L 86.0 97.4 L 101.4 97.4 Q 103.8 97.4 103.8 95.0 L 103.8 83.0 Q 103.8 80.6 106.2 80.6 L 115.8 80.6 L 117.5 83.2 L 119.4 80.6 L 121.2 71.2 L 123.2 84.4 L 125.2 80.6 L 146.2 80.6 Q 148.6 80.6 148.6 83.1 L 148.6 90.6"
          fill="none"
          stroke="#C21118"
          strokeWidth="1.2"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </g>

      {/* Layer 2: Pure Vector Blood Drop Symbol with Glossy Shading & Cradling Hand */}
      <g className="doh-drop-group" mask={`url(#${dropRevealMaskId})`}>
        <g clipPath={`url(#${dropClipId})`}>
          {/* Base drop shell */}
          <path
            d="M 88 25.5 C 88 25.5 72.5 44.5 72.5 55.5 C 72.5 64.0 79.4 69.5 88.0 69.5 C 96.6 69.5 103.5 64.0 103.5 55.5 C 103.5 44.5 88 25.5 88 25.5 Z"
            fill={`url(#${shellGradId})`}
          />

          {/* Inner bright glossy red core */}
          <path
            d="M 88.4 30.0 C 88.4 30.0 76.8 45.2 76.8 54.4 C 76.8 60.4 81.6 64.8 88.2 64.8 C 94.8 64.8 99.6 60.4 99.6 54.4 C 99.6 45.2 88.4 30.0 88.4 30.0 Z"
            fill={`url(#${coreGradId})`}
          />

          {/* Left curved white gloss highlight crescent */}
          <path
            d="M 86.4 31.8 C 82.2 37.8 75.4 46.8 75.4 55.2 C 75.4 57.6 76.0 59.5 77.2 61.1 C 76.5 59.2 76.4 57.2 76.8 54.8 C 77.8 47.4 83.4 38.4 86.4 31.8 Z"
            fill={`url(#${glossGradId})`}
          />

          {/* Secondary subtle upper-left inner drop sheen */}
          <path
            d="M 87.2 35.6 C 84.8 39.8 81.4 45.2 80.7 49.4 C 80.5 50.4 81.3 50.8 81.8 49.9 C 83.0 46.0 85.4 40.8 87.2 35.6 Z"
            fill="#FFFFFF"
            opacity="0.34"
          />

          {/* Subtle right rim highlight */}
          <path
            d="M 94.2 38.4 C 96.8 42.6 99.6 48.0 100.0 53.0 C 100.1 53.8 100.9 53.6 101.0 52.8 C 100.8 47.4 97.6 41.8 94.2 38.4 Z"
            fill="#FFFFFF"
            opacity="0.62"
          />

          {/* Cradling hand cradling the bottom curve of the blood drop */}
          <path
            d="M 76.0 60.6 C 77.4 58.6 80.2 57.0 83.8 56.8 C 86.4 56.6 88.8 57.2 90.4 58.2 C 91.2 58.7 91.1 59.6 90.1 59.8 C 88.4 60.1 86.6 59.8 84.8 60.4 C 86.8 61.0 89.2 61.4 91.6 61.2 C 94.6 60.9 97.6 59.4 99.6 57.5 C 100.2 56.9 101.1 57.5 100.7 58.4 C 99.3 61.6 96.4 64.8 92.2 66.2 C 88.0 67.6 82.8 67.0 78.8 64.6 C 77.2 63.6 76.0 62.2 76.0 60.6 Z"
            fill="#FFFFFF"
          />

          {/* Crisp maroon contour separating thumb & cupped palm */}
          <path
            d="M 83.4 60.4 C 85.8 60.8 88.6 61.2 91.4 60.9 C 93.4 60.7 95.4 59.9 96.8 59.0"
            fill="none"
            stroke="#7B070C"
            strokeWidth="0.72"
            strokeLinecap="round"
          />

          {/* Subtle lower-right deep shadow rim inside drop */}
          <path
            d="M 88.0 69.2 C 96.4 69.2 103.1 63.9 103.1 55.6 C 103.1 52.8 102.2 49.6 100.8 46.6 C 101.6 49.4 102.0 52.2 101.8 54.8 C 101.3 62.2 95.2 67.6 87.6 68.4 C 85.2 68.7 82.8 68.4 80.6 67.6 C 82.9 68.6 85.4 69.2 88.0 69.2 Z"
            fill="#320204"
            opacity="0.78"
          />
        </g>

        {/* Razor-sharp outer contour stroke */}
        <path
          d="M 88 25.5 C 88 25.5 72.5 44.5 72.5 55.5 C 72.5 64.0 79.4 69.5 88.0 69.5 C 96.6 69.5 103.5 64.0 103.5 55.5 C 103.5 44.5 88 25.5 88 25.5 Z"
          fill="none"
          stroke="#960B11"
          strokeWidth="0.65"
        />
      </g>

      {/* Layer 3: Main Upper Wordmark ("DR" + "PS") */}
      <g className="doh-upper-letters">
        <text
          className="doh-letter-seq"
          x="21.0"
          y="66.2"
          fill="#C40F17"
          fontFamily="Outfit, Manrope, sans-serif"
          fontWeight="800"
          fontSize="32.5"
          letterSpacing="-0.6"
        >
          DR
        </text>
        <text
          className="doh-letter-seq"
          x="108.0"
          y="66.2"
          fill="#C40F17"
          fontFamily="Outfit, Manrope, sans-serif"
          fontWeight="800"
          fontSize="32.5"
          letterSpacing="-0.4"
        >
          PS
        </text>
      </g>

      {/* Layer 4: "OF HOPE" + Centered Heart Inside O */}
      <g className="doh-hope-group">
        <text
          className="doh-letter-seq"
          x="21.2"
          y="78.8"
          fill="#1F1F24"
          fontFamily="Outfit, Manrope, sans-serif"
          fontWeight="700"
          fontSize="9.0"
          letterSpacing="0.4"
        >
          OF
        </text>

        <text
          className="doh-letter-seq"
          x="37.4"
          y="88.6"
          fill="#1F1F24"
          fontFamily="Outfit, Manrope, sans-serif"
          fontWeight="800"
          fontSize="21.2"
        >
          H
        </text>

        {/* Crisp geometric O ring aligned so heart & ECG stem lock at (64.0, 81.2) */}
        <circle
          className="doh-letter-seq"
          cx="64.0"
          cy="81.2"
          r="6.45"
          fill="none"
          stroke="#1F1F24"
          strokeWidth="2.95"
        />

        {/* Crimson Heart nested inside the O */}
        <path
          className="doh-heart-core"
          d="M 64.0 84.2 C 64.0 84.2 60.4 81.9 60.4 79.6 C 60.4 78.4 61.35 77.6 62.35 77.6 C 63.1 77.6 63.65 78.05 64.0 78.65 C 64.35 78.05 64.9 77.6 65.65 77.6 C 66.65 77.6 67.6 78.4 67.6 79.6 C 67.6 81.9 64.0 84.2 64.0 84.2 Z"
          fill="#C40F17"
        />

        <text
          className="doh-letter-seq"
          x="74.4"
          y="88.6"
          fill="#1F1F24"
          fontFamily="Outfit, Manrope, sans-serif"
          fontWeight="800"
          fontSize="21.2"
          letterSpacing="0.4"
        >
          PE
        </text>
      </g>

      {/* Layer 5: Supporting Organizer Attribution ("BY FCSC") */}
      <g className="doh-support-group">
        <text
          className="doh-support-item"
          x="108.4"
          y="90.3"
          fill="#1F1F24"
          fontFamily="Outfit, Manrope, sans-serif"
          fontWeight="700"
          fontSize="6.2"
          letterSpacing="0.4"
        >
          BY
        </text>
        <text
          className="doh-support-item"
          x="108.0"
          y="101.2"
          fontFamily="Outfit, Manrope, sans-serif"
          fontWeight="800"
          fontSize="13.4"
          letterSpacing="0.45"
        >
          <tspan fill="#1F1F24">F</tspan>
          <tspan fill="#C40F17">C</tspan>
          <tspan fill="#1F1F24">S</tspan>
          <tspan fill="#C40F17">C</tspan>
        </text>
      </g>
    </svg>
  );
}
