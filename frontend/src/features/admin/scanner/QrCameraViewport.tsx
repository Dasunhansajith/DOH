import { useCallback, useEffect, useRef, useState } from 'react';
import { Camera, CameraOff, RefreshCw, RotateCcw, SwitchCamera } from 'lucide-react';
import { cn } from '@/utils/cn';
import { createQrFrameDecoder, type QrFrameDecoder } from './qrFrameDecoder';

interface QrCameraViewportProps {
  paused: boolean;
  onDetected: (rawValue: string) => void;
  onScanAgain: () => void;
  createDecoder?: () => QrFrameDecoder;
}

function resolveCameraErrorMessage(err: unknown): string {
  if (typeof window !== 'undefined' && !window.isSecureContext) {
    return 'Camera access requires HTTPS on mobile browsers (or localhost on desktop). Use Manual Ticket Entry below.';
  }
  if (err instanceof DOMException || (err instanceof Error && 'name' in err)) {
    const name = err.name;
    if (name === 'NotAllowedError' || name === 'PermissionDeniedError' || name === 'SecurityError') {
      return 'Camera permission was denied. Enable camera access in browser settings or use Manual Ticket Entry below.';
    }
    if (name === 'NotFoundError' || name === 'DevicesNotFoundError') {
      return 'No camera was found on this device. Use Manual Ticket Entry below.';
    }
    if (name === 'NotReadableError' || name === 'TrackStartError') {
      return 'Camera is currently in use by another app. Close the other app or use Manual Ticket Entry.';
    }
    if (name === 'OverconstrainedError' || name === 'ConstraintNotSatisfiedError') {
      return 'Requested camera lens is unavailable on this device. Try switching cameras or use Manual Ticket Entry below.';
    }
  }
  return 'Unable to start camera scanner. Please use Manual Ticket Entry below.';
}

