import { useState } from 'react';

/**
 * FCSC — SLIIT official logo rendered as layered animatable SVG groups.
 *
 * - Orange human figure and interlocking F-C-S-C letterforms are clean vector
 *   paths traced to exact fcsc.png pixel geometry (#F15A24 and #251E64) with
 *   centerline stroke-dashoffset vector masks for architectural path drawing.
 * - SLIIT serif wordmark and "Faculty of Computing Student Community" tagline
 *   preserve the exact original typography from `/assets/logos/fcsc.png` via
 *   tight <clipPath> + animated reveal masks on pure #FFFFFF.
 */
export function FcscLogoSvg() {
  const [imgFailed, setImgFailed] = useState(false);

  return (
    <svg
      viewBox="22 118 356 168"
      className="fcsc-logo-svg"
      role="img"
      aria-label="FCSC — Faculty of Computing Student Community, SLIIT official logo"
    >
      <defs>
        {/* Vector path-draw mask for the orange human figure */}
        <mask id="fcsc-figure-mask">
          <path
            className="fcsc-mask-stroke fcsc-mask-figure"
            d="M 54 248 Q 44 196 42 152 Q 36 135 30 122 M 44 156 Q 68 158 100 146"
            fill="none"
            stroke="white"
            strokeWidth="44"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </mask>

        {/* Sequential vector path-draw masks for interlocking F, C, S, C */}
        <mask id="fcsc-f-mask">
          <path
            className="fcsc-mask-stroke fcsc-mask-f"
            d="M 78 248 L 78 171 L 166 171 M 78 210 L 120 210"
            fill="none"
            stroke="white"
            strokeWidth="20"
            strokeLinecap="square"
            strokeLinejoin="miter"
          />
        </mask>

        <mask id="fcsc-c1-mask">
          <path
            className="fcsc-mask-stroke fcsc-mask-c1"
            d="M 200 176 A 35.5 35.5 0 1 0 200 236"
            fill="none"
            stroke="white"
            strokeWidth="22"
            strokeLinecap="round"
          />
        </mask>

        <mask id="fcsc-s-mask">
          <path
            className="fcsc-mask-stroke fcsc-mask-s"
            d="M 308 171 L 234 171 C 210 171 208 205 236 206 L 244 206 C 272 207 272 241 244 241 L 184 241"
            fill="none"
            stroke="white"
            strokeWidth="22"
            strokeLinecap="square"
            strokeLinejoin="round"
          />
        </mask>

        <mask id="fcsc-c2-mask">
          <path
            className="fcsc-mask-stroke fcsc-mask-c2"
            d="M 342 176 A 35.5 35.5 0 1 0 342 236"
            fill="none"
            stroke="white"
            strokeWidth="22"
            strokeLinecap="round"
          />
        </mask>

        {/* Precision clip paths preserving original SLIIT serif & tagline typography */}
        <clipPath id="fcsc-sliit-clip">
          <rect x="104" y="126" width="76" height="28" />
        </clipPath>

        <clipPath id="fcsc-tagline-clip">
          <rect x="24" y="256" width="352" height="26" />
        </clipPath>

        {/* Wipe masks for SLIIT and Tagline */}
        <mask id="fcsc-sliit-mask">
          <rect className="fcsc-sliit-mask-rect" x="104" y="126" width="76" height="28" fill="white" />
        </mask>

        <mask id="fcsc-tagline-mask">
          <rect
            className="fcsc-tagline-mask-rect"
            x="24"
            y="256"
            width="352"
            height="26"
            fill="white"
          />
        </mask>
      </defs>

      {/* Group 1: Orange Human Figure (#F15A24) */}
      <g className="fcsc-figure-group">
        <path
          mask="url(#fcsc-figure-mask)"
          fill="#F15A24"
          d="M 30 122 C 36 142 46 153 60 153 C 77 153 91 149 100 145 C 88 156 71 161 63 165 C 55 182 51 215 54 248 C 44 228 35 196 35 166 C 35 149 29 135 30 122 Z"
        />
        <circle className="fcsc-figure-head" cx="63" cy="136" r="13.5" fill="#F15A24" />
      </g>

      {/* Group 2: Interlocking FCSC Lettering */}
      <g className="fcsc-letters-group">
        {/* F (Navy #251E64) */}
        <path
          mask="url(#fcsc-f-mask)"
          fill="#251E64"
          d="M 72 165 L 163 165 C 155 168 148 172 144 177.5 L 84.5 177.5 L 84.5 204 L 118 204 L 118 216.5 L 84.5 216.5 L 84.5 247 L 72 247 Z"
        />

        {/* First C (Orange #F15A24) */}
        <path
          mask="url(#fcsc-c1-mask)"
          fill="#F15A24"
          d="M 202 177 A 42 42 0 1 0 202 235 L 192.5 226 A 29 29 0 1 1 192.5 186 Z"
        />

        {/* S (Navy #251E64) */}
        <path
          mask="url(#fcsc-s-mask)"
          fill="#251E64"
          d="M 306 165 C 298 168 290 172 286 177.5 L 228 177.5 C 218 177.5 218 199.5 232 199.5 L 246 199.5 C 266 199.5 274 210 274 223.5 C 274 238 263 247 244 247 L 185 247 C 193 244 200 240 204 234.5 L 244 234.5 C 256 234.5 261 229 261 222.5 C 261 215.5 256 212 244 212 L 230 212 C 212 212 205 201 205 188.5 C 205 174 216 165 234 165 Z"
        />

        {/* Second C (Orange #F15A24) */}
        <path
          mask="url(#fcsc-c2-mask)"
          fill="#F15A24"
          d="M 344.5 177 A 42 42 0 1 0 344.5 235 L 335 226 A 29 29 0 1 1 335 186 Z"
        />
      </g>

      {/* Group 3: Original SLIIT Lettering (clipped from official asset on pure #FFFFFF) */}
      <g className="fcsc-sliit-group" mask="url(#fcsc-sliit-mask)">
        {imgFailed ? (
          <text
            x="107"
            y="149"
            fill="#251E64"
            fontFamily="Georgia, serif"
            fontWeight="700"
            fontSize="22"
            letterSpacing="1"
          >
            SLIIT
          </text>
        ) : (
          <g clipPath="url(#fcsc-sliit-clip)">
            <image
              href="/assets/logos/fcsc.png"
              x="0"
              y="0"
              width="400"
              height="400"
              preserveAspectRatio="none"
              onError={() => setImgFailed(true)}
            />
          </g>
        )}
      </g>

      {/* Group 4: Original Tagline (clipped from official asset on pure #FFFFFF) */}
      <g className="fcsc-tagline-group" mask="url(#fcsc-tagline-mask)">
        {imgFailed ? (
          <text
            x="200"
            y="274"
            textAnchor="middle"
            fill="#251E64"
            fontFamily="Manrope, sans-serif"
            fontWeight="600"
            fontSize="16"
          >
            Faculty of Computing Student Community
          </text>
        ) : (
          <g clipPath="url(#fcsc-tagline-clip)">
            <image
              href="/assets/logos/fcsc.png"
              x="0"
              y="0"
              width="400"
              height="400"
              preserveAspectRatio="none"
              onError={() => setImgFailed(true)}
            />
          </g>
        )}
      </g>
    </svg>
  );
}

