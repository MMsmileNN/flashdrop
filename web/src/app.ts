import { SignalingClient } from './modules/signaling';
import { FlashDropPeer } from './modules/webrtc';
import {
  sendFiles,
  sendFilesViaSignaling,
  FileReceiver,
  triggerDownload,
  formatBytes,
  formatRate,
  type TransferProgress,
  type FileMeta,
} from './modules/transfer';
import {
  showView,
  switchMode,
  setConnectionBadge,
  el,
  renderFileQueue,
  showReceivePrompt,
  hideReceivePrompt,
  updateTransferProgress,
  renderTransferFileList,
  renderReceiveLog,
  setReceiveStatus,
  showDone,
  formatBytesShort,
  type ReceiveLogItem,
} from './modules/ui';
import { renderQRCode, getConnectionInfo, buildWsUrl, getSessionId } from './modules/qrcode';

type AppMode = 'send' | 'receive';

interface AppState {
  signaling: SignalingClient | null;
  peer: FlashDropPeer | null;
  receiver: FileReceiver | null;
  selectedFiles: File[];
  mode: AppMode;
  peerName: string;
  peerDeviceId: string;
  deviceId: string;
  transferStartTime: number;
  receiveFiles: FileMeta[];
  receiveTotalSize: number;
  receiveLogItems: ReceiveLogItem[];
  connectedOnce: boolean;
  handlingConnectionLoss: boolean;
  closingSignaling: SignalingClient | null;
  closingPeer: FlashDropPeer | null;
  androidTransfer: AndroidTransferState | null;
}

interface AndroidFileMeta extends FileMeta {
  fileId: string;
}

interface AndroidTransferState {
  sessionId: string;
  files: AndroidFileMeta[];
  receivedByFileId: Map<string, number>;
  completedFileIds: Set<string>;
  pendingChunk: { fileId: string; offset: number; size: number } | null;
}

const state: AppState = {
  signaling: null,
  peer: null,
  receiver: null,
  selectedFiles: [],
  mode: 'send',
  peerName: 'Android Device',
  peerDeviceId: '',
  deviceId: getOrCreateDeviceId(),
  transferStartTime: 0,
  receiveFiles: [],
  receiveTotalSize: 0,
  receiveLogItems: [],
  connectedOnce: false,
  handlingConnectionLoss: false,
  closingSignaling: null,
  closingPeer: null,
  androidTransfer: null,
};

const ONBOARDING_KEY = 'flashdrop-onboarded';

function main(): void {
  if (!localStorage.getItem(ONBOARDING_KEY)) {
    showOnboarding();
  }

  generateQRCode();
  initAutoConnect();
  bindConnectView();
  bindModeTabs();
  bindSendPanel();
  bindReceivePrompt();
  bindDoneView();
  bindOnboarding();
}

function showOnboarding(): void {
  const view = document.getElementById('onboardingView');
  if (view) view.classList.remove('hidden');
}

function dismissOnboarding(): void {
  localStorage.setItem(ONBOARDING_KEY, '1');
  const view = document.getElementById('onboardingView');
  if (view) {
    view.style.opacity = '0';
    view.style.transition = 'opacity 0.3s ease';
    setTimeout(() => view.classList.add('hidden'), 300);
  }
}

function bindOnboarding(): void {
  const btn = document.getElementById('onboardingStart');
  if (btn) btn.addEventListener('click', dismissOnboarding);
}

async function generateQRCode(): Promise<void> {
  const canvas = el<HTMLCanvasElement>('qrCanvas');
  const urlLabel = el('qrUrl');
  const protocolLabel = el('qrProtocol');

  try {
    const info = await getConnectionInfo();
    await renderQRCode(canvas, info.deepLink);
    protocolLabel.textContent = 'flashdrop://';
    urlLabel.textContent = info.httpUrl;
  } catch {
    urlLabel.textContent = 'Could not generate QR code';
  }
}

