import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { QrCameraViewport } from './QrCameraViewport';
import type { QrFrameDecoder } from './qrFrameDecoder';

function createMockStream(deviceId = 'rear-cam-1') {
  const stop = vi.fn();
  const track = {
    kind: 'video',
    stop,
    onended: null as (() => void) | null,
    getSettings: () => ({ deviceId }),
  } as unknown as MediaStreamTrack;
  const stream = {
    getTracks: () => [track],
    getVideoTracks: () => [track],
  } as unknown as MediaStream;
  return { stream, track, stop };
}

describe('QrCameraViewport', () => {
  const originalMediaDevices = navigator.mediaDevices;
  const originalBarcodeDetector = window.BarcodeDetector;

  beforeEach(() => {
    vi.spyOn(HTMLMediaElement.prototype, 'play').mockResolvedValue(undefined);
    vi.spyOn(HTMLMediaElement.prototype, 'pause').mockImplementation(() => undefined);
  });

  afterEach(() => {
    Object.defineProperty(navigator, 'mediaDevices', {
      configurable: true,
      value: originalMediaDevices,
    });
    window.BarcodeDetector = originalBarcodeDetector;
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  it('starts rear camera without BarcodeDetector warning banner on iPhone Safari and cleans up tracks', async () => {
    window.BarcodeDetector = undefined;
    const { stream, stop } = createMockStream('rear-cam');

    const getUserMedia = vi.fn().mockResolvedValue(stream);
    const enumerateDevices = vi.fn().mockResolvedValue([
      { kind: 'videoinput', deviceId: 'front-cam', label: 'Front Camera' },
      { kind: 'videoinput', deviceId: 'rear-cam', label: 'Back Dual Wide Camera' },
    ]);

    Object.defineProperty(navigator, 'mediaDevices', {
      configurable: true,
      value: { getUserMedia, enumerateDevices },
    });

    const decoder: QrFrameDecoder = {
      decodeVideoFrame: vi.fn().mockResolvedValue(null),
      getEngine: () => 'zxing',
      dispose: vi.fn(),
    };

    const { unmount } = render(
      <QrCameraViewport
        paused={false}
        onDetected={vi.fn()}
        onScanAgain={vi.fn()}
        createDecoder={() => decoder}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: /start camera/i }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /stop camera/i })).toBeInTheDocument();
    });

    expect(getUserMedia).toHaveBeenCalledWith({
      audio: false,
      video: {
        facingMode: { ideal: 'environment' },
        width: { ideal: 1280 },
        height: { ideal: 720 },
      },
    });

    // Must not show the legacy "BarcodeDetector is unavailable" error banner
    expect(
      screen.queryByText(/Automatic browser QR decoding/i),
    ).not.toBeInTheDocument();

    const videoEl = screen.getByLabelText(/QR ticket camera viewfinder/i);
    expect(videoEl).toHaveAttribute('playsinline');

    // Switch camera triggers second stream acquisition and releases prior stream
    const frontMock = createMockStream('front-cam');
    getUserMedia.mockResolvedValueOnce(frontMock.stream);

    fireEvent.click(screen.getByRole('button', { name: /switch camera/i }));

    await waitFor(() => {
      expect(stop).toHaveBeenCalledTimes(1);
      expect(getUserMedia).toHaveBeenLastCalledWith({
        audio: false,
        video: {
          deviceId: { exact: 'front-cam' },
          width: { ideal: 1280 },
          height: { ideal: 720 },
        },
      });
    });

    unmount();
    expect(frontMock.stop).toHaveBeenCalledTimes(1);
    expect(decoder.dispose).toHaveBeenCalled();
  });

  it('prevents duplicate scan callbacks when a QR code is detected across consecutive frames', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const { stream } = createMockStream('rear-cam');

    Object.defineProperty(navigator, 'mediaDevices', {
      configurable: true,
      value: {
        getUserMedia: vi.fn().mockResolvedValue(stream),
        enumerateDevices: vi.fn().mockResolvedValue([]),
      },
    });

    const onDetected = vi.fn();
    const decoder: QrFrameDecoder = {
      decodeVideoFrame: vi
        .fn()
        .mockResolvedValue('https://dropofhope.vercel.app/ticket/verify?token=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcdefG'),
      getEngine: () => 'zxing',
      dispose: vi.fn(),
    };

    render(
      <QrCameraViewport
        paused={false}
        onDetected={onDetected}
        onScanAgain={vi.fn()}
        createDecoder={() => decoder}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: /start camera/i }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /stop camera/i })).toBeInTheDocument();
    });

    await vi.advanceTimersByTimeAsync(750);

    expect(onDetected).toHaveBeenCalledTimes(1);
    expect(onDetected).toHaveBeenCalledWith(
      'https://dropofhope.vercel.app/ticket/verify?token=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcdefG',
    );
  });

  it('shows graceful camera permission error while keeping manual fallback guidance', async () => {
    const originalIsSecureContext = window.isSecureContext;
    Object.defineProperty(window, 'isSecureContext', {
      configurable: true,
      value: true,
    });
    Object.defineProperty(navigator, 'mediaDevices', {
      configurable: true,
      value: {
        getUserMedia: vi
          .fn()
          .mockRejectedValue(new DOMException('Permission denied', 'NotAllowedError')),
      },
    });

    try {
      render(
        <QrCameraViewport paused={false} onDetected={vi.fn()} onScanAgain={vi.fn()} />,
      );

      fireEvent.click(screen.getByRole('button', { name: /start camera/i }));

      await waitFor(() => {
        expect(screen.getByRole('alert')).toHaveTextContent(
          /Camera permission was denied/i,
        );
      });
    } finally {
      Object.defineProperty(window, 'isSecureContext', {
        configurable: true,
        value: originalIsSecureContext,
      });
    }
  });
});

