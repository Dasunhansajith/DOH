import { BrowserQRCodeReader } from '@zxing/browser';

export interface BarcodeResult {
  rawValue: string;
}

export interface BarcodeDetectorInstance {
  detect: (source: HTMLVideoElement) => Promise<BarcodeResult[]>;
}

export interface BarcodeDetectorConstructor {
  new (options?: { formats?: string[] }): BarcodeDetectorInstance;
  getSupportedFormats?: () => Promise<string[]>;
}

declare global {
  interface Window {
    BarcodeDetector?: BarcodeDetectorConstructor;
  }
}

export type DecoderEngine = 'native' | 'zxing';

export interface QrFrameDecoder {
  decodeVideoFrame: (video: HTMLVideoElement) => Promise<string | null>;
  getEngine: () => DecoderEngine | 'uninitialized';
  dispose: () => void;
}

const MAX_DECODE_DIMENSION = 960;

export async function isNativeQrBarcodeDetectorAvailable(): Promise<boolean> {
  if (typeof window === 'undefined' || typeof window.BarcodeDetector !== 'function') {
    return false;
  }

  if (typeof window.BarcodeDetector.getSupportedFormats === 'function') {
    try {
      const supported = await window.BarcodeDetector.getSupportedFormats();
      if (!supported.includes('qr_code')) {
        return false;
      }
    } catch {
      return false;
    }
  }

  try {
    // Validate constructor accepts qr_code on all platforms
    new window.BarcodeDetector({ formats: ['qr_code'] });
    return true;
  } catch {
    return false;
  }
}

function drawVideoFrameToCanvas(
  video: HTMLVideoElement,
  canvas: HTMLCanvasElement,
): CanvasRenderingContext2D | null {
  const sourceWidth = video.videoWidth;
  const sourceHeight = video.videoHeight;
  if (sourceWidth <= 0 || sourceHeight <= 0) {
    return null;
  }

  const maxSide = Math.max(sourceWidth, sourceHeight);
  const scale = maxSide > MAX_DECODE_DIMENSION ? MAX_DECODE_DIMENSION / maxSide : 1;
  const targetWidth = Math.max(1, Math.round(sourceWidth * scale));
  const targetHeight = Math.max(1, Math.round(sourceHeight * scale));

  if (canvas.width !== targetWidth || canvas.height !== targetHeight) {
    canvas.width = targetWidth;
    canvas.height = targetHeight;
  }

  const ctx = canvas.getContext('2d', { willReadFrequently: true });
  if (!ctx) {
    return null;
  }

  ctx.drawImage(video, 0, 0, targetWidth, targetHeight);
  return ctx;
}

/**
 * Creates a cross-browser QR video frame decoder using native BarcodeDetector
 * when supported and falling back transparently to @zxing/browser on iPhone Safari,
 * Firefox, and any runtime without native QR decoding.
 */
export function createQrFrameDecoder(options?: {
  createZxingReader?: () => Pick<BrowserQRCodeReader, 'decodeFromCanvas'>;
}): QrFrameDecoder {
  let engine: DecoderEngine | 'uninitialized' = 'uninitialized';
  let nativeDetector: BarcodeDetectorInstance | null = null;
  let zxingReader: Pick<BrowserQRCodeReader, 'decodeFromCanvas'> | null = null;
  let canvas: HTMLCanvasElement | null = null;
  let initPromise: Promise<void> | null = null;
  let disposed = false;

  const ensureZxingReader = () => {
    if (!zxingReader) {
      zxingReader = options?.createZxingReader
        ? options.createZxingReader()
        : new BrowserQRCodeReader();
    }
    return zxingReader;
  };

  const ensureInitialized = async () => {
    if (engine !== 'uninitialized' || disposed) {
      return;
    }
    if (!initPromise) {
      initPromise = (async () => {
        const nativeSupported = await isNativeQrBarcodeDetectorAvailable();
        if (disposed) return;

        if (nativeSupported && window.BarcodeDetector) {
          try {
            nativeDetector = new window.BarcodeDetector({ formats: ['qr_code'] });
            engine = 'native';
            return;
          } catch {
            nativeDetector = null;
          }
        }

        ensureZxingReader();
        engine = 'zxing';
      })();
    }
    await initPromise;
  };

  const decodeWithZxing = (video: HTMLVideoElement): string | null => {
    if (typeof document === 'undefined') {
      return null;
    }
    if (!canvas) {
      canvas = document.createElement('canvas');
    }

    const ctx = drawVideoFrameToCanvas(video, canvas);
    if (!ctx) {
      return null;
    }

    try {
      const reader = ensureZxingReader();
      const result = reader.decodeFromCanvas(canvas);
      const raw = result?.getText()?.trim();
      return raw ? raw : null;
    } catch {
      // Expected on frames with no readable QR code (e.g. NotFoundException)
      return null;
    }
  };

  return {
    getEngine: () => engine,
    decodeVideoFrame: async (video: HTMLVideoElement): Promise<string | null> => {
      if (disposed || video.readyState < 2 || video.videoWidth <= 0 || video.videoHeight <= 0) {
        return null;
      }

      await ensureInitialized();
      if (disposed) {
        return null;
      }

      if (engine === 'native' && nativeDetector) {
        try {
          const codes = await nativeDetector.detect(video);
          const match = codes.find((code) => code.rawValue && code.rawValue.trim().length > 0);
          return match ? match.rawValue.trim() : null;
        } catch {
          // Disable native detector on unexpected runtime failures and fall back to ZXing
          nativeDetector = null;
          engine = 'zxing';
          ensureZxingReader();
        }
      }

      return decodeWithZxing(video);
    },
    dispose: () => {
      disposed = true;
      nativeDetector = null;
      zxingReader = null;
      if (canvas) {
        canvas.width = 0;
        canvas.height = 0;
        canvas = null;
      }
    },
  };
}

