import QRCode from 'qrcode';

export async function renderQRCode(canvas: HTMLCanvasElement, url: string): Promise<void> {
  await QRCode.toCanvas(canvas, url, {
    width: 220,
    margin: 2,
    color: {
      dark: '#F2F4FA',
      light: '#11131C',
    },
    errorCorrectionLevel: 'M',
  });
}

export interface ConnectionInfo {
  deepLink: string;
  httpUrl: string;
  wsUrl: string;
  lanIp: string;
  port: number;
  session: string;
}

export async function getConnectionInfo(): Promise<ConnectionInfo> {
  const lanIp = await detectLanIp();
  const port = getServerPort();
  const session = getSessionId();
  const httpUrl = buildHttpUrl(lanIp, port, session);
  const wsUrl = buildWsUrl(lanIp, port, session);

  return {
    deepLink: `flashdrop://connect?host=${encodeURIComponent(lanIp)}&port=${port}&ws=${encodeURIComponent(wsUrl)}`,
    httpUrl,
    wsUrl,
    lanIp,
    port,
    session,
  };
}

export function getSessionId(): string {
  const key = 'flashdrop-web-session';
  let session = localStorage.getItem(key);
  if (!session) {
    session = crypto.randomUUID().replace(/-/g, '').slice(0, 24);
    localStorage.setItem(key, session);
  }
  return session;
}

export function buildWsUrl(host: string, port = getServerPort(), session = getSessionId()): string {
  const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
  const hostWithPort = withPort(host, port);
  return `${protocol}//${hostWithPort}/ws?session=${encodeURIComponent(session)}`;
}

function buildHttpUrl(host: string, port: number, session: string): string {
  const protocol = location.protocol === 'https:' ? 'https:' : 'http:';
  const hostWithPort = withPort(host, port);
  return `${protocol}//${hostWithPort}/?session=${encodeURIComponent(session)}`;
}

function withPort(host: string, port: number): string {
  if (host.includes(':')) return host;
  if ((location.protocol === 'https:' && port === 443) || (location.protocol === 'http:' && port === 80)) {
    return host;
  }
  return `${host}:${port}`;
}

async function detectLanIp(): Promise<string> {
  if (isLanIp(location.hostname)) {
    return location.hostname;
  }

  try {
    const res = await fetch('/api/network');
    if (res.ok) {
      const data = await res.json();
      if (data.primary && data.primary !== 'localhost') {
        return data.primary;
      }
    }
  } catch {
    // /api/network not available
  }

  return location.hostname;
}

function getServerPort(): number {
  const port = location.port;
  if (port) return parseInt(port, 10);
  return location.protocol === 'https:' ? 443 : 80;
}

function isLanIp(host: string): boolean {
  return /^(192\.168\.|10\.|172\.(1[6-9]|2\d|3[01])\.)/.test(host);
}
