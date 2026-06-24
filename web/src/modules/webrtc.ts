export type ConnectionState = 'new' | 'connecting' | 'connected' | 'disconnected' | 'failed';

export interface PeerCallbacks {
  onStateChange: (state: ConnectionState) => void;
  onMessage: (data: ArrayBuffer | string) => void;
  onIceCandidate: (candidate: RTCIceCandidateInit) => void;
  onBufferedAmountLow: () => void;
}

export class FlashDropPeer {
  private pc: RTCPeerConnection;
  private dc: RTCDataChannel | null = null;
  private readonly callbacks: PeerCallbacks;
  private _messageHandler: ((data: ArrayBuffer | string) => void) | null = null;

  constructor(
    isInitiator: boolean,
    callbacks: PeerCallbacks,
  ) {
    this.callbacks = callbacks;

    this.pc = new RTCPeerConnection({ iceServers: [] });

    this.pc.onicecandidate = (e) => {
      if (e.candidate) {
        this.callbacks.onIceCandidate({
          candidate: e.candidate.candidate,
          sdpMid: e.candidate.sdpMid,
          sdpMLineIndex: e.candidate.sdpMLineIndex,
        });
      }
    };

    this.pc.onconnectionstatechange = () => {
      const stateMap: Record<string, ConnectionState> = {
        new: 'new',
        connecting: 'connecting',
        connected: 'connected',
        disconnected: 'disconnected',
        failed: 'failed',
        closed: 'disconnected',
      };
      this.callbacks.onStateChange(stateMap[this.pc.connectionState] ?? 'new');
    };

    if (isInitiator) {
      this.dc = this.pc.createDataChannel('flashdrop', { ordered: true });
      this.setupDataChannel(this.dc);
    } else {
      this.pc.ondatachannel = (event) => {
        this.dc = event.channel;
        this.setupDataChannel(this.dc);
      };
    }
  }

  async createOffer(): Promise<RTCSessionDescriptionInit> {
    const offer = await this.pc.createOffer();
    await this.pc.setLocalDescription(offer);
    await this.waitForIceGathering();
    return this.pc.localDescription!;
  }

  async acceptOffer(offer: RTCSessionDescriptionInit): Promise<RTCSessionDescriptionInit> {
    await this.pc.setRemoteDescription(new RTCSessionDescription(offer));
    const answer = await this.pc.createAnswer();
    await this.pc.setLocalDescription(answer);
    await this.waitForIceGathering();
    return this.pc.localDescription!;
  }

  async acceptAnswer(answer: RTCSessionDescriptionInit): Promise<void> {
    await this.pc.setRemoteDescription(new RTCSessionDescription(answer));
  }

  async addIceCandidate(candidate: RTCIceCandidateInit): Promise<void> {
    try {
      await this.pc.addIceCandidate(new RTCIceCandidate(candidate));
    } catch {
      // Ignore failed candidates - common in LAN setups
    }
  }

  send(data: ArrayBuffer | string): void {
    if (this.dc?.readyState === 'open') {
      this.dc.send(data as never);
    }
  }

  set onMessage(handler: ((data: ArrayBuffer | string) => void) | null) {
    this._messageHandler = handler;
    if (this.dc) {
      this.dc.onmessage = handler
        ? (e) => handler(e.data)
        : null;
    }
  }

  get bufferedAmount(): number {
    return this.dc?.bufferedAmount ?? 0;
  }

  get isOpen(): boolean {
    return this.dc?.readyState === 'open';
  }

  close(): void {
    this.dc?.close();
    this.pc.close();
  }

  private setupDataChannel(dc: RTCDataChannel): void {
    dc.binaryType = 'arraybuffer';
    dc.bufferedAmountLowThreshold = 64 * 1024;

    dc.onopen = () => {
      this.callbacks.onStateChange('connected');
    };

    dc.onclose = () => {
      this.callbacks.onStateChange('disconnected');
    };

    dc.onmessage = (e) => {
      this._messageHandler?.(e.data);
      this.callbacks.onMessage(e.data);
    };

    dc.onbufferedamountlow = () => {
      this.callbacks.onBufferedAmountLow();
    };
  }

  private waitForIceGathering(): Promise<void> {
    return new Promise((resolve) => {
      if (this.pc.iceGatheringState === 'complete') {
        resolve();
        return;
      }

      const timeout = setTimeout(() => {
        this.pc.removeEventListener('icegatheringstatechange', handler);
        resolve();
      }, 3000);

      const handler = () => {
        if (this.pc.iceGatheringState === 'complete') {
          clearTimeout(timeout);
          this.pc.removeEventListener('icegatheringstatechange', handler);
          resolve();
        }
      };

      this.pc.addEventListener('icegatheringstatechange', handler);
    });
  }
}
