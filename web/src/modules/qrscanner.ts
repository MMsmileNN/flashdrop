export class QRScanner {
  private video: HTMLVideoElement;
  private stream: MediaStream | null = null;
  private scanning = false;
  private detector: BarcodeDetector | null = null;

  constructor(videoElement: HTMLVideoElement) {
    this.video = videoElement;
    if ('BarcodeDetector' in window) {
      this.detector = new BarcodeDetector({ formats: ['qr_code'] });
    }
  }

  async start(onResult: (url: string) => void): Promise<void> {
    try {
      this.stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
      });
      this.video.srcObject = this.stream;
      await this.video.play();
      this.scanning = true;
      this.scan(onResult);
    } catch {
      throw new Error('Camera access denied');
    }
  }

  stop(): void {
    this.scanning = false;
    this.stream?.getTracks().forEach((t) => t.stop());
    this.stream = null;
    this.video.srcObject = null;
  }

  private async scan(onResult: (url: string) => void): Promise<void> {
    if (!this.scanning) return;

    if (this.detector && this.video.readyState === this.video.HAVE_ENOUGH_DATA) {
      try {
        const results = await this.detector.detect(this.video);
        for (const result of results) {
          const val = result.rawValue;
          if (val && this.isFlashDropUrl(val)) {
            this.stop();
            onResult(val);
            return;
          }
        }
      } catch {
        // BarcodeDetector failed, try canvas fallback
      }
    }

    requestAnimationFrame(() => this.scan(onResult));
  }

  private isFlashDropUrl(value: string): boolean {
    try {
      const url = new URL(value);
      return url.protocol === 'http:' || url.protocol === 'https:';
    } catch {
      return /^\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}(:\d+)?$/.test(value);
    }
  }

  get isSupported(): boolean {
    return 'BarcodeDetector' in window && navigator.mediaDevices !== undefined;
  }
}

declare global {
  interface Window {
    BarcodeDetector: typeof BarcodeDetector;
  }

  class BarcodeDetector {
    constructor(options?: { formats: string[] });
    detect(source: HTMLVideoElement | HTMLCanvasElement | ImageBitmap): Promise<Array<{ rawValue: string }>>;
  }
}