function initAutoConnect(): void {
  const params = new URLSearchParams(location.search);
  const session = params.get('session');

  if (isServedFromAndroid()) {
    const host = location.host;
    el('autoConnectHint').textContent = `Auto-connecting to ${host}...`;
    connectTo(host, session ?? undefined);
  } else {
    startLocalSignaling();
  }
}

function isServedFromAndroid(): boolean {
  const host = location.hostname;
  return /^(192\.168\.|10\.|172\.(1[6-9]|2\d|3[01])\.)/.test(host);
}

function startLocalSignaling(readyHint = 'Waiting for Android to scan QR code...'): void {
  const host = location.host;
  const wsUrl = buildWsUrl(host);
  const signaling = new SignalingClient(wsUrl);
  state.signaling = signaling;

  signaling.onStateChange = (s) => {
    if (s === 'connected') {
      setConnectionBadge('connected', 'Server ready');
      el('autoConnectHint').textContent = readyHint;
    } else if (s === 'disconnected') {
      if (state.closingSignaling === signaling) return;
      if (state.connectedOnce) {
        handleConnectionLost();
      } else {
        setConnectionBadge('disconnected', 'Disconnected');
      }
    } else if (s === 'error') {
      if (state.closingSignaling === signaling) return;
      if (state.connectedOnce) {
        handleConnectionLost();
        return;
      }
      el('autoConnectHint').textContent = 'WebSocket not available. Enter IP manually to connect.';
    }
  };

  setupSignalingHandlers(signaling);
  signaling.connect().then(() => {
    signaling.send('hello', {
      deviceId: state.deviceId,
      name: getBrowserName(),
      role: 'web',
      version: 1,
    });
  }).catch(() => {});
}

function bindConnectView(): void {
  const ipInput = el<HTMLInputElement>('ipInput');
  const connectBtn = el<HTMLButtonElement>('connectBtn');

  connectBtn.addEventListener('click', () => {
    const value = ipInput.value.trim();
    if (value) connectTo(value);
  });

  ipInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') connectBtn.click();
  });
}

function bindModeTabs(): void {
  el('tabSend').addEventListener('click', () => {
    state.mode = 'send';
    switchMode('send');
  });

  el('tabReceive').addEventListener('click', () => {
    state.mode = 'receive';
    switchMode('receive');
    initReceiveMode();
  });
}

function bindSendPanel(): void {
  const dropZone = el('dropZone');
  const fileInput = el<HTMLInputElement>('fileInput');
  const sendBtn = el<HTMLButtonElement>('sendBtn');

  dropZone.addEventListener('click', () => fileInput.click());

  dropZone.addEventListener('dragover', (e) => {
    e.preventDefault();
    dropZone.classList.add('drag-over');
  });

  dropZone.addEventListener('dragleave', () => {
    dropZone.classList.remove('drag-over');
  });

  dropZone.addEventListener('drop', (e) => {
    e.preventDefault();
    dropZone.classList.remove('drag-over');
    if (e.dataTransfer?.files) {
      addFiles(Array.from(e.dataTransfer.files));
    }
  });

  fileInput.addEventListener('change', () => {
    if (fileInput.files) {
      addFiles(Array.from(fileInput.files));
      fileInput.value = '';
    }
  });

  sendBtn.addEventListener('click', () => startSending());
}

function bindReceivePrompt(): void {
  el('acceptBtn').addEventListener('click', () => acceptTransfer());
  el('rejectBtn').addEventListener('click', () => rejectTransfer());
}

function bindDoneView(): void {
  el('resetBtn').addEventListener('click', () => resetToMain());
}

function addFiles(newFiles: File[]): void {
  state.selectedFiles = [...state.selectedFiles, ...newFiles];
  renderFileQueue(state.selectedFiles, removeFile);
}

function removeFile(index: number): void {
  state.selectedFiles = state.selectedFiles.filter((_, i) => i !== index);
  renderFileQueue(state.selectedFiles, removeFile);
}

