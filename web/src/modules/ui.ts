export type ViewName = 'connect' | 'main' | 'transfer' | 'done';
export type ModeName = 'send' | 'receive';

const VIEW_MAP: Record<ViewName, string> = {
  connect: 'connectView',
  main: 'mainView',
  transfer: 'transferView',
  done: 'doneView',
};

export function showView(name: ViewName): void {
  for (const [, id] of Object.entries(VIEW_MAP)) {
    const e = document.getElementById(id);
    if (e) e.classList.remove('active');
  }
  const target = document.getElementById(VIEW_MAP[name]);
  if (target) target.classList.add('active');
}

export function switchMode(mode: ModeName): void {
  document.querySelectorAll('.mode-tab').forEach((tab) => {
    tab.classList.toggle('active', (tab as HTMLElement).dataset.mode === mode);
  });
  document.querySelectorAll('.mode-panel').forEach((panel) => {
    panel.classList.toggle('active', panel.id === (mode === 'send' ? 'sendPanel' : 'receivePanel'));
  });
}

export function setConnectionBadge(state: 'connecting' | 'connected' | 'disconnected' | 'error', label: string): void {
  const badge = document.getElementById('connBadge');
  if (!badge) return;
  badge.dataset.state = state === 'disconnected' ? '' : state;
  const labelEl = badge.querySelector('.conn-label');
  if (labelEl) labelEl.textContent = label;
}

export function el<T extends HTMLElement>(id: string): T {
  return document.getElementById(id) as T;
}

export function renderFileQueue(files: File[], onRemove: (index: number) => void): void {
  const queue = el<HTMLUListElement>('fileQueue');
  queue.innerHTML = '';

  files.forEach((file, i) => {
    const li = document.createElement('li');
    li.className = 'fq-item';

    const ext = file.name.split('.').pop()?.slice(0, 4) ?? '?';
    li.innerHTML = `
      <div class="fq-icon">${escapeHtml(ext)}</div>
      <div class="fq-name">${escapeHtml(file.name)}</div>
      <div class="fq-size">${formatBytesShort(file.size)}</div>
    `;

    const removeBtn = document.createElement('button');
    removeBtn.className = 'fq-remove';
    removeBtn.textContent = '×';
    removeBtn.addEventListener('click', () => onRemove(i));
    li.appendChild(removeBtn);

    queue.appendChild(li);
  });

  updateSendSummary(files);
}

export function updateSendSummary(files: File[]): void {
  const summary = el('sendSummary');
  const btn = el<HTMLButtonElement>('sendBtn');

  if (files.length === 0) {
    summary.textContent = 'No files selected';
    btn.disabled = true;
  } else {
    const total = files.reduce((s, f) => s + f.size, 0);
    summary.textContent = `${files.length} file${files.length > 1 ? 's' : ''} · ${formatBytesShort(total)}`;
    btn.disabled = false;
  }
}

export function showReceivePrompt(
  fromName: string,
  files: Array<{ name: string; size: number; mime: string }>,
  totalSize: number,
): void {
  el('receiveFrom').textContent = `From: ${fromName}`;

  const list = el<HTMLUListElement>('receiveFileList');
  list.innerHTML = '';
  for (const f of files) {
    const li = document.createElement('li');
    li.innerHTML = `<span>${escapeHtml(f.name)}</span><span class="rf-size">${formatBytesShort(f.size)}</span>`;
    list.appendChild(li);
  }

  el('receiveTotal').textContent = `Total: ${formatBytesShort(totalSize)} · ${files.length} file${files.length > 1 ? 's' : ''}`;
  el('receivePrompt').classList.remove('hidden');
}

export function hideReceivePrompt(): void {
  el('receivePrompt').classList.add('hidden');
}

export function updateTransferProgress(pct: number, rate: string, currentFile: string, stats: string): void {
  el('txPct').textContent = `${Math.round(pct * 100)}%`;
  el('txRate').textContent = rate;
  el('txCurrent').textContent = currentFile;
  el('txStats').textContent = stats;

  const arc = document.getElementById('txArc');
  if (arc) {
    const circumference = 553;
    arc.setAttribute('stroke-dashoffset', String(circumference * (1 - pct)));
  }
}

export function renderTransferFileList(
  files: Array<{ name: string; status: 'pending' | 'sending' | 'done' }>,
): void {
  const list = el<HTMLUListElement>('txFileList');
  list.innerHTML = '';

  for (const f of files) {
    const li = document.createElement('li');
    li.className = 'tx-file';

    const statusLabels: Record<string, string> = {
      pending: 'Waiting',
      sending: 'Sending...',
      done: 'Done',
    };

    li.innerHTML = `
      <span class="tx-file-name">${escapeHtml(f.name)}</span>
      <span class="tx-file-status" data-s="${f.status}">${statusLabels[f.status]}</span>
    `;
    list.appendChild(li);
  }
}

export interface ReceiveLogItem {
  name: string;
  size: number;
  received: number;
  status: 'receiving' | 'done';
}

export function renderReceiveLog(items: ReceiveLogItem[]): void {
  const log = el<HTMLUListElement>('receiveLog');
  log.innerHTML = '';

  for (const item of items) {
    const li = document.createElement('li');
    li.className = 'rl-item';

    const ext = item.name.split('.').pop()?.slice(0, 4) ?? '?';
    const pct = item.size > 0 ? Math.round((item.received / item.size) * 100) : 0;

    li.innerHTML = `
      <div class="rl-icon" data-s="${item.status}">${escapeHtml(ext)}</div>
      <div class="rl-info">
        <div class="rl-name">${escapeHtml(item.name)}</div>
        <div class="rl-meta">${formatBytesShort(item.received)} / ${formatBytesShort(item.size)}</div>
      </div>
      ${item.status === 'receiving' ? `
        <div class="rl-progress">
          <div class="rl-progress-bar" style="width: ${pct}%"></div>
        </div>
      ` : ''}
      <span class="rl-status" data-s="${item.status}">${item.status === 'done' ? 'Saved' : `${pct}%`}</span>
    `;
    log.appendChild(li);
  }
}

export function setReceiveStatus(text: string): void {
  const status = el('receiveStatus');
  if (status) status.lastChild!.textContent = ' ' + text;
}

export function showDone(stats: string): void {
  el('doneStats').textContent = stats;
  showView('done');
}

export function formatBytesShort(bytes: number): string {
  if (bytes === 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  const value = bytes / 1024 ** i;
  return `${value < 10 ? value.toFixed(1) : Math.round(value)} ${units[i]}`;
}

function escapeHtml(s: string): string {
  const div = document.createElement('div');
  div.textContent = s;
  return div.innerHTML;
}
