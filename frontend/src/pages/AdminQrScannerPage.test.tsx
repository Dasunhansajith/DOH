import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AdminQrScannerPage } from './AdminQrScannerPage';

const verifyMock = vi.fn();
const confirmMock = vi.fn();
const signOutMock = vi.fn();
const markUnauthMock = vi.fn();

vi.mock('@/features/admin/AdminAuthContext', () => ({
  useAdminAuth: () => ({
    admin: { fullName: 'Campaign Coordinator', email: 'admin@doh.lk' },
    signOut: signOutMock,
    markUnauthenticated: markUnauthMock,
  }),
}));

vi.mock('@/features/admin/AdminSidebar', () => ({
  AdminSidebar: () => <nav aria-label="Sidebar" />,
}));

vi.mock('@/features/admin/scanner/QrCameraViewport', () => ({
  QrCameraViewport: ({
    paused,
    onDetected,
    onScanAgain,
  }: {
    paused: boolean;
    onDetected: (raw: string) => void;
    onScanAgain: () => void;
  }) => (
    <div data-testid="mock-camera-viewport" data-paused={String(paused)}>
      <button
        type="button"
        onClick={() =>
          onDetected(
            'https://dropofhope.vercel.app/ticket/verify?token=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcdefG',
          )
        }
      >
        Simulate Valid QR
      </button>
      <button type="button" onClick={() => onDetected('https://example.com/unrelated')}>
        Simulate Invalid QR
      </button>
      <button type="button" onClick={onScanAgain}>
        Viewport Scan Again
      </button>
    </div>
  ),
}));

vi.mock('@/features/admin/checkInApi', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/features/admin/checkInApi')>();
  return {
    ...actual,
    verifyAdminQrTicket: (...args: unknown[]) => verifyMock(...args),
    confirmDonorCheckIn: (...args: unknown[]) => confirmMock(...args),
  };
});

function renderPage() {
  return render(
    <MemoryRouter>
      <AdminQrScannerPage />
    </MemoryRouter>,
  );
}