function initReceiveMode(): void {
  state.receiveLogItems = [];
  renderReceiveLog([]);
  setReceiveStatus('Ready to receive');

  if (!state.receiver) {
    state.receiver = new FileReceiver((event) => {
      handleReceiveEvent(event);
    });
  }
}

function handleReceiveEvent(event: { type: string; [key: string]: unknown }): void {
  if (event.type === 'file-begin') {
    const meta = event.meta as FileMeta;
    state.receiveLogItems = [
      ...state.receiveLogItems,
      { name: meta.name, size: meta.size, received: 0, status: 'receiving' },
    ];
    renderReceiveLog(state.receiveLogItems);
    setReceiveStatus(`Receiving ${meta.name}`);
  } else if (event.type === 'file-progress') {
    const meta = event.meta as FileMeta;
    const received = event.received as number;
    state.receiveLogItems = state.receiveLogItems.map((item) =>
      item.name === meta.name ? { ...item, received, status: 'receiving' as const } : item,
    );
    renderReceiveLog(state.receiveLogItems);

    const totalReceived = state.receiveLogItems.reduce((s, i) => s + i.received, 0);
    const totalSize = state.receiveLogItems.reduce((s, i) => s + i.size, 0);
    setReceiveStatus(`${formatBytesShort(totalReceived)} / ${formatBytesShort(totalSize)}`);
  } else if (event.type === 'file-complete') {
    const file = event.file as { meta: FileMeta; blob: Blob };
    state.receiveLogItems = state.receiveLogItems.map((item) =>
      item.name === file.meta.name ? { ...item, received: item.size, status: 'done' as const } : item,
    );
    renderReceiveLog(state.receiveLogItems);
    triggerDownload(file.blob, file.meta.name);
  } else if (event.type === 'transfer-complete') {
    const count = state.receiveLogItems.length;
    const totalSize = state.receiveLogItems.reduce((s, i) => s + i.size, 0);
    setReceiveStatus(`${count} file${count > 1 ? 's' : ''} received · ${formatBytesShort(totalSize)}`);
  }
}

