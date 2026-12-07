import { afterEach, describe, expect, it, vi } from 'vitest';
import { createQrFrameDecoder, isNativeQrBarcodeDetectorAvailable } from './qrFrameDecoder';

function createMockVideo(overrides?: Partial<HTMLVideoElement>): HTMLVideoElement {
  return {
    readyState: 4,
    videoWidth: 1280,
    videoHeight: 720,
    ...overrides,
  } as unknown as HTMLVideoElement;
}

describe('qrFrameDecoder', () => {
  const originalBarcodeDetector = window.BarcodeDetector;

  afterEach(() => {
    window.BarcodeDetector = originalBarcodeDetector;
    vi.restoreAllMocks();
  });

  it('falls back to ZXing reader when BarcodeDetector is unavailable (iPhone Safari)', async () => {
    window.BarcodeDetector = undefined;

    const mockContext = { drawImage: vi.fn() } as unknown as CanvasRenderingContext2D;
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(mockContext);

    const decodeFromCanvas = vi.fn().mockReturnValue({
      getText: () => 'https://dropofhope.vercel.app/ticket/verify?token=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcdefG',
    });

    const decoder = createQrFrameDecoder({
      createZxingReader: () => ({ decodeFromCanvas }),
    });

    const decoded = await decoder.decodeVideoFrame(createMockVideo());

    expect(decoded).toBe(
      'https://dropofhope.vercel.app/ticket/verify?token=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcdefG',
    );
    expect(decoder.getEngine()).toBe('zxing');
    expect(decodeFromCanvas).toHaveBeenCalledTimes(1);
    decoder.dispose();
  });

  it('falls back to ZXing when native BarcodeDetector omits qr_code format', async () => {
    class PartialBarcodeDetector {
      static async getSupportedFormats() {
        return ['ean_13'];
      }
      async detect() {
        return [];
      }
    }
    window.BarcodeDetector = PartialBarcodeDetector;

    expect(await isNativeQrBarcodeDetectorAvailable()).toBe(false);

    const mockContext = { drawImage: vi.fn() } as unknown as CanvasRenderingContext2D;
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(mockContext);

    const decodeFromCanvas = vi.fn().mockReturnValue({ getText: () => 'DOH-A1B2C3D4' });
    const decoder = createQrFrameDecoder({
      createZxingReader: () => ({ decodeFromCanvas }),
    });

    expect(await decoder.decodeVideoFrame(createMockVideo())).toBe('DOH-A1B2C3D4');
    expect(decoder.getEngine()).toBe('zxing');
    decoder.dispose();
  });

  it('uses native BarcodeDetector when available and falls back to ZXing if detect throws', async () => {
    const detectMock = vi
      .fn()
      .mockResolvedValueOnce([{ rawValue: 'DOH-11223344' }])
      .mockRejectedValueOnce(new Error('WebKit native error'));

    class WorkingBarcodeDetector {
      static async getSupportedFormats() {
        return ['qr_code'];
      }
      detect = detectMock;
    }
    window.BarcodeDetector = WorkingBarcodeDetector;

    const mockContext = { drawImage: vi.fn() } as unknown as CanvasRenderingContext2D;
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(mockContext);
    const decodeFromCanvas = vi.fn().mockReturnValue({ getText: () => 'REG-AABBCCDD' });

    const decoder = createQrFrameDecoder({
      createZxingReader: () => ({ decodeFromCanvas }),
    });

    expect(await decoder.decodeVideoFrame(createMockVideo())).toBe('DOH-11223344');
    expect(decoder.getEngine()).toBe('native');

    expect(await decoder.decodeVideoFrame(createMockVideo())).toBe('REG-AABBCCDD');
    expect(decoder.getEngine()).toBe('zxing');
    decoder.dispose();
  });

  it('ignores non-ready video frames and transient NotFound exceptions', async () => {
    window.BarcodeDetector = undefined;
    const mockContext = { drawImage: vi.fn() } as unknown as CanvasRenderingContext2D;
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(mockContext);

    const decodeFromCanvas = vi.fn().mockImplementation(() => {
      throw new Error('NotFoundException');
    });

    const decoder = createQrFrameDecoder({
      createZxingReader: () => ({ decodeFromCanvas }),
    });

    expect(await decoder.decodeVideoFrame(createMockVideo({ readyState: 1 }))).toBeNull();
    expect(decodeFromCanvas).not.toHaveBeenCalled();

    expect(await decoder.decodeVideoFrame(createMockVideo({ readyState: 4 }))).toBeNull();
    expect(decodeFromCanvas).toHaveBeenCalledTimes(1);
    decoder.dispose();
  });
});

