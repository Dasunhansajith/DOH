import { useCallback, useEffect, useRef, useState } from 'react';
import { Camera, CameraOff, RefreshCw, RotateCcw, SwitchCamera } from 'lucide-react';
import { cn } from '@/utils/cn';

interface BarcodeResult {
  rawValue: string;
}

interface BarcodeDetectorInstance {
  detect: (source: HTMLVideoElement) => Promise<BarcodeResult[]>;
}

interface BarcodeDetectorConstructor {
  new (options?: { formats?: string[] }): BarcodeDetectorInstance;
}

declare global {
  interface Window {
    BarcodeDetector?: BarcodeDetectorConstructor;
  }
}

interface QrCameraViewportProps {
  paused: boolean;
  onDetected: (rawValue: string) => void;
  onScanAgain: () => void;
}

function resolveCameraErrorMessage(err: unknown): string {
  if (typeof window !== 'undefined' && !window.isSecureContext) {
    return 'Camera access requires HTTPS on mobile browsers (or localhost on desktop). Use Manual Ticket Entry below.';
  }
  if (err instanceof DOMException) {
    if (err.name === 'NotAllowedError' || err.name === 'PermissionDeniedError') {
      return 'Camera permission was denied. Enable camera access in browser settings or use Manual Ticket Entry below.';
    }
    if (err.name === 'NotFoundError' || err.name === 'DevicesNotFoundError') {
      return 'No camera was found on this device. Use Manual Ticket Entry below.';
    }
    if (err.name === 'NotReadableError' || err.name === 'TrackStartError') {
      return 'Camera is currently in use by another app. Close the other app or use Manual Ticket Entry.';
    }
  }
  return 'Unable to start camera scanner. Please use Manual Ticket Entry below.';
}

