export interface CollagePhoto {
  src: string;
  alt: string;
  objectPosition?: string;
}

export interface CollageSlotConfig {
  id: string;
  slotNumber: string;
  neutralTone: string;
  photos: CollagePhoto[];
}

export const COLLAGE_TIMING = {
  intervalMs: 4000,
  staggerStepMs: 220,
  transitionDurationSec: 1.0,
} as const;

export const HERO_PHRASE_INTERVAL_MS = 3000;

export const HERO_ROTATING_PHRASES = [
  'SAVES LIVES.',
  'BRINGS HOPE.',
  'UNITES HEARTS.',
  'MAKES A DIFFERENCE.',
  'CHANGES TOMORROW.',
] as const;

const PHOTO_POOL = {
  bloodBags: {
    src: '/assets/gallery/blood-bags-crate.jpg',
    alt: 'Donated blood bags arranged in a medical crate during Drops of Hope',
    objectPosition: '50% 45%',
  },
  hallDonors: {
    src: '/assets/gallery/donors-and-nurses-hall.jpg',
    alt: 'Students donating blood assisted by medical nurses at SLIIT',
    objectPosition: '52% 52%',
  },
  stressBall: {
    src: '/assets/gallery/donor-stress-ball-arm.jpg',
    alt: 'Blood donor squeezing a stress ball during collection',
    objectPosition: '42% 46%',
  },
  thankYouGift: {
    src: '/assets/gallery/thank-you-succulent-gift.jpg',
    alt: 'Thank You Drops of Hope heart card with succulent gift for donors',
    objectPosition: '50% 42%',
  },
  registrationDesk: {
    src: '/assets/gallery/registration-desk-team.jpg',
    alt: 'FCSC volunteers registering donors at the campaign check-in desk',
    objectPosition: '50% 42%',
  },
  messageBoard: {
    src: '/assets/gallery/drops-of-hope-message-board.jpg',
    alt: 'Drops of Hope 26 campaign message board with balloons and blood drop display',
    objectPosition: '48% 36%',
  },
  entranceArch: {
    src: '/assets/gallery/campaign-entrance-arch.jpg',
    alt: 'Drops of Hope FCSC entrance arch reading Your Drop Can Save a Life',
    objectPosition: '46% 42%',
  },
  signingBoard: {
    src: '/assets/gallery/donor-signing-board.jpg',
    alt: 'Donor writing a message on the Drops of Hope 26 board',
    objectPosition: '42% 34%',
  },
  nursesStation: {
    src: '/assets/gallery/nurses-preparing-station.jpg',
    alt: 'Medical nurses smiling and preparing supplies at the donation station',
    objectPosition: '46% 24%',
  },
} as const satisfies Record<string, CollagePhoto>;

/**
 * Editable Diagonal Collage Photo Configuration.
 *
 * All 9 supplied campaign photos are distributed across the 10 diagonal slots
 * with distinct primary photos at initial load and staggered 4-second rotation.
 */
export const COLLAGE_SLOTS: CollageSlotConfig[] = [
  {
    id: 'left-01',
    slotNumber: '01',
    neutralTone: '#EFECE6',
    photos: [PHOTO_POOL.thankYouGift, PHOTO_POOL.stressBall],
  },
  {
    id: 'left-02-top',
    slotNumber: '02',
    neutralTone: '#E8E3DB',
    photos: [PHOTO_POOL.registrationDesk, PHOTO_POOL.nursesStation],
  },
  {
    id: 'left-02-bottom',
    slotNumber: '03',
    neutralTone: '#F2EFE9',
    photos: [PHOTO_POOL.bloodBags, PHOTO_POOL.hallDonors],
  },
  {
    id: 'left-03-top',
    slotNumber: '04',
    neutralTone: '#EAE5DD',
    photos: [PHOTO_POOL.nursesStation, PHOTO_POOL.entranceArch],
  },
  {
    id: 'left-03-bottom',
    slotNumber: '05',
    neutralTone: '#F0ECE5',
    photos: [PHOTO_POOL.hallDonors, PHOTO_POOL.signingBoard],
  },
  {
    id: 'right-01-top',
    slotNumber: '06',
    neutralTone: '#ECE7DF',
    photos: [PHOTO_POOL.signingBoard, PHOTO_POOL.thankYouGift],
  },
  {
    id: 'right-01-bottom',
    slotNumber: '07',
    neutralTone: '#F3EFE9',
    photos: [PHOTO_POOL.stressBall, PHOTO_POOL.bloodBags],
  },
  {
    id: 'right-02-top',
    slotNumber: '08',
    neutralTone: '#E6E0D7',
    photos: [PHOTO_POOL.messageBoard, PHOTO_POOL.registrationDesk],
  },
  {
    id: 'right-02-bottom',
    slotNumber: '09',
    neutralTone: '#EFEBE4',
    photos: [PHOTO_POOL.entranceArch, PHOTO_POOL.messageBoard],
  },
  {
    id: 'right-03',
    slotNumber: '10',
    neutralTone: '#E9E4DC',
    photos: [PHOTO_POOL.nursesStation, PHOTO_POOL.signingBoard],
  },
];
