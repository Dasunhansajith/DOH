export interface ImpactStatItem {
  id: string;
  targetValue: number;
  padDigits: number;
  suffix: string;
  label: string;
  supportingPeriod?: string;
}

export interface AboutContentConfig {
  eyebrow: string;
  headingLine1: string;
  headingLine2Prefix: string;
  headingLine2Accent: string;
  paragraphs: readonly [string, string, string];
}

export const ABOUT_CONTENT: AboutContentConfig = {
  eyebrow: 'ABOUT DROPS OF HOPE',
  headingLine1: 'MORE THAN A DONATION.',
  headingLine2Prefix: 'A MOVEMENT OF ',
  headingLine2Accent: 'HOPE.',
  paragraphs: [
    'Introduced in 2023, Drops of Hope is SLIIT’s annual blood donation campaign, a heartfelt initiative that unites the entire university community in a mission to save lives. What began as a student-led effort has grown into a campus-wide tradition, with the most recent edition welcoming over 190 generous donors.',
    'In collaboration with certified medical professionals, the event invites students, staff, and faculty to step forward and make a tangible difference. For some, it’s a first-time experience; for others, it’s a continued commitment to giving. But for all, it’s a chance to extend compassion beyond the walls of SLIIT.',
    'Every drop counts, and together, we turn an act of kindness into a ripple of hope that reaches far beyond our campus.',
  ],
};

export const IMPACT_SECTION_EYEBROW = 'OUR IMPACT';

/**
 * Editable impact statistics configuration.
 * - 190+ in the About copy refers to the most recent edition.
 * - 1000+ is the organizer's supplied cumulative donor figure.
 */
export const IMPACT_STATS: ImpactStatItem[] = [
  {
    id: 'established',
    targetValue: 2023,
    padDigits: 0,
    suffix: '',
    label: 'ESTABLISHED',
  },
  {
    id: 'years-of-hope',
    targetValue: 4,
    padDigits: 2,
    suffix: '',
    label: 'YEARS OF HOPE',
    supportingPeriod: '2023–2026',
  },
  {
    id: 'total-donors',
    targetValue: 1000,
    padDigits: 0,
    suffix: '+',
    label: 'TOTAL DONORS',
  },
];

export function formatImpactNumber(value: number, padDigits: number): string {
  const rounded = Math.round(value);
  return padDigits > 0 ? String(rounded).padStart(padDigits, '0') : String(rounded);
}