export function QrCameraViewport({
  paused,
  onDetected,
  onScanAgain,
}: QrCameraViewportProps) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const detectorRef = useRef<BarcodeDetectorInstance | null>(null);
  const pausedRef = useRef(paused);

  const [cameraActive, setCameraActive] = useState(false);
  const [starting, setStarting] = useState(false);
  const [cameraError, setCameraError] = useState<string | null>(null);
  const [detectorSupported] = useState<boolean>(
    () => typeof window !== 'undefined' && Boolean(window.BarcodeDetector),
  );
  const [devices, setDevices] = useState<MediaDeviceInfo[]>([]);
  const [activeDeviceIndex, setActiveDeviceIndex] = useState(0);

  useEffect(() => {
    pausedRef.current = paused;
  }, [paused]);

  const stopTracks = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((track) => track.stop());
      streamRef.current = null;
    }
    if (videoRef.current) {
      videoRef.current.srcObject = null;
    }
    setCameraActive(false);
  }, []);

  // Release camera tracks when leaving page
  useEffect(() => {
    return () => {
      stopTracks();
    };
  }, [stopTracks]);

  const startCameraStream = useCallback(
    async (explicitDeviceId?: string) => {
      setCameraError(null);
      if (
        typeof navigator === 'undefined' ||
        !navigator.mediaDevices ||
        !navigator.mediaDevices.getUserMedia
      ) {
        setCameraError(
          window.isSecureContext
            ? 'Camera API is unavailable in this browser. Use Manual Ticket Entry below.'
            : 'Camera access requires HTTPS on mobile browsers (or localhost). Use Manual Ticket Entry below.',
        );
        return;
      }

      stopTracks();
      setStarting(true);

      try {
        const constraints: MediaStreamConstraints = {
          audio: false,
          video: explicitDeviceId
            ? { deviceId: { exact: explicitDeviceId }, width: { ideal: 1280 }, height: { ideal: 720 } }
            : { facingMode: { ideal: 'environment' }, width: { ideal: 1280 }, height: { ideal: 720 } },
        };

        const stream = await navigator.mediaDevices.getUserMedia(constraints);
        streamRef.current = stream;

        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          await videoRef.current.play();
        }

        try {
          const allDevices = await navigator.mediaDevices.enumerateDevices();
          const videoInputs = allDevices.filter((d) => d.kind === 'videoinput');
          setDevices(videoInputs);
          if (explicitDeviceId) {
            const idx = videoInputs.findIndex((d) => d.deviceId === explicitDeviceId);
            if (idx >= 0) setActiveDeviceIndex(idx);
          } else {
            const rearIdx = videoInputs.findIndex((d) =>
              /back|rear|environment/i.test(d.label),
            );
            setActiveDeviceIndex(rearIdx >= 0 ? rearIdx : 0);
          }
        } catch {
          // Device enumeration is optional
        }

        if (window.BarcodeDetector && !detectorRef.current) {
          detectorRef.current = new window.BarcodeDetector({ formats: ['qr_code'] });
        }

        setCameraActive(true);
      } catch (err) {
        stopTracks();
        setCameraError(resolveCameraErrorMessage(err));
      } finally {
        setStarting(false);
      }
    },
    [stopTracks],
  );

  // Detection loop — runs only while camera is active and not paused
  useEffect(() => {
    if (!cameraActive || paused || !detectorRef.current) {
      return;
    }

    let cancelled = false;
    const interval = window.setInterval(async () => {
      if (cancelled || pausedRef.current || !videoRef.current || !detectorRef.current) {
        return;
      }
      if (videoRef.current.readyState < 2) {
        return;
      }
      try {
        const codes = await detectorRef.current.detect(videoRef.current);
        if (!cancelled && !pausedRef.current && codes.length > 0 && codes[0].rawValue) {
          pausedRef.current = true;
          onDetected(codes[0].rawValue.trim());
        }
      } catch {
        // Ignore transient single-frame decode errors
      }
    }, 220);

    return () => {
      cancelled = true;
      window.clearInterval(interval);
    };
  }, [cameraActive, paused, onDetected]);

  const handleSwitchCamera = async () => {
    if (devices.length < 2) return;
    const nextIdx = (activeDeviceIndex + 1) % devices.length;
    setActiveDeviceIndex(nextIdx);
    await startCameraStream(devices[nextIdx].deviceId);
  };

  return (
    <div className="space-y-4">
      <div className="relative aspect-[4/3] w-full overflow-hidden rounded-3xl border border-[#171717]/15 bg-[#171717] shadow-inner sm:aspect-video">
        <video
          ref={videoRef}
          muted
          playsInline
          aria-label="QR ticket camera viewfinder"
          className={cn(
            'h-full w-full object-cover transition-opacity duration-200',
            cameraActive ? 'opacity-100' : 'opacity-0',
          )}
        />

        {/* Scanning Reticle */}
        {cameraActive ? (
          <div className="pointer-events-none absolute inset-0 flex items-center justify-center p-6">
            <div className="relative h-48 w-48 rounded-2xl border-2 border-white/40 shadow-[0_0_0_9999px_rgba(0,0,0,0.42)] sm:h-56 sm:w-56">
              <span className="absolute -top-0.5 -left-0.5 h-7 w-7 rounded-tl-xl border-t-4 border-l-4 border-[#C8102E]" />
              <span className="absolute -top-0.5 -right-0.5 h-7 w-7 rounded-tr-xl border-t-4 border-r-4 border-[#C8102E]" />
              <span className="absolute -bottom-0.5 -left-0.5 h-7 w-7 rounded-bl-xl border-b-4 border-l-4 border-[#C8102E]" />
              <span className="absolute -right-0.5 -bottom-0.5 h-7 w-7 rounded-br-xl border-r-4 border-b-4 border-[#C8102E]" />
              <div className="absolute inset-x-3 top-1/2 -translate-y-1/2 text-center">
                <span className="rounded-full bg-black/70 px-3 py-1 text-[11px] font-bold tracking-wider text-white uppercase">
                  {paused ? 'Scan Paused' : 'Align QR Ticket'}
                </span>
              </div>
            </div>
          </div>
        ) : (
          <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 p-6 text-center text-white">
            <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-white/10">
              <Camera className="h-7 w-7 text-[#FCA5A5]" aria-hidden="true" />
            </div>
            <div>
              <p className="font-display text-base font-extrabold">Camera Ready</p>
              <p className="mt-1 max-w-sm text-xs text-neutral-300">
                Click <strong>Start Camera</strong> to request permission and begin scanning donor
                QR passes, or use Manual Ticket Entry below.
              </p>
            </div>
          </div>
        )}
      </div>

      {!detectorSupported && cameraActive ? (
        <div
          role="status"
          className="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-xs text-amber-900"
        >
          Automatic browser QR decoding (<code>BarcodeDetector</code>) is unavailable in this
          browser. Use Chrome/Edge on Android or Desktop, or enter the ticket/registration code
          manually below.
        </div>
      ) : null}

      {cameraError ? (
        <div
          role="alert"
          className="rounded-xl border border-[#C8102E]/25 bg-[#C8102E]/8 px-4 py-3 text-xs font-semibold text-[#991B1B]"
        >
          {cameraError}
        </div>
      ) : null}

      <div className="flex flex-wrap gap-2.5">
        {!cameraActive ? (
          <button
            type="button"
            disabled={starting}
            onClick={() => void startCameraStream()}
            className="inline-flex min-h-12 flex-1 items-center justify-center gap-2 rounded-xl bg-[#C8102E] px-5 text-sm font-bold text-white shadow-xs transition hover:bg-[#a60d26] disabled:opacity-55 sm:flex-none"
          >
            <Camera className="h-4 w-4" aria-hidden="true" />
            <span>{starting ? 'Starting Camera...' : 'Start Camera'}</span>
          </button>
        ) : (
          <>
            <button
              type="button"
              onClick={stopTracks}
              className="inline-flex min-h-12 items-center justify-center gap-2 rounded-xl bg-[#171717] px-4 text-xs font-bold text-white transition hover:bg-[#C8102E]"
            >
              <CameraOff className="h-4 w-4" aria-hidden="true" />
              <span>Stop Camera</span>
            </button>

            {paused ? (
              <button
                type="button"
                onClick={onScanAgain}
                className="inline-flex min-h-12 items-center justify-center gap-2 rounded-xl bg-[#C8102E] px-4 text-xs font-bold text-white transition hover:bg-[#a60d26]"
              >
                <RotateCcw className="h-4 w-4" aria-hidden="true" />
                <span>Scan Again</span>
              </button>
            ) : null}

            {devices.length > 1 ? (
              <button
                type="button"
                onClick={() => void handleSwitchCamera()}
                className="inline-flex min-h-12 items-center justify-center gap-2 rounded-xl border border-[#171717]/15 bg-white px-4 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
              >
                <SwitchCamera className="h-4 w-4" aria-hidden="true" />
                <span>Switch Camera</span>
              </button>
            ) : null}

            {!paused ? (
              <span className="inline-flex min-h-12 items-center gap-1.5 rounded-xl bg-emerald-50 px-3.5 text-xs font-bold text-emerald-700">
                <RefreshCw className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                <span>Listening...</span>
              </span>
            ) : null}
          </>
        )}
      </div>
    </div>
  );
}