function setupSignalingHandlers(signaling: SignalingClient): void {
  signaling.onBinary((data) => handleAndroidBinaryChunk(data));

  signaling.on('hello', (msg) => {
    state.peerName = (msg.name as string) || 'Android Device';
    state.peerDeviceId = (msg.deviceId as string) || '';
    el('peerName').textContent = state.peerName;
    el('peerMeta').textContent = 'Connected';
    el('txPeer').textContent = state.peerName;
    markConnected();
    showView('main');

    if ((msg.role as string) === 'android' && !state.peer) {
      startPeerNegotiation().catch(() => {
        setConnectionBadge('error', 'WebRTC failed');
      });
    }
  });

  signaling.on('offer', async (msg) => {
    await handleIncomingOffer(msg.sdp as string).catch(() => {});
  });

  signaling.on('answer', async (msg) => {
    if (state.peer) {
      await state.peer.acceptAnswer({ type: 'answer', sdp: msg.sdp as string });
    }
  });

  signaling.on('ice-candidate', async (msg) => {
    if (state.peer) {
      await state.peer.addIceCandidate({
        candidate: msg.candidate as string,
        sdpMid: msg.sdpMid as string | null,
        sdpMLineIndex: msg.sdpMLineIndex as number | null,
      });
    }
  });

  signaling.on('transfer-request', (msg) => {
    const files = normalizeIncomingFiles(msg.files);
    const totalSize = typeof msg.totalSize === 'number'
      ? msg.totalSize
      : files.reduce((sum, file) => sum + file.size, 0);
    state.receiveFiles = files;
    state.receiveTotalSize = totalSize;
    state.androidTransfer = typeof msg.sessionId === 'string'
      ? {
          sessionId: msg.sessionId,
          files,
          receivedByFileId: new Map(),
          completedFileIds: new Set(),
          pendingChunk: null,
        }
      : null;

    if (state.mode === 'receive') {
      autoAcceptTransfer();
    } else {
      showReceivePrompt(state.peerName, files, totalSize);
    }
  });

  signaling.on('resume-query', (msg) => {
    const sessionId = (msg.sessionId as string) || state.androidTransfer?.sessionId || '';
    const fileIds = Array.isArray(msg.files) ? msg.files as string[] : [];
    signaling.send('resume-state', {
      sessionId,
      files: fileIds.map((fileId) => ({
        fileId,
        receivedBytes: state.androidTransfer?.receivedByFileId.get(fileId) ?? 0,
      })),
    });
  });

  signaling.on('file-start', (msg) => {
    const transfer = state.androidTransfer;
    if (!transfer || !state.receiver) return;

    const fileId = msg.fileId as string;
    const file = transfer.files.find((item) => item.fileId === fileId);
    if (!file) return;

    transfer.receivedByFileId.set(fileId, Number(msg.offset) || 0);
    state.receiver.handleMessage(JSON.stringify({
      type: 'file-begin',
      name: file.name,
      size: file.size,
      mime: file.mime,
    }));
  });

  signaling.on('file-chunk-meta', (msg) => {
    if (!state.androidTransfer) return;
    state.androidTransfer.pendingChunk = {
      fileId: msg.fileId as string,
      offset: Number(msg.offset) || 0,
      size: Number(msg.size) || 0,
    };
  });

  signaling.on('file-complete', (msg) => {
    const transfer = state.androidTransfer;
    if (!transfer || !state.receiver) return;

    const fileId = msg.fileId as string;
    const size = Number(msg.size) || transfer.receivedByFileId.get(fileId) || 0;
    transfer.receivedByFileId.set(fileId, size);
    transfer.completedFileIds.add(fileId);
    state.signaling?.send('file-progress', {
      sessionId: transfer.sessionId,
      fileId,
      receivedBytes: size,
    });
    state.receiver.handleMessage(JSON.stringify({ type: 'file-end' }));

    if (transfer.completedFileIds.size >= transfer.files.length) {
      state.receiver.handleMessage(JSON.stringify({ type: 'transfer-complete' }));
      state.androidTransfer = null;
    }
  });

  signaling.on('transfer-accept', async (msg) => {
    if ((msg.accept as boolean) && state.selectedFiles.length > 0) {
      await doSendFiles();
    }
  });
}

function normalizeIncomingFiles(rawFiles: unknown): AndroidFileMeta[] {
  if (!Array.isArray(rawFiles)) return [];
  return rawFiles.map((raw, index) => {
    const file = raw as Record<string, unknown>;
    const name = String(file.name ?? `file-${index + 1}`);
    return {
      fileId: String(file.fileId ?? name),
      name,
      size: Number(file.size) || 0,
      mime: String(file.mime ?? file.mimeType ?? 'application/octet-stream'),
    };
  });
}

function handleAndroidBinaryChunk(data: ArrayBuffer): void {
  const transfer = state.androidTransfer;
  if (!transfer || !transfer.pendingChunk || !state.receiver) return;

  const chunk = transfer.pendingChunk;
  state.receiver.handleMessage(data);

  const receivedBytes = chunk.offset + data.byteLength;
  transfer.receivedByFileId.set(chunk.fileId, receivedBytes);
  state.signaling?.send('file-progress', {
    sessionId: transfer.sessionId,
    fileId: chunk.fileId,
    receivedBytes,
  });
  transfer.pendingChunk = null;
}

