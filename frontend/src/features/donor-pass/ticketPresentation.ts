import type { TicketVerificationApiResponse } from '@/features/donor-pass/ticketApi';

export type TicketVisualTone = 'emerald' | 'amber' | 'teal' | 'crimson' | 'slate';

export interface TicketVisualPresentation {
  tone: TicketVisualTone;
  statusPill: string;
  headline: string;
  sublabel: string;
  registrationLabel: string;
  eventDateDisplay: string;
  venueDisplay: string;
  slotTitleDisplay: string;
  slotDetailDisplay: string | null;
}

const REGISTRATION_STATUS_LABELS: Record<string, string> = {
  CONFIRMED: 'Confirmed',
  PENDING_SLOT: 'Pending Time Slot',
  WAITLISTED: 'Waitlisted',
  CANCELLED: 'Cancelled',
  CHECKED_IN: 'Checked In',
};

export function formatEventDate(eventDate: string | null): string {
  if (!eventDate) {
    return 'To Be Announced';
  }
  const parsed = new Date(`${eventDate}T00:00:00`);
  if (Number.isNaN(parsed.getTime())) {
    return eventDate;
  }
  return new Intl.DateTimeFormat('en-US', {
    weekday: 'short',
    year: 'numeric',
    month: 'long',
    day: 'numeric',
  }).format(parsed);
}

export function formatAssignedTimeSlot(
  slot: TicketVerificationApiResponse['assignedTimeSlot'],
): { title: string; detail: string | null } {
  if (!slot) {
    return { title: 'Pending Assignment', detail: null };
  }

  const start = new Date(slot.startTime);
  const end = new Date(slot.endTime);
  const timeRange =
    Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())
      ? null
      : `${new Intl.DateTimeFormat('en-US', {
          hour: 'numeric',
          minute: '2-digit',
        }).format(start)} – ${new Intl.DateTimeFormat('en-US', {
          hour: 'numeric',
          minute: '2-digit',
        }).format(end)}`;

  if (slot.slotLabel) {
    return {
      title: slot.slotLabel,
      detail: timeRange,
    };
  }

  return {
    title: timeRange || 'Assigned Window',
    detail: null,
  };
}

export function buildTicketPresentation(
  ticket: TicketVerificationApiResponse,
): TicketVisualPresentation {
  const registrationLabel =
    REGISTRATION_STATUS_LABELS[ticket.registrationStatus] ?? ticket.registrationStatus;
  const eventDateDisplay = formatEventDate(ticket.eventDate);
  const venueDisplay = ticket.venue?.trim() || 'To Be Announced';
  const slotFormatted = formatAssignedTimeSlot(ticket.assignedTimeSlot);

  if (ticket.ticketStatus === 'CANCELLED') {
    return {
      tone: 'crimson',
      statusPill: 'CANCELLED',
      headline: 'Ticket Invalidated',
      sublabel: 'This digital pass has been revoked or its registration was cancelled.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: 'Not Applicable',
      slotDetailDisplay: null,
    };
  }

  if (ticket.ticketStatus === 'EXPIRED') {
    return {
      tone: 'slate',
      statusPill: 'EXPIRED',
      headline: 'Ticket Expired',
      sublabel: 'The validity window for this donor pass has elapsed.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: slotFormatted.title,
      slotDetailDisplay: slotFormatted.detail,
    };
  }

  if (ticket.ticketStatus === 'CHECKED_IN') {
    return {
      tone: 'teal',
      statusPill: 'CHECKED IN',
      headline: 'Already Checked In',
      sublabel: 'This pass has already been redeemed at donor check-in.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: slotFormatted.title,
      slotDetailDisplay: slotFormatted.detail,
    };
  }

  if (
    ticket.registrationStatus === 'PENDING_SLOT' ||
    ticket.registrationStatus === 'WAITLISTED'
  ) {
    return {
      tone: 'amber',
      statusPill: ticket.registrationStatus === 'WAITLISTED' ? 'WAITLISTED' : 'PENDING SLOT',
      headline:
        ticket.registrationStatus === 'WAITLISTED'
          ? 'Pass Issued · Waitlisted'
          : 'Pass Issued · Slot Pending',
      sublabel:
        'Genuine registered pass — donation time slot assignment will be announced separately.',
      registrationLabel,
      eventDateDisplay,
      venueDisplay,
      slotTitleDisplay: 'Pending Assignment',
      slotDetailDisplay: null,
    };
  }

  return {
    tone: 'emerald',
    statusPill: 'VALID PASS',
    headline: 'Verified Donor Pass',
    sublabel: 'Authentic Drops of Hope 2027 pass ready for campaign day.',
    registrationLabel,
    eventDateDisplay,
    venueDisplay,
    slotTitleDisplay: slotFormatted.title,
    slotDetailDisplay: slotFormatted.detail,
  };
}

