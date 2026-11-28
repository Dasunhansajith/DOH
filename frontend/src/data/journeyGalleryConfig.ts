export const JOURNEY_YEARS = [2026, 2025, 2024] as const;

export type JourneyYear = (typeof JOURNEY_YEARS)[number];

export interface JourneyPhoto {
  id: string;
  src: string;
  alt: string;
  objectPosition?: string;
}

export interface JourneyYearCollection {
  year: JourneyYear;
  editionLabel: string;
  photos: JourneyPhoto[];
}

export const JOURNEY_PAGE_SIZE = 5;
export const JOURNEY_LOAD_MORE_STEP = 6;

export const JOURNEY_COPY = {
  eyebrow: 'OUR JOURNEY',
  heading: 'MOMENTS THAT MATTER.',
  description:
    'A visual journey through the moments of compassion, community, and hope that define Drops of Hope.',
  emptyStateMessage: 'Moments from this year will be added soon.',
  viewMoreLabel: 'VIEW MORE MOMENTS',
} as const;

/**
 * Year-indexed gallery collection.
 * Add verified 2025 and 2024 photographs under `public/assets/gallery/<year>/`
 * and populate their respective `photos` arrays below.
 */
export const JOURNEY_GALLERY_DATA: Record<JourneyYear, JourneyYearCollection> = {
  2026: {
    year: 2026,
    editionLabel: '2026 EDITION',
    photos: [
      {
        id: '2026-01',
        src: '/assets/gallery/2026/01-team-group-entrance.jpg',
        alt: 'Drops of Hope 2026 FCSC organizing committee gathered in front of the SLIIT campaign entrance arch',
        objectPosition: '50% 42%',
      },
      {
        id: '2026-02',
        src: '/assets/gallery/2026/02-nurses-preparing-station.jpg',
        alt: 'Medical nurses smiling while preparing blood donation supplies at the Drops of Hope 2026 station',
        objectPosition: '50% 22%',
      },
      {
        id: '2026-03',
        src: '/assets/gallery/2026/03-nurse-donation-hall.jpg',
        alt: 'Nurse documenting donor records inside the Drops of Hope 2026 donation hall',
        objectPosition: '55% 24%',
      },
      {
        id: '2026-04',
        src: '/assets/gallery/2026/04-thank-you-succulent-closeup.jpg',
        alt: 'Heart-shaped Thank You Drops of Hope by FCSC keepsake card placed in a succulent gift pot',
        objectPosition: '50% 46%',
      },
      {
        id: '2026-05',
        src: '/assets/gallery/2026/05-donor-stress-ball-collection.jpg',
        alt: 'Close-up of a donor squeezing a stress ball during blood collection at Drops of Hope 2026',
        objectPosition: '46% 48%',
      },
      {
        id: '2026-06',
        src: '/assets/gallery/2026/06-donors-waiting-registration.jpg',
        alt: 'Student donors seated and reviewing registration forms before donating blood',
        objectPosition: '50% 34%',
      },
      {
        id: '2026-07',
        src: '/assets/gallery/2026/07-oil-lamp-ceremony.jpg',
        alt: 'FCSC organizing committee member lighting the traditional oil lamp beside the blood drop stand',
        objectPosition: '46% 18%',
      },
      {
        id: '2026-08',
        src: '/assets/gallery/2026/08-donors-resting-beds.jpg',
        alt: 'Donors resting on donation beds while a nurse monitors the collection',
        objectPosition: '50% 34%',
      },
      {
        id: '2026-09',
        src: '/assets/gallery/2026/09-message-board-display.jpg',
        alt: 'Drops of Hope 26 campaign message board decorated with red balloons and blood drop cutouts',
        objectPosition: '50% 40%',
      },
      {
        id: '2026-10',
        src: '/assets/gallery/2026/10-blood-bags-crate.jpg',
        alt: 'Collected blood bags safely arranged inside a medical crate during Drops of Hope 2026',
        objectPosition: '50% 46%',
      },
      {
        id: '2026-11',
        src: '/assets/gallery/2026/11-donor-signing-board.jpg',
        alt: 'Participant writing a message on the Drops of Hope 26 board next to thank-you plant gifts',
        objectPosition: '44% 34%',
      },
      {
        id: '2026-12',
        src: '/assets/gallery/2026/12-nbts-ambulance-campus.jpg',
        alt: 'National Blood Transfusion Service medical vehicle parked on campus for Drops of Hope 2026',
        objectPosition: '48% 48%',
      },
      {
        id: '2026-13',
        src: '/assets/gallery/2026/13-thank-you-gifts-table.jpg',
        alt: 'Rows of succulent gifts with Thank You Drops of Hope 26 tags prepared for blood donors',
        objectPosition: '50% 50%',
      },
      {
        id: '2026-14',
        src: '/assets/gallery/2026/14-donor-writing-note.jpg',
        alt: 'Donor writing a reflection on the Drops of Hope wooden message board',
        objectPosition: '42% 34%',
      },
    ],
  },
  2025: {
    year: 2025,
    editionLabel: '2025 EDITION',
    photos: [
      {
        id: '2025-01',
        src: '/assets/gallery/2025/01-team-group-entrance.jpg',
        alt: 'Drops of Hope 2025 FCSC organizing committee gathered in front of the I Saved A Life entrance arch',
        objectPosition: '50% 42%',
      },
      {
        id: '2025-02',
        src: '/assets/gallery/2025/02-blood-screening-desk.jpg',
        alt: 'Medical staff conducting donor pre-screening at the Blood Donation Camp 2025 desk',
        objectPosition: '50% 25%',
      },
      {
        id: '2025-03',
        src: '/assets/gallery/2025/03-nurse-blood-bag.jpg',
        alt: 'Nurse preparing and labeling a collected blood unit during Drops of Hope 2025',
        objectPosition: '50% 35%',
      },
      {
        id: '2025-04',
        src: '/assets/gallery/2025/04-thank-you-plant-bag.jpg',
        alt: 'Thank You gift bag with Drops of Hope 25 tag and green plant prepared for blood donors',
        objectPosition: '50% 42%',
      },
      {
        id: '2025-05',
        src: '/assets/gallery/2025/05-entrance-arch-donors.jpg',
        alt: 'Student donors arriving through the red Drops of Hope FCSC 2025 campaign arch',
        objectPosition: '50% 45%',
      },
      {
        id: '2025-06',
        src: '/assets/gallery/2025/06-smiling-donor-form.jpg',
        alt: 'Smiling student donor holding registration forms at Blood Donation Camp 2025',
        objectPosition: '50% 22%',
      },
      {
        id: '2025-07',
        src: '/assets/gallery/2025/07-donor-queue-corridor.jpg',
        alt: 'Student donors queued along the SLIIT yellow corridor during Blood Donation Camp 2025',
        objectPosition: '50% 36%',
      },
      {
        id: '2025-08',
        src: '/assets/gallery/2025/08-donors-waiting-hall.jpg',
        alt: 'Registered student donors seated inside the SLIIT waiting hall at Blood Donation Camp 2025',
        objectPosition: '50% 35%',
      },
      {
        id: '2025-09',
        src: '/assets/gallery/2025/09-committee-coordination.jpg',
        alt: 'FCSC Board of Officials coordinating with medical staff during Drops of Hope 2025',
        objectPosition: '50% 25%',
      },
      {
        id: '2025-10',
        src: '/assets/gallery/2025/10-organizer-check-in.jpg',
        alt: 'Organizing committee volunteer overseeing donor check-in at Blood Donation Camp 2025',
        objectPosition: '55% 22%',
      },
      {
        id: '2025-11',
        src: '/assets/gallery/2025/11-organizing-team-entrance.jpg',
        alt: 'FCSC organizing team members gathered by the hall entrance during Blood Donation Camp 2025',
        objectPosition: '50% 22%',
      },
      {
        id: '2025-12',
        src: '/assets/gallery/2025/12-board-officials-briefing.jpg',
        alt: 'FCSC Board of Officials team coordination at Blood Donation Camp 2025',
        objectPosition: '50% 25%',
      },
    ],
  },
  2024: {
    year: 2024,
    editionLabel: '2024 EDITION',
    photos: [],
  },
};

