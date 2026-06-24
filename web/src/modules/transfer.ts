import type { FlashDropPeer } from './webrtc';

const CHUNK_SIZE = 16 * 1024;
const BACKPRESSURE_THRESHOLD = 1024 * 1024;

export interface FileMeta {
  name: string;
  size: number;
  mime: string;
}

export interface TransferProgress {
  fileName: string;
  fileIndex: number;
  totalFiles: number;
  fileSent: number;
  fileSize: number;
  totalSent: number;
  totalSize: number;
  rate: number;
}

export async function sendFiles(
  peer: FlashDropPeer,
  files: File[],
  onProgress: (progress: TransferProgress) => void,
): Promise<void> {
  const totalSize = files.reduce((sum, f) => sum + f.size, 0);
  let totalSent = 0;
  let lastTime = performance.now();
  let lastBytes = 0;
  let rate = 0;

  for (let i = 0; i < files.length; i++) {
    const file = files[i];

    peer.send(JSON.stringify({
      type: 'file-begin',
      name: file.name,
      size: file.size,
      mime: file.type || 'application/octet-stream',
    }));

    let fileSent = 0;
    let offset = 0;

    while (offset < file.size) {
      const end = Math.min(offset + CHUNK_SIZE, file.size);
      const chunk = await file.slice(offset, end).arrayBuffer();

      while (peer.bufferedAmount > BACKPRESSURE_THRESHOLD) {
        await waitForDrain(peer);
      }

      peer.send(chunk);
      offset = end;
      fileSent += chunk.byteLength;
      totalSent += chunk.byteLength;

      const now = performance.now();
      const elapsed = now - lastTime;
      if (elapsed > 250) {
        rate = ((totalSent - lastBytes) / elapsed) * 1000;
        lastTime = now;
        lastBytes = totalSent;
      }

      onProgress({
        fileName: file.name,
        fileIndex: i,
        totalFiles: files.length,
        fileSent,
        fileSize: file.size,
        totalSent,
        totalSize,
        rate,
      });
    }

    peer.send(JSON.stringify({ type: 'file-end' }));
  }

  peer.send(JSON.stringify({ type: 'transfer-complete' }));
}

type SignalingSender = (type: string, payload?: Record<string, unknown>) => void;

export async function sendFilesViaSignaling(
  send: SignalingSender,
  files: File[],
  onProgress: (progress: TransferProgress) => void,
): Promise<void> {
  const totalSize = files.reduce((sum, f) => sum + f.size, 0);
  let totalSent = 0;
  let lastTime = performance.now();
  let lastBytes = 0;
  let rate = 0;

  for (let i = 0; i < files.length; i++) {
    const file = files[i];
    const mime = file.type || 'application/octet-stream';

    send('file-offer', {
      fileName: file.name,
      fileSize: file.size,
      mimeType: mime,
    });

    let fileSent = 0;
    let offset = 0;

    while (offset < file.size) {
      const end = Math.min(offset + CHUNK_SIZE, file.size);
      const chunk = await file.slice(offset, end).arrayBuffer();

      send('file-data', {
        fileName: file.name,
        offset,
        data: arrayBufferToBase64(chunk),
      });

      offset = end;
      fileSent += chunk.byteLength;
      totalSent += chunk.byteLength;

      const now = performance.now();
      const elapsed = now - lastTime;
      if (elapsed > 250) {
        rate = ((totalSent - lastBytes) / elapsed) * 1000;
        lastTime = now;
        lastBytes = totalSent;
      }

      onProgress({
        fileName: file.name,
        fileIndex: i,
        totalFiles: files.length,
        fileSent,
        fileSize: file.size,
        totalSent,
        totalSize,
        rate,
      });
    }

    send('file-complete', { fileName: file.name });
  }

  send('transfer-complete');
}

function arrayBufferToBase64(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  for (let i = 0; i < bytes.byteLength; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function waitForDrain(peer: FlashDropPeer): Promise<void> {
  return new Promise((resolve) => {
    const check = () => {
      if (peer.bufferedAmount <= BACKPRESSURE_THRESHOLD) {
        resolve();
      } else {
        setTimeout(check, 10);
      }
    };
    check();
  });
}

export interface ReceivedFile {
  meta: FileMeta;
  blob: Blob;
}

export type ReceiveEvent =
  | { type: 'file-begin'; meta: FileMeta }
  | { type: 'file-progress'; meta: FileMeta; received: number }
  | { type: 'file-complete'; file: ReceivedFile }
  | { type: 'transfer-complete'; files: ReceivedFile[] };

export class FileReceiver {
  private currentFile: { meta: FileMeta; chunks: ArrayBuffer[]; received: number } | null = null;
  private completedFiles: ReceivedFile[] = [];
  private readonly onEvent: (event: ReceiveEvent) => void;

  constructor(onEvent: (event: ReceiveEvent) => void) {
    this.onEvent = onEvent;
  }

  handleMessage(data: ArrayBuffer | string): void {
    if (typeof data === 'string') {
      const msg = JSON.parse(data);

      if (msg.type === 'file-begin') {
        const meta: FileMeta = {
          name: msg.name,
          size: msg.size,
          mime: msg.mime,
        };
        this.currentFile = { meta, chunks: [], received: 0 };
        this.onEvent({ type: 'file-begin', meta });
      } else if (msg.type === 'file-end') {
        if (this.currentFile) {
          const blob = new Blob(this.currentFile.chunks, {
            type: this.currentFile.meta.mime,
          });
          const file: ReceivedFile = { meta: this.currentFile.meta, blob };
          this.completedFiles.push(file);
          this.onEvent({ type: 'file-complete', file });
          this.currentFile = null;
        }
      } else if (msg.type === 'transfer-complete') {
        this.onEvent({ type: 'transfer-complete', files: [...this.completedFiles] });
      }
    } else {
      if (this.currentFile) {
        this.currentFile.chunks.push(data);
        this.currentFile.received += data.byteLength;
        this.onEvent({
          type: 'file-progress',
          meta: this.currentFile.meta,
          received: this.currentFile.received,
        });
      }
    }
  }

  reset(): void {
    this.currentFile = null;
    this.completedFiles = [];
  }
}

export function triggerDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 200);
}

export function formatBytes(bytes: number): string {
  if (bytes === 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  const value = bytes / 1024 ** i;
  return `${value < 10 ? value.toFixed(1) : Math.round(value)} ${units[i]}`;
}

export function formatRate(bytesPerSecond: number): string {
  return `${formatBytes(bytesPerSecond)}/s`;
}
