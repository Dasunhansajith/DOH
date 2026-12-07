/**
 * Architectural pen-and-ink illustration inspired by the SLIIT Malabe Campus skyline.
 *
 * Composition is deliberately balanced around the Hero text column:
 * - Left wing: Engineering/Computing academic block & tall vertical tower
 * - Center vista: Quiet open sky behind hero typography + hairline horizon & subtle ECG trace
 * - Right wing: Flagship SLIIT main building, rooftop "SLIIT" sign, crimson cylindrical tower,
 *   slanted blue academic facade, crimson entrance portal, and curved auditorium dome
 */
export function SliitCampusLineArt() {
  return (
    <div
      aria-hidden="true"
      className="pointer-events-none absolute inset-0 z-0 overflow-hidden select-none"
    >
      {/* Full-bleed subtle campus horizon hairline across ultra-wide monitors */}
      <div
        className="pointer-events-none absolute inset-x-0 bottom-[16px] h-px bg-[#171717]/[0.12]"
      />

      <svg
        viewBox="0 0 1440 265"
        preserveAspectRatio="xMidYMax meet"
        className="absolute bottom-0 left-1/2 h-full w-full max-w-[1620px] -translate-x-1/2 opacity-65 sm:opacity-85 lg:opacity-100"
        fill="none"
      >
        <defs>
          {/* Left architectural soft paper wash */}
          <linearGradient id="sliit-panel-wash" x1="0%" y1="0%" x2="0%" y2="100%">
            <stop offset="0%" stopColor="#171717" stopOpacity="0.035" />
            <stop offset="100%" stopColor="#171717" stopOpacity="0.01" />
          </linearGradient>

          {/* Subtle crimson tower/portal architectural tint */}
          <linearGradient id="sliit-crimson-wash" x1="0%" y1="0%" x2="0%" y2="100%">
            <stop offset="0%" stopColor="#C8102E" stopOpacity="0.08" />
            <stop offset="100%" stopColor="#C8102E" stopOpacity="0.02" />
          </linearGradient>
        </defs>

        {/* ================================================================
            UPPER SKY ARCHITECTURAL ACCENTS (WISPS & TINY BIRDS)
           ================================================================ */}
        <g stroke="rgba(23, 23, 23, 0.14)" strokeWidth="0.9" strokeLinecap="round">
          <path d="M 96 52 Q 118 42 142 50 Q 158 43 176 52" className="sliit-sketch-line" />
          <path d="M 192 38 Q 204 32 218 38" className="sliit-sketch-line" />
          <path d="M 1298 32 Q 1320 22 1344 30 Q 1362 24 1380 32" className="sliit-sketch-line" />
          {/* Minimalist flying bird silhouettes */}
          <path d="M 244 64 Q 248 59 252 64 Q 256 59 260 64" className="sliit-sketch-line" />
          <path d="M 1368 58 Q 1372 53 1376 58 Q 1380 53 1384 58" className="sliit-sketch-line" />
        </g>

        {/* ================================================================
            CAMPUS HORIZON & SUBTLE CENTRAL ECG-TO-CAMPUS TRACE
           ================================================================ */}
        {/* Campus foreground plinth alignment line */}
        <path
          d="M 0 248 L 1440 248"
          stroke="rgba(23, 23, 23, 0.14)"
          strokeWidth="1"
          className="sliit-sketch-line"
        />
        <path
          d="M 16 254 L 1424 254"
          stroke="rgba(23, 23, 23, 0.08)"
          strokeWidth="0.75"
          strokeDasharray="3 6"
        />

        {/* Delicate crimson heartbeat line linking campus wings softly along horizon */}
        <path
          d="M 488 248 L 656 248 Q 664 248 670 243 Q 676 238 682 248 L 702 248 L 708 253 L 716 230 L 724 258 L 732 248 L 748 248 Q 758 240 770 248 L 892 248"
          stroke="rgba(200, 16, 46, 0.28)"
          strokeWidth="1.15"
          strokeLinecap="round"
          strokeLinejoin="round"
          className="sliit-sketch-line"
        />

        {/* ================================================================
            LEFT CAMPUS ENSEMBLE (x: 18 .. 468)
           ================================================================ */}
        {/* 1. Left Engineering & Computing Multi-Story Facade */}
        <g stroke="rgba(23, 23, 23, 0.28)" strokeWidth="1.05" strokeLinecap="round" strokeLinejoin="round">
          {/* Left End Staircase / Corner Mass */}
          <path
            d="M 22 248 L 22 114 L 72 108 L 72 248"
            fill="url(#sliit-panel-wash)"
            className="sliit-sketch-line"
          />
          {/* Main Building Facade + Right Perspective Side Face */}
          <path d="M 72 116 L 266 124 L 266 248" className="sliit-sketch-line" />
          <path d="M 266 124 L 284 130 L 284 248" className="sliit-sketch-line" strokeOpacity="0.65" />

          {/* Architectural Roof Coping & Cornice Band */}
          <path d="M 22 120 L 72 115 L 266 129" strokeWidth="0.85" className="sliit-sketch-line" />

          {/* Structural Vertical Piers */}
          <path
            d="M 104 117 L 104 248 M 136 118 L 136 248 M 168 120 L 168 248 M 200 121 L 200 248 M 232 122 L 232 248"
            strokeWidth="0.8"
            strokeOpacity="0.65"
            className="sliit-sketch-line"
          />

          {/* 5 Floor Window Lintels & Sills */}
          <path
            d="M 76 138 L 262 143 M 76 146 L 262 151 M 76 160 L 262 164 M 76 168 L 262 172 M 76 182 L 262 185 M 76 190 L 262 193 M 76 204 L 262 206 M 76 212 L 262 214"
            strokeWidth="0.7"
            strokeOpacity="0.58"
            className="sliit-sketch-line"
          />

          {/* Ground-Floor Glass Atrium Entrance & Canopy */}
          <path d="M 80 248 L 80 222 L 130 222 L 130 248" className="sliit-sketch-line" />
          <path d="M 76 222 L 134 222" stroke="rgba(200, 16, 46, 0.35)" strokeWidth="1.2" className="sliit-sketch-line" />
        </g>

        {/* 2. Center-Left Tall Vertical Tower Block (White/Green Iconic Tower) */}
        <g stroke="rgba(23, 23, 23, 0.3)" strokeWidth="1.1" strokeLinecap="round" strokeLinejoin="round">
          {/* Tall Vertical Profile & Sloped Pitched Roof */}
          <path
            d="M 304 248 L 304 64 L 386 44 L 444 58 L 444 248"
            fill="url(#sliit-panel-wash)"
            className="sliit-sketch-line"
          />
          {/* Primary Front Corner Spine */}
          <path d="M 352 53 L 352 248 M 386 44 L 386 248" className="sliit-sketch-line" />

          {/* Tall Vertical Architectural Fin Lines */}
          <path
            d="M 318 68 L 318 240 M 340 62 L 340 240"
            strokeWidth="0.75"
            strokeOpacity="0.55"
            className="sliit-sketch-line"
          />

          {/* Stacked Window Floors on Both Faces */}
          <path
            d="M 357 74 L 382 69 M 357 92 L 382 88 M 357 110 L 382 106 M 357 128 L 382 125 M 357 146 L 382 144 M 357 164 L 382 162 M 357 182 L 382 181 M 357 200 L 382 199"
            strokeWidth="0.8"
            strokeOpacity="0.72"
            className="sliit-sketch-line"
          />
          <path
            d="M 390 74 L 438 80 M 390 92 L 438 97 M 390 110 L 438 115 M 390 128 L 438 132 M 390 146 L 438 149 M 390 164 L 438 167 M 390 182 L 438 184"
            strokeWidth="0.72"
            strokeOpacity="0.6"
            className="sliit-sketch-line"
          />
        </g>

        {/* Left Campus Architectural Tree Contours */}
        <g stroke="rgba(23, 23, 23, 0.22)" strokeWidth="0.95" strokeLinecap="round" fill="white" fillOpacity="0.65">
          <path
            d="M 274 248 C 282 226, 306 222, 322 234 C 334 218, 360 220, 370 238 C 380 224, 404 226, 412 248 Z"
            className="sliit-sketch-line"
          />
          <path
            d="M 426 248 C 436 222, 464 218, 480 234 C 492 222, 514 226, 522 248 Z"
            className="sliit-sketch-line"
          />
          {/* Delicate trunk hints */}
          <path d="M 346 248 L 346 236 M 462 248 L 462 234" strokeWidth="0.8" className="sliit-sketch-line" />
        </g>

        {/* ================================================================
            RIGHT CAMPUS ENSEMBLE — FLAGSHIP SLIIT SKYLINE (x: 874 .. 1422)
           ================================================================ */}

        {/* 3. Flagship SLIIT Main High-Rise Building (Behind & Center-Right) */}
        <g stroke="rgba(23, 23, 23, 0.32)" strokeWidth="1.15" strokeLinecap="round" strokeLinejoin="round">
          {/* Main Wing Volume */}
          <path
            d="M 1038 56 L 1038 248 L 1286 248 L 1286 52"
            fill="url(#sliit-panel-wash)"
            className="sliit-sketch-line"
          />

          {/* Signature Sweeping Angled Overhang Roof Slab with Thickness */}
          <path
            d="M 1018 52 L 1272 24 L 1296 34 L 1286 42 L 1022 62 Z"
            fill="white"
            fillOpacity="0.85"
            className="sliit-sketch-line"
          />

          {/* Rooftop SLIIT Signboard Structure */}
          <path d="M 1148 35 L 1148 13 L 1222 10 L 1222 29" className="sliit-sketch-line" />
          <path d="M 1158 34 L 1158 37 M 1212 30 L 1212 33" strokeWidth="0.9" className="sliit-sketch-line" />
          <text
            x="1185"
            y="26"
            textAnchor="middle"
            stroke="none"
            fill="rgba(23, 23, 23, 0.42)"
            fontSize="13.5"
            fontWeight="800"
            letterSpacing="1.5"
            fontFamily="Outfit, sans-serif"
          >
            SLIIT
          </text>

          {/* Left Orange Block Adjacent to Stair Tower */}
          <path d="M 1038 62 L 1102 58 L 1102 200" className="sliit-sketch-line" strokeWidth="0.9" />

          {/* Main 6-Story Sun-Louver & Window Grid Bands */}
          <path
            d="M 1134 72 L 1274 68 M 1134 80 L 1274 76 M 1134 94 L 1274 91 M 1134 102 L 1274 99 M 1134 116 L 1274 114 M 1134 124 L 1274 122 M 1134 138 L 1274 137 M 1134 146 L 1274 145 M 1134 160 L 1274 160 M 1134 168 L 1274 168 M 1134 182 L 1274 182"
            strokeWidth="0.78"
            strokeOpacity="0.68"
            className="sliit-sketch-line"
          />
          <path
            d="M 1162 71 L 1162 194 M 1190 70 L 1190 194 M 1218 69 L 1218 194 M 1246 69 L 1246 194"
            strokeWidth="0.68"
            strokeOpacity="0.48"
            className="sliit-sketch-line"
          />

          {/* Signature Right-Side Vertical Wing Block */}
          <path
            d="M 1286 72 L 1344 74 L 1344 248"
            fill="url(#sliit-panel-wash)"
            className="sliit-sketch-line"
          />
          <path d="M 1286 80 L 1344 82" strokeWidth="0.8" className="sliit-sketch-line" />
          {/* Vertical stair vents & window pairs */}
          <path
            d="M 1326 94 L 1326 198 M 1300 108 L 1316 108 M 1300 130 L 1316 130 M 1300 152 L 1316 152 M 1300 174 L 1316 174"
            strokeWidth="0.8"
            strokeOpacity="0.65"
            className="sliit-sketch-line"
          />
        </g>

        {/* Iconic Crimson Cylindrical Staircase Tower */}
        <g stroke="rgba(200, 16, 46, 0.45)" strokeWidth="1.25" strokeLinecap="round" strokeLinejoin="round">
          <path
            d="M 1104 198 L 1104 42 C 1104 35 1126 35 1126 42 L 1126 198"
            fill="url(#sliit-crimson-wash)"
            className="sliit-sketch-line"
          />
          {/* Cylindrical curvature highlight & level collars */}
          <path d="M 1114 37 L 1114 198" strokeWidth="0.7" strokeOpacity="0.5" className="sliit-sketch-line" />
          <path
            d="M 1104 70 Q 1115 74 1126 70 M 1104 102 Q 1115 106 1126 102 M 1104 134 Q 1115 138 1126 134 M 1104 166 Q 1115 170 1126 166"
            strokeWidth="0.85"
            className="sliit-sketch-line"
          />
        </g>

        {/* 4. Blue Slanted-Roof Front Academic Wing */}
        <g stroke="rgba(23, 23, 23, 0.3)" strokeWidth="1.1" strokeLinecap="round" strokeLinejoin="round">
          {/* Light Left Corner Wing */}
          <path d="M 884 248 L 884 126 L 926 122 L 926 248" fill="white" fillOpacity="0.8" className="sliit-sketch-line" />
          {/* Slanted Cantilevered Roof Fascia */}
          <path
            d="M 920 110 L 1074 102 L 1080 116 L 926 122 Z"
            fill="white"
            fillOpacity="0.92"
            className="sliit-sketch-line"
          />
          {/* Main Front Wall */}
          <path
            d="M 926 122 L 926 248 L 1074 248 L 1074 116"
            fill="white"
            fillOpacity="0.85"
            className="sliit-sketch-line"
          />
          {/* Facade Ribbon Windows */}
          <path
            d="M 938 142 L 1062 138 M 938 152 L 1062 149 M 938 168 L 1062 165 M 938 178 L 1062 175 M 938 194 L 1062 192"
            strokeWidth="0.8"
            strokeOpacity="0.65"
            className="sliit-sketch-line"
          />
          <path
            d="M 962 141 L 962 194 M 988 140 L 988 193 M 1014 139 L 1014 193 M 1040 138 L 1040 192"
            strokeWidth="0.65"
            strokeOpacity="0.45"
            className="sliit-sketch-line"
          />
        </g>

        {/* 5. Far-Right Curved Auditorium Dome & Foreground Glass Pavilion */}
        <g stroke="rgba(23, 23, 23, 0.26)" strokeWidth="1.05" strokeLinecap="round" strokeLinejoin="round">
          <path d="M 1316 248 L 1316 172 L 1352 172 L 1352 248" fill="white" fillOpacity="0.85" className="sliit-sketch-line" />
          <path d="M 1354 248 L 1354 186 Q 1400 150 1442 166" fill="url(#sliit-panel-wash)" className="sliit-sketch-line" />
          <path d="M 1354 202 L 1442 202 M 1384 202 L 1384 248 M 1416 202 L 1416 248" strokeWidth="0.75" strokeOpacity="0.55" className="sliit-sketch-line" />
        </g>

        {/* 6. Foreground Crimson SLIIT Main Entrance Portal & Perspective Pathway */}
        <g stroke="rgba(200, 16, 46, 0.5)" strokeWidth="1.3" strokeLinecap="round" strokeLinejoin="round">
          {/* Horizontal Crimson Entrance Crossbeam Canopy */}
          <path
            d="M 1076 204 L 1296 202 L 1296 212 L 1076 214 Z"
            fill="white"
            fillOpacity="0.92"
            className="sliit-sketch-line"
          />
          {/* Support Pillars */}
          <path
            d="M 1094 214 L 1094 248 M 1142 213 L 1142 248 M 1228 213 L 1228 248 M 1276 212 L 1276 248"
            className="sliit-sketch-line"
          />
          {/* Tiny Archway Signage Highlight */}
          <path d="M 1170 202 L 1200 202" strokeWidth="2" className="sliit-sketch-line" />
          {/* Perspective Courtyard Brick Walkway */}
          <path
            d="M 1164 248 L 1175 213 M 1208 248 L 1196 213"
            strokeWidth="0.95"
            strokeOpacity="0.8"
            className="sliit-sketch-line"
          />
          <path
            d="M 1172 224 L 1200 224 M 1169 236 L 1203 236"
            strokeWidth="0.7"
            strokeOpacity="0.55"
            className="sliit-sketch-line"
          />
        </g>

        {/* Right Campus Botanical Tree Contours Flanking Entrance */}
        <g stroke="rgba(23, 23, 23, 0.22)" strokeWidth="0.95" strokeLinecap="round" fill="white" fillOpacity="0.72">
          <path
            d="M 902 248 C 912 224, 938 220, 954 236 C 966 218, 994 220, 1006 238 C 1018 222, 1044 224, 1054 248 Z"
            className="sliit-sketch-line"
          />
          <path
            d="M 1244 248 C 1254 222, 1280 218, 1298 234 C 1312 216, 1340 218, 1352 248 Z"
            className="sliit-sketch-line"
          />
          <path d="M 978 248 L 978 234 M 1296 248 L 1296 234" strokeWidth="0.8" className="sliit-sketch-line" />
        </g>
      </svg>

      {/* Center Editorial Halo — protects "DROPS OF HOPE / SAVES LIVES." and CTA cleanly without hiding flanking architecture */}
      <div
        className="absolute inset-0"
        style={{
          background:
            'radial-gradient(ellipse 36% 78% at 50% 42%, rgba(255,255,255,0.96) 0%, rgba(255,255,255,0.86) 54%, rgba(255,255,255,0.18) 88%, rgba(255,255,255,0) 100%)',
        }}
      />
    </div>
  );
}