async function connectTo(host: string, session?: string): Promise<void> {
  closeSignalingQuietly(state.signaling);

  const cleanHost = host.replace(/^https?:\/\//, '');
  const wsUrl = buildWsUrl(cleanHost, undefined, session ?? getSessionId());

  setConnectionBadge('connecting', 'Connecting...');

  const signaling = new SignalingClient(wsUrl);
  state.signaling = signaling;

  signaling.onStateChange = (s) => {
    if (s === 'connected') {
      setConnectionBadge('connected', 'Connected');
    } else if (s === 'disconnected') {
      if (state.closingSignaling === signaling) return;
      setConnectionBadge('disconnected', 'Disconnected');
      handleConnectionLost();
    } else if (s === 'error') {
      if (state.closingSignaling === signaling) return;
      setConnectionBadge('error', 'Error');
      handleConnectionLost();
    }
  };

  setupSignalingHandlers(signaling);

  try {
    await signaling.connect();

    signaling.send('hello', {
      deviceId: state.deviceId,
      name: getBrowserName(),
      role: 'web',
      version: 1,
      ...(session ? { session } : {}),
    });

    markConnected();
    showView('main');
  } catch {
    setConnectionBadge('error', 'Connection failed');
    el('autoConnectHint').textContent = 'Could not connect. Check the IP and try again.';
  }
}

async function handleIncomingOffer(sdp: string): Promise<void> {
  const peer = createPeer(false);
  state.peer = peer;

  const answer = await peer.acceptOffer({ type: 'offer', sdp });
  state.signaling?.send('answer', { sdp: answer.sdp });
}

async function startPeerNegotiation(): Promise<void> {
  const peer = createPeer(true);
  state.peer = peer;
  const offer = await peer.createOffer();
  state.signaling?.send('offer', { sdp: offer.sdp });
}

function createPeer(isInitiator: boolean): FlashDropPeer {
  let peer: FlashDropPeer;
  let peerConnectedOnce = false;
  peer = new FlashDropPeer(isInitiator, {
    onStateChange: (s) => {
      if (s === 'connected') {
        peerConnectedOnce = true;
        setConnectionBadge('connected', 'P2P Connected');
      } else if ((s === 'disconnected' || s === 'failed') && peerConnectedOnce) {
        if (state.closingPeer === peer) return;
        setConnectionBadge('disconnected', 'Disconnected');
        handleConnectionLost();
      }
    },
    onMessage: (data) => {
      state.receiver?.handleMessage(data);
    },
    onIceCandidate: (candidate) => {
      state.signaling?.send('ice-candidate', candidate);
    },
    onBufferedAmountLow: () => {},
  });
  return peer;
}

async function startSending(): Promise<void> {
  if (state.selectedFiles.length === 0) return;
  if (!state.signaling?.isConnected) return;

  const peer = createPeer(true);
  state.peer = peer;

  const offer = await peer.createOffer();
  state.signaling.send('offer', { sdp: offer.sdp });

  state.signaling.send('transfer-request', {
    files: state.selectedFiles.map((f) => ({
      name: f.name,
      size: f.size,
      mime: f.type || 'application/octet-stream',
    })),
    totalSize: state.selectedFiles.reduce((s, f) => s + f.size, 0),
  });
}

async function doSendFiles(): Promise<void> {
  showView('transfer');
  el('txDirection').textContent = 'Sending';
  el('txPeer').textContent = state.peerName;

  const txArc = document.getElementById('txArc');
  if (txArc) txArc.setAttribute('stroke', 'var(--signal)');

  const files = [...state.selectedFiles];
  const fileStatuses = files.map((f) => ({ name: f.name, status: 'pending' as const }));
  renderTransferFileList(fileStatuses);
  updateTransferProgress(0, 'Waiting...', 'Preparing...', '');

  state.transferStartTime = performance.now();

  const updateProgress = (progress: TransferProgress) => {
    const pct = progress.totalSent / progress.totalSize;

    const statuses = files.map((f, i) => ({
      name: f.name,
      status: i < progress.fileIndex ? 'done' as const
        : i === progress.fileIndex ? 'sending' as const
        : 'pending' as const,
    }));
    renderTransferFileList(statuses);

    updateTransferProgress(
      pct,
      formatRate(progress.rate),
      progress.fileName,
      `${formatBytes(progress.totalSent)} / ${formatBytes(progress.totalSize)}`,
    );
  };

  const p2pReady = state.peer ? await waitForPeerOpen(state.peer, 1500) : false;
  if (p2pReady && state.peer) {
    await sendFiles(state.peer, files, updateProgress);
  } else {
    await sendFilesViaSignaling(
      (type, payload = {}) => state.signaling?.send(type, payload),
      files,
      updateProgress,
    );
  }

  const elapsed = ((performance.now() - state.transferStartTime) / 1000).toFixed(1);
  const totalSize = files.reduce((s, f) => s + f.size, 0);
  showDone(`${files.length} file${files.length > 1 ? 's' : ''} · ${formatBytes(totalSize)} · ${elapsed}s`);
}

function autoAcceptTransfer(): void {
  sendTransferAccept(true);
  startReceiving();
}

function acceptTransfer(): void {
  hideReceivePrompt();
  sendTransferAccept(true);
  startReceiving();
}

function startReceiving(): void {
  showView('transfer');
  el('txDirection').textContent = 'Receiving';
  el('txPeer').textContent = state.peerName;

  const txArc = document.getElementById('txArc');
  if (txArc) txArc.setAttribute('stroke', 'var(--brand)');

  const fileStatuses = state.receiveFiles.map((f) => ({ name: f.name, status: 'pending' as const }));
  renderTransferFileList(fileStatuses);
  updateTransferProgress(0, 'Waiting...', 'Preparing...', '');

  const transferStartTime = performance.now();
  const completedFiles: string[] = [];
  let currentFileIndex = -1;

  state.receiver = new FileReceiver((event) => {
    if (event.type === 'file-begin') {
      currentFileIndex++;
      const statuses = state.receiveFiles.map((f, i) => ({
        name: f.name,
        status: i < currentFileIndex ? 'done' as const
          : i === currentFileIndex ? 'sending' as const
          : 'pending' as const,
      }));
      renderTransferFileList(statuses);
    } else if (event.type === 'file-progress') {
      const prevDone = state.receiveFiles.slice(0, currentFileIndex).reduce((s, f) => s + f.size, 0);
      const totalReceived = prevDone + (event.received as number);

      const pct = state.receiveTotalSize > 0 ? totalReceived / state.receiveTotalSize : 0;
      const elapsed = (performance.now() - transferStartTime) / 1000;
      const rate = elapsed > 0 ? totalReceived / elapsed : 0;

      updateTransferProgress(
        pct,
        formatRate(rate),
        (event.meta as FileMeta).name,
        `${formatBytes(totalReceived)} / ${formatBytes(state.receiveTotalSize)}`,
      );
    } else if (event.type === 'file-complete') {
      const file = event.file as { meta: FileMeta; blob: Blob };
      completedFiles.push(file.meta.name);
      triggerDownload(file.blob, file.meta.name);

      const statuses = state.receiveFiles.map((f, i) => ({
        name: f.name,
        status: i <= currentFileIndex ? 'done' as const : 'pending' as const,
      }));
      renderTransferFileList(statuses);
    } else if (event.type === 'transfer-complete') {
      const files = event.files as Array<{ meta: FileMeta; blob: Blob }>;
      const elapsed = ((performance.now() - transferStartTime) / 1000).toFixed(1);

      if (txArc) txArc.setAttribute('stroke', 'var(--signal)');
      updateTransferProgress(1, 'Complete', '', '');

      showDone(`${files.length} file${files.length > 1 ? 's' : ''} received · ${formatBytes(state.receiveTotalSize)} · ${elapsed}s`);
    }
  });

  if (state.peer) {
    state.peer.onMessage = (data) => {
      state.receiver?.handleMessage(data);
    };
  }
}

function rejectTransfer(): void {
  hideReceivePrompt();
  sendTransferAccept(false);
}

function sendTransferAccept(accepted: boolean): void {
  state.signaling?.send('transfer-accept', {
    accept: accepted,
    accepted,
    sessionId: state.androidTransfer?.sessionId ?? '',
  });
}

function resetToMain(): void {
  state.selectedFiles = [];
  closePeerQuietly(state.peer);
  state.peer = null;
  state.receiver?.reset();
  state.receiver = null;
  state.androidTransfer = null;
  state.receiveLogItems = [];

  renderFileQueue([], removeFile);
  renderReceiveLog([]);
  showView('main');

  const arc = document.getElementById('txArc');
  if (arc) {
    arc.setAttribute('stroke-dashoffset', '553');
    arc.setAttribute('stroke', 'var(--signal)');
  }
  el('txPct').textContent = '0%';
  el('txRate').innerHTML = '&mdash;';
  el('txCurrent').textContent = 'Preparing...';
  el('txStats').textContent = '';
}

function markConnected(): void {
  state.connectedOnce = true;
  state.handlingConnectionLoss = false;
}

function handleConnectionLost(): void {
  if (!state.connectedOnce || state.handlingConnectionLoss) return;

  state.handlingConnectionLoss = true;
  state.connectedOnce = false;

  const signaling = state.signaling;
  const peer = state.peer;
  closeSignalingQuietly(signaling);
  closePeerQuietly(peer);

  state.signaling = null;
  state.peer = null;
  state.receiver?.reset();
  state.receiver = null;
  state.receiveFiles = [];
  state.receiveTotalSize = 0;
  state.receiveLogItems = [];
  state.selectedFiles = [];

  hideReceivePrompt();
  renderFileQueue([], removeFile);
  renderReceiveLog([]);
  resetTransferView();
  setConnectionBadge('disconnected', 'Disconnected');
  el('peerMeta').textContent = 'Disconnected';
  el('autoConnectHint').textContent = 'Connection lost. Please scan the QR code again.';
  showView('connect');

  startLocalSignaling('Connection lost. Please scan the QR code again.');
}

function closeSignalingQuietly(signaling: SignalingClient | null): void {
  if (!signaling) return;

  state.closingSignaling = signaling;
  signaling.close();
  window.setTimeout(() => {
    if (state.closingSignaling === signaling) {
      state.closingSignaling = null;
    }
  }, 1000);
}

function closePeerQuietly(peer: FlashDropPeer | null): void {
  if (!peer) return;

  state.closingPeer = peer;
  peer.close();
  window.setTimeout(() => {
    if (state.closingPeer === peer) {
      state.closingPeer = null;
    }
  }, 1000);
}

function resetTransferView(): void {
  const arc = document.getElementById('txArc');
  if (arc) {
    arc.setAttribute('stroke-dashoffset', '553');
    arc.setAttribute('stroke', 'var(--signal)');
  }
  el('txPct').textContent = '0%';
  el('txRate').innerHTML = '&mdash;';
  el('txCurrent').textContent = 'Preparing...';
  el('txStats').textContent = '';
  renderTransferFileList([]);
}

function waitForPeerOpen(peer: FlashDropPeer, timeoutMs = 10000): Promise<boolean> {
  return new Promise((resolve) => {
    if (peer.isOpen) {
      resolve(true);
      return;
    }
    const interval = setInterval(() => {
      if (peer.isOpen) {
        clearInterval(interval);
        resolve(true);
      }
    }, 50);

    setTimeout(() => {
      clearInterval(interval);
      resolve(peer.isOpen);
    }, timeoutMs);
  });
}

function getOrCreateDeviceId(): string {
  const key = 'flashdrop-device-id';
  let id = localStorage.getItem(key);
  if (!id) {
    id = 'web-' + crypto.randomUUID().slice(0, 12);
    localStorage.setItem(key, id);
  }
  return id;
}

function getBrowserName(): string {
  const ua = navigator.userAgent;
  if (ua.includes('Firefox')) return 'Firefox Browser';
  if (ua.includes('Edg/')) return 'Edge Browser';
  if (ua.includes('Safari') && !ua.includes('Chrome')) return 'Safari Browser';
  if (ua.includes('Chrome')) return 'Chrome Browser';
  return 'Web Browser';
}

document.addEventListener('DOMContentLoaded', main);
