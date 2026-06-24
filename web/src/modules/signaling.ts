export interface SignalingMessage {
  type: string;
  [key: string]: unknown;
}

type MessageHandler = (msg: SignalingMessage) => void;
type BinaryMessageHandler = (data: ArrayBuffer) => void;

export class SignalingClient {
  private ws: WebSocket | null = null;
  private handlers = new Map<string, MessageHandler>();
  private reconnectAttempts = 0;
  private readonly maxReconnectAttempts = 5;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private wsUrl: string;
  private binaryHandler: BinaryMessageHandler | null = null;
  private _onStateChange: ((state: 'connecting' | 'connected' | 'disconnected' | 'error') => void) | null = null;

  constructor(wsUrl: string) {
    this.wsUrl = wsUrl;
  }

  set onStateChange(cb: ((state: 'connecting' | 'connected' | 'disconnected' | 'error') => void) | null) {
    this._onStateChange = cb;
  }

  connect(): Promise<void> {
    return new Promise((resolve, reject) => {
      this._onStateChange?.('connecting');

      try {
        this.ws = new WebSocket(this.wsUrl);
        this.ws.binaryType = 'arraybuffer';
      } catch {
        this._onStateChange?.('error');
        reject(new Error('Failed to create WebSocket'));
        return;
      }

      this.ws.onopen = () => {
        this.reconnectAttempts = 0;
        this._onStateChange?.('connected');
        resolve();
      };

      this.ws.onmessage = (event) => {
        if (typeof event.data !== 'string') {
          this.binaryHandler?.(event.data as ArrayBuffer);
          return;
        }

        try {
          const msg: SignalingMessage = JSON.parse(event.data);
          const handler = this.handlers.get(msg.type);
          if (handler) {
            handler(msg);
          }
        } catch {
          // ignore malformed messages
        }
      };

      this.ws.onclose = () => {
        this._onStateChange?.('disconnected');
        this.tryReconnect();
      };

      this.ws.onerror = () => {
        this._onStateChange?.('error');
        reject(new Error('WebSocket connection failed'));
      };
    });
  }

  on(type: string, handler: MessageHandler): void {
    this.handlers.set(type, handler);
  }

  off(type: string): void {
    this.handlers.delete(type);
  }

  onBinary(handler: BinaryMessageHandler | null): void {
    this.binaryHandler = handler;
  }

  send(type: string, payload: object = {}): void {
    if (this.ws?.readyState !== WebSocket.OPEN) return;
    this.ws.send(JSON.stringify({ type, ...payload }));
  }

  close(): void {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    this.reconnectAttempts = this.maxReconnectAttempts;
    this.ws?.close();
    this.ws = null;
  }

  get isConnected(): boolean {
    return this.ws?.readyState === WebSocket.OPEN;
  }

  private tryReconnect(): void {
    if (this.reconnectAttempts >= this.maxReconnectAttempts) return;
    this.reconnectAttempts++;

    const delay = Math.min(1000 * 2 ** this.reconnectAttempts, 10000);
    this.reconnectTimer = setTimeout(() => {
      this.connect().catch(() => {});
    }, delay);
  }
}