export function QrCameraViewport({
  paused,
  onDetected,
  onScanAgain,
  createDecoder = createQrFrameDecoder,
}: QrCameraViewportProps) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const decoderRef = useRef<QrFrameDecoder | null>(null);
  const mountedRef = useRef(true);
  const startRequestIdRef = useRef(0);
  const decodingFrameRef = useRef(false);
  const pausedRef = useRef(paused);

  const [cameraActive, setCameraActive] = useState(false);
  const [starting, setStarting] = useState(false);
  const [cameraError, setCameraError] = useState<string | null>(null);
  const [devices, setDevices] = useState<MediaDeviceInfo[]>([]);
  const [activeDeviceIndex, setActiveDeviceIndex] = useState(0);

  useEffect(() => {
    pausedRef.current = paused;
  }, [paused]);

  const stopTracks = useCallback((invalidatePendingStart = true) => {
    if (invalidatePendingStart) {
      startRequestIdRef.current += 1;
    }
    decodingFrameRef.current = false;

    if (streamRef.current) {
      streamRef.current.getTracks().forEach((track) => {
        track.onended = null;
        track.stop();
      });
      streamRef.current = null;
    }
    if (videoRef.current) {
      videoRef.current.pause();
      videoRef.current.srcObject = null;
    }
    if (decoderRef.current) {
      decoderRef.current.dispose();
      decoderRef.current = null;
    }
    if (mountedRef.current) {
      setCameraActive(false);
      setStarting(false);
    }
  }, []);

  // Release camera tracks and decoder resources when leaving page
  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      stopTracks(true);
    };
  }, [stopTracks]);

  const startCameraStream = useCallback(
    async (explicitDeviceId?: string) => {
      setCameraError(null);
      if (
        typeof navigator === 'undefined' ||
        !navigator.mediaDevices ||
        typeof navigator.mediaDevices.getUserMedia !== 'function'
      ) {
        setCameraError(
          typeof window !== 'undefined' && window.isSecureContext
            ? 'Camera API is unavailable in this browser. Use Manual Ticket Entry below.'
            : 'Camera access requires HTTPS on mobile browsers (or localhost). Use Manual Ticket Entry below.',
        );
        return;
      }

      stopTracks(true);
      const requestId = startRequestIdRef.current;
      setStarting(true);

      const acquireStream = async (deviceId?: string): Promise<MediaStream> => {
        const constraints: MediaStreamConstraints = {
          audio: false,
          video: deviceId
            ? { deviceId: { exact: deviceId }, width: { ideal: 1280 }, height: { ideal: 720 } }
            : { facingMode: { ideal: 'environment' }, width: { ideal: 1280 }, height: { ideal: 720 } },
        };
        try {
          return await navigator.mediaDevices.getUserMedia(constraints);
        } catch (err) {
          const isOverconstrained =
            (err instanceof DOMException || (err instanceof Error && 'name' in err)) &&
            (err.name === 'OverconstrainedError' || err.name === 'ConstraintNotSatisfiedError');
          if (deviceId && isOverconstrained) {
            return navigator.mediaDevices.getUserMedia({
              audio: false,
              video: { facingMode: { ideal: 'environment' } },
            });
          }
          throw err;
        }
      };

      try {
        const stream = await acquireStream(explicitDeviceId);

        // If stopped or unmounted while waiting for the browser permission prompt, stop immediately.
        if (!mountedRef.current || requestId !== startRequestIdRef.current) {
          stream.getTracks().forEach((track) => track.stop());
          return;
        }

        streamRef.current = stream;

        stream.getVideoTracks().forEach((track) => {
          track.onended = () => {
            if (streamRef.current === stream && mountedRef.current) {
              stopTracks(false);
            }
          };
        });

        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          await Promise.resolve(videoRef.current.play()).catch(() => undefined);
        }

        if (!mountedRef.current || requestId !== startRequestIdRef.current) {
          stopTracks(false);
          return;
        }

        try {
          if (typeof navigator.mediaDevices.enumerateDevices === 'function') {
            const allDevices = await navigator.mediaDevices.enumerateDevices();
            const videoInputs = allDevices.filter((d) => d.kind === 'videoinput');
            if (mountedRef.current && requestId === startRequestIdRef.current) {
              setDevices(videoInputs);
              const activeTrackDeviceId = stream.getVideoTracks()[0]?.getSettings?.().deviceId;
              const targetId = explicitDeviceId || activeTrackDeviceId;
              if (targetId) {
                const idx = videoInputs.findIndex((d) => d.deviceId === targetId);
                if (idx >= 0) {
                  setActiveDeviceIndex(idx);
                }
              } else {
                const rearIdx = videoInputs.findIndex((d) => /back|rear|environment/i.test(d.label));
                setActiveDeviceIndex(rearIdx >= 0 ? rearIdx : 0);
              }
            }
          }
        } catch {
          // Device enumeration is optional
        }

        if (!decoderRef.current) {
          decoderRef.current = createDecoder();
        }

        if (mountedRef.current && requestId === startRequestIdRef.current) {
          setCameraActive(true);
        }
      } catch (err) {
        if (!mountedRef.current || requestId !== startRequestIdRef.current) {
          return;
        }
        stopTracks(false);
        setCameraError(resolveCameraErrorMessage(err));
      } finally {
        if (mountedRef.current && requestId === startRequestIdRef.current) {
          setStarting(false);
        }
      }
    },
    [createDecoder, stopTracks],
  );

  // Detection loop — runs only while camera is active and not paused
  useEffect(() => {
    if (!cameraActive || paused) {
      return;
    }

    if (!decoderRef.current) {
      decoderRef.current = createDecoder();
    }

    let cancelled = false;
    const interval = window.setInterval(async () => {
      if (
        cancelled ||
        pausedRef.current ||
        decodingFrameRef.current ||
        !videoRef.current ||
        !decoderRef.current
      ) {
        return;
      }

      decodingFrameRef.current = true;
      try {
        const rawValue = await decoderRef.current.decodeVideoFrame(videoRef.current);
        if (!cancelled && !pausedRef.current && rawValue) {
          pausedRef.current = true;
          onDetected(rawValue);
        }
      } catch {
        // Ignore transient single-frame decode errors
      } finally {
        decodingFrameRef.current = false;
      }
    }, 220);

    return () => {
      cancelled = true;
      decodingFrameRef.current = false;
      window.clearInterval(interval);
    };
  }, [cameraActive, paused, onDetected, createDecoder]);

  const handleSwitchCamera = async () => {
    if (starting || devices.length < 2) return;
    const nextIdx = (activeDeviceIndex + 1) % devices.length;
    setActiveDeviceIndex(nextIdx);
    await startCameraStream(devices[nextIdx].deviceId);
  };

  return (
    <div className="space-y-3.5 sm:space-y-4">
      <div className="relative aspect-[3/4] min-h-[250px] max-h-[58dvh] w-full overflow-hidden rounded-2xl border border-[#171717]/15 bg-[#171717] shadow-inner min-[480px]:aspect-[4/3] sm:aspect-video sm:max-h-none sm:rounded-3xl">
        <video
          ref={videoRef}
          autoPlay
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
          <div className="pointer-events-none absolute inset-0 flex items-center justify-center p-4 sm:p-6">
            <div className="relative h-40 w-40 rounded-2xl border-2 border-white/40 shadow-[0_0_0_9999px_rgba(0,0,0,0.42)] min-[375px]:h-48 min-[375px]:w-48 sm:h-56 sm:w-56">
              <span className="absolute -top-0.5 -left-0.5 h-6 w-6 rounded-tl-xl border-t-4 border-l-4 border-[#C8102E] sm:h-7 sm:w-7" />
              <span className="absolute -top-0.5 -right-0.5 h-6 w-6 rounded-tr-xl border-t-4 border-r-4 border-[#C8102E] sm:h-7 sm:w-7" />
              <span className="absolute -bottom-0.5 -left-0.5 h-6 w-6 rounded-bl-xl border-b-4 border-l-4 border-[#C8102E] sm:h-7 sm:w-7" />
              <span className="absolute -right-0.5 -bottom-0.5 h-6 w-6 rounded-br-xl border-r-4 border-b-4 border-[#C8102E] sm:h-7 sm:w-7" />
              <div className="absolute inset-x-2 top-1/2 -translate-y-1/2 text-center sm:inset-x-3">
                <span className="inline-block rounded-full bg-black/70 px-2.5 py-1 text-[10px] font-bold tracking-wider text-white uppercase sm:px-3 sm:text-[11px]">
                  {paused ? 'Scan Paused' : 'Align QR Ticket'}
                </span>
              </div>
            </div>
          </div>
        ) : (
          <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 p-5 text-center text-white sm:p-6">
            <div className="flex h-13 w-13 items-center justify-center rounded-2xl bg-white/10 sm:h-14 sm:w-14">
              <Camera className="h-6 w-6 text-[#FCA5A5] sm:h-7 sm:w-7" aria-hidden="true" />
            </div>
            <div>
              <p className="font-display text-base font-extrabold">Camera Ready</p>
              <p className="mt-1 max-w-sm text-xs text-neutral-300">
                Tap <strong>Start Camera</strong> to request permission and begin scanning donor
                QR passes, or use Manual Ticket Entry below.
              </p>
            </div>
          </div>
        )}
      </div>

      {cameraError ? (
        <div
          role="alert"
          className="rounded-xl border border-[#C8102E]/25 bg-[#C8102E]/8 px-4 py-3 text-xs font-semibold text-[#991B1B]"
        >
          {cameraError}
        </div>
      ) : null}

      <div className="grid grid-cols-2 gap-2.5 pb-1 sm:flex sm:flex-wrap sm:pb-0">
        {!cameraActive ? (
          <button
            type="button"
            disabled={starting}
            onClick={() => void startCameraStream()}
            className="col-span-2 inline-flex min-h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#C8102E] px-5 text-sm font-bold text-white shadow-xs transition hover:bg-[#a60d26] disabled:opacity-55 sm:w-auto sm:flex-none"
          >
            <Camera className="h-4 w-4" aria-hidden="true" />
            <span>{starting ? 'Starting Camera...' : 'Start Camera'}</span>
          </button>
        ) : (
          <>
            <button
              type="button"
              onClick={() => stopTracks(true)}
              className={cn(
                'inline-flex min-h-12 items-center justify-center gap-2 rounded-xl bg-[#171717] px-4 text-xs font-bold text-white transition hover:bg-[#C8102E]',
                devices.length <= 1 && !paused && 'col-span-1',
              )}
            >
              <CameraOff className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Stop Camera</span>
            </button>

            {devices.length > 1 ? (
              <button
                type="button"
                onClick={() => void handleSwitchCamera()}
                className="inline-flex min-h-12 items-center justify-center gap-2 rounded-xl border border-[#171717]/15 bg-white px-4 text-xs font-bold text-[#171717] transition hover:border-[#C8102E]/40 hover:text-[#C8102E]"
              >
                <SwitchCamera className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>Switch Camera</span>
              </button>
            ) : null}

            {paused ? (
              <button
                type="button"
                onClick={onScanAgain}
                className="col-span-2 inline-flex min-h-12 items-center justify-center gap-2 rounded-xl bg-[#C8102E] px-4 text-xs font-bold text-white transition hover:bg-[#a60d26] sm:col-span-1"
              >
                <RotateCcw className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>Scan Again</span>
              </button>
            ) : null}

            {!paused ? (
              <span
                className={cn(
                  'inline-flex min-h-12 items-center justify-center gap-1.5 rounded-xl bg-emerald-50 px-3.5 text-xs font-bold text-emerald-700',
                  devices.length > 1 ? 'col-span-2 sm:col-span-1' : 'col-span-1',
                )}
              >
                <RefreshCw className="h-3.5 w-3.5 animate-spin shrink-0" aria-hidden="true" />
                <span>Listening...</span>
              </span>
            ) : null}
          </>
        )}
      </div>
    </div>
  );
}
