import type { EventPlaceholderDetails, RoadmapModule } from '@/types/campaign';

/**
 * Editable campaign configuration.
 * All official event dates, venues, contact lines, and historical counts remain
 * explicit placeholders until confirmed by FCSC — SLIIT.
 */
export const CAMPAIGN_CONFIG: EventPlaceholderDetails = {
  campaignName: 'Drops of Hope',
  campaignYear: 2027,
  organizer: 'Faculty of Computing Student Community (FCSC)',
  institution: 'Sri Lanka Institute of Information Technology (SLIIT)',
  organizerFullLabel: 'Faculty of Computing Student Community (FCSC), SLIIT',
  eventDateLabel: 'To Be Announced',
  // Set an ISO-8601 timestamp (e.g. '2027-07-30T09:00:00+05:30') once confirmed to activate the live countdown.
  eventDateIso: null,
  venueLabel: 'To Be Announced',
  timeWindowLabel: 'To Be Announced',
  // Populate verified email & official social URLs once confirmed by FCSC — SLIIT.
  officialEmail: null,
  socialLinks: [
    {
      label: '@sliit.fcsc',
      handle: 'Instagram · @sliit.fcsc',
      href: 'https://www.instagram.com/sliit.fcsc/',
    },
  ],
  contactEmailPlaceholder: '[fcsc-contact@placeholder.sliit.lk]',
  contactPhonePlaceholder: '[+94 XX XXX XXXX — Placeholder]',
  editionNote: '[Annual Campaign Edition — Details Pending Confirmation]',
};

export const GALLERY_ASSET_BASE_PATH = '/assets/gallery';

export const DESIGN_SYSTEM_TOKENS = {
  colors: [
    {
      name: 'Crimson Red',
      token: 'bg-crimson / #C8102E',
      hex: '#C8102E',
      role: 'Primary campaign accent, critical actions, life-giving focal points',
    },
    {
      name: 'Deep Crimson',
      token: 'bg-crimson-deep / #9B0B23',
      hex: '#9B0B23',
      role: 'Hover states, pressed states, high-contrast emphasis',
    },
    {
      name: 'Ivory White',
      token: 'bg-ivory / #FAFAF8',
      hex: '#FAFAF8',
      role: 'Primary editorial canvas and breathing space',
    },
    {
      name: 'Charcoal Ink',
      token: 'bg-ink / #161313',
      hex: '#161313',
      role: 'Primary headings and body copy for calm legibility',
    },
  ],
  typography: [
    {
      family: 'Outfit',
      role: 'Display & Section Headings',
      sample: 'Every drop carries a quiet promise.',
    },
    {
      family: 'Manrope',
      role: 'UI Controls, Metadata & Editorial Copy',
      sample: 'Clean, legible, high-clarity interface typography across desktop, tablet, and mobile.',
    },
  ],
} as const;

export const PLANNED_MODULES: RoadmapModule[] = [
  {
    id: 'landing',
    title: 'Interactive Campaign Landing',
    route: '/',
    summary: 'Cinematic storytelling, campaign mission, and verified event details.',
    status: 'foundation',
    phaseHint: 'Foundation active — full experience in next steps',
  },
  {
    id: 'gallery',
    title: 'Previous Event Photo Gallery',
    route: '/gallery',
    summary: 'Curated photographs sourced from public/assets/gallery once added.',
    status: 'planned',
    phaseHint: 'Folder ready at public/assets/gallery',
  },
  {
    id: 'registration',
    title: 'Donor Registration & Auto Slot Allocation',
    route: '/register',
    summary: 'Streamlined donor intake paired with automatic time slot assignment.',
    status: 'planned',
    phaseHint: 'Awaiting registration & backend steps',
  },
  {
    id: 'notifications',
    title: 'Email & SMS Confirmations',
    route: '/register',
    summary: 'Automated confirmation dispatches upon slot reservation.',
    status: 'planned',
    phaseHint: 'Backend service integration phase',
  },
  {
    id: 'donor-pass',
    title: 'Digital Donor Pass & QR Code',
    route: '/pass',
    summary: 'Check-in ready digital pass displaying assigned slot and QR verification.',
    status: 'planned',
    phaseHint: 'Awaiting pass & QR step',
  },
  {
    id: 'admin',
    title: 'Campaign Admin Dashboard',
    route: '/admin',
    summary: 'Live slot occupancy, donor check-in queue, and campaign oversight.',
    status: 'planned',
    phaseHint: 'Awaiting admin module step',
  },
];