describe('AdminQrScannerPage', () => {
  beforeEach(() => {
    verifyMock.mockReset();
    confirmMock.mockReset();
  });

  it('verifies scanned ticket URL token and confirms donor check-in cleanly', async () => {
    verifyMock.mockResolvedValueOnce({
      registrationId: 'reg-1',
      ticketId: 'tick-1',
      registrationReference: 'REG-11223344',
      ticketReference: 'DOH-55667788',
      donorFullName: 'Kasun Perera',
      registrationStatus: 'CONFIRMED',
      ticketStatus: 'VALID',
      eventName: 'Drops of Hope 2027',
      eventDate: '2027-02-20',
      venue: 'SLIIT Main Auditorium',
      timeZone: 'Asia/Colombo',
      assignedSlotId: 'slot-1',
      assignedSlotLabel: '09:00 AM – 10:00 AM',
      assignedSlotStartTime: '09:00',
      assignedSlotEndTime: '10:00',
      eligibleForCheckIn: true,
      alreadyCheckedIn: false,
      checkedInAt: null,
      checkedInByName: null,
      checkedInByEmail: null,
      checkInMethod: null,
      ineligibleReason: null,
      statusMessage: 'Ticket valid for check-in.',
    });

    confirmMock.mockResolvedValueOnce({
      checkInId: 'chk-1',
      registrationId: 'reg-1',
      ticketId: 'tick-1',
      registrationReference: 'REG-11223344',
      ticketReference: 'DOH-55667788',
      donorFullName: 'Kasun Perera',
      registrationStatus: 'CHECKED_IN',
      ticketStatus: 'CHECKED_IN',
      slotId: 'slot-1',
      slotLabel: '09:00 AM – 10:00 AM',
      slotStartTime: '09:00',
      slotEndTime: '10:00',
      checkedInAt: '2027-02-20T03:45:00Z',
      checkedInByName: 'Campaign Coordinator',
      checkedInByEmail: 'admin@doh.lk',
      checkInMethod: 'QR_SCAN',
      message: 'Donor checked in successfully.',
    });

    renderPage();

    fireEvent.click(screen.getByRole('button', { name: 'Simulate Valid QR' }));

    await waitFor(() => {
      expect(screen.getByText('Kasun Perera')).toBeInTheDocument();
    });

    expect(verifyMock).toHaveBeenCalledWith('AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcdefG');

    fireEvent.click(screen.getByRole('button', { name: /Confirm Check-in/i }));

    await waitFor(() => {
      expect(screen.getByText('Donor Checked In Successfully')).toBeInTheDocument();
    });
    expect(confirmMock).toHaveBeenCalledTimes(1);
  });

  it('rejects unrecognized QR payloads without firing backend requests', async () => {
    renderPage();

    fireEvent.click(screen.getByRole('button', { name: 'Simulate Invalid QR' }));

    await waitFor(() => {
      expect(screen.getByText('Ticket Verification Failed')).toBeInTheDocument();
    });
    expect(verifyMock).not.toHaveBeenCalled();
  });

  it('displays already-checked-in and expired ticket states and supports manual entry', async () => {
    verifyMock
      .mockResolvedValueOnce({
        registrationId: 'reg-2',
        ticketId: 'tick-2',
        registrationReference: 'REG-AABBCCDD',
        ticketReference: 'DOH-AABBCCDD',
        donorFullName: 'Nadeesha Silva',
        registrationStatus: 'CHECKED_IN',
        ticketStatus: 'CHECKED_IN',
        eventName: 'Drops of Hope 2027',
        eventDate: '2027-02-20',
        venue: 'SLIIT Main Auditorium',
        timeZone: 'Asia/Colombo',
        assignedSlotId: 'slot-1',
        assignedSlotLabel: '09:00 AM – 10:00 AM',
        assignedSlotStartTime: '09:00',
        assignedSlotEndTime: '10:00',
        eligibleForCheckIn: false,
        alreadyCheckedIn: true,
        checkedInAt: '2027-02-20T03:30:00Z',
        checkedInByName: 'Staff One',
        checkedInByEmail: 'staff1@doh.lk',
        checkInMethod: 'MANUAL_ENTRY',
        ineligibleReason: 'ALREADY_CHECKED_IN',
        statusMessage: 'Already checked in.',
      })
      .mockResolvedValueOnce({
        registrationId: 'reg-3',
        ticketId: 'tick-3',
        registrationReference: 'REG-99887766',
        ticketReference: 'DOH-99887766',
        donorFullName: 'Tharindu Jayasinghe',
        registrationStatus: 'CONFIRMED',
        ticketStatus: 'EXPIRED',
        eventName: 'Drops of Hope 2027',
        eventDate: '2027-02-20',
        venue: 'SLIIT Main Auditorium',
        timeZone: 'Asia/Colombo',
        assignedSlotId: 'slot-1',
        assignedSlotLabel: '09:00 AM – 10:00 AM',
        assignedSlotStartTime: '09:00',
        assignedSlotEndTime: '10:00',
        eligibleForCheckIn: false,
        alreadyCheckedIn: false,
        checkedInAt: null,
        checkedInByName: null,
        checkedInByEmail: null,
        checkInMethod: null,
        ineligibleReason: 'TICKET_EXPIRED',
        statusMessage: 'This QR ticket has expired.',
      });

    renderPage();

    const input = screen.getByLabelText(/Manual ticket reference or token/i);
    fireEvent.change(input, { target: { value: 'doh-aabbccdd' } });
    fireEvent.click(screen.getByRole('button', { name: 'Verify Ticket' }));

    await waitFor(() => {
      expect(screen.getByText('Donor Already Checked In')).toBeInTheDocument();
    });
    expect(verifyMock).toHaveBeenCalledWith('DOH-AABBCCDD');

    fireEvent.change(input, { target: { value: 'REG-99887766' } });
    fireEvent.click(screen.getByRole('button', { name: 'Verify Ticket' }));

    await waitFor(() => {
      expect(screen.getByText('This QR ticket has expired.')).toBeInTheDocument();
    });
  });
});

