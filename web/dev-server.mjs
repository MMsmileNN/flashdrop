import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { WebSocketServer } from 'ws';
import { createDeviceInfo, startDiscoveryAdvertisement } from './discovery-advertiser.mjs';

const PORT = Number(process.env.PORT || 18081);
const DIST = path.join(import.meta.dirname, 'dist');

const MIME_TYPES = {
  '.html': 'text/html',
  '.js': 'application/javascript',
  '.css': 'text/css',
  '.json': 'application/json',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.ico': 'image/x-icon',
};

function getLanIps() {
  const interfaces = os.networkInterfaces();
  const ips = [];
  for (const [name, addrs] of Object.entries(interfaces)) {
    if (!addrs) continue;
    for (const addr of addrs) {
      if (addr.family === 'IPv4' && !addr.internal) {
        ips.push({ name, ip: addr.address });
      }
    }
  }
  return ips;
}

function getDeviceName() {
  return `Web-${os.hostname().split('.')[0] || 'Browser'}`;
}

function getPrimaryHost() {
  return getLanIps()[0]?.ip || 'localhost';
}

const server = http.createServer((req, res) => {
  res.setHeader('Access-Control-Allow-Origin', '*');

  if (req.url === '/api/device') {
    const host = getPrimaryHost();
    const deviceInfo = createDeviceInfo({
      port: PORT,
      lanIp: host,
      hostName: getDeviceName(),
    });
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify(deviceInfo));
    return;
  }

  if (req.url === '/api/network') {
    const ips = getLanIps();
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({
      port: PORT,
      ips,
      primary: ips[0]?.ip || 'localhost',
    }));
    return;
  }

  let filePath = path.join(DIST, req.url === '/' ? 'index.html' : req.url);
  if (!fs.existsSync(filePath)) {
    filePath = path.join(DIST, 'index.html');
  }

  const ext = path.extname(filePath);
  const contentType = MIME_TYPES[ext] || 'application/octet-stream';

  try {
    const content = fs.readFileSync(filePath);
    res.writeHead(200, { 'Content-Type': contentType });
    res.end(content);
  } catch {
    res.writeHead(404);
    res.end('Not found');
  }
});

const wss = new WebSocketServer({ server, path: '/ws' });
const clients = new Set();

wss.on('connection', (ws) => {
  clients.add(ws);
  console.log(`[WS] Client connected (total: ${clients.size})`);

  ws.on('message', (data) => {
    const msg = data.toString();
    console.log(`[WS] Relay:`, msg.slice(0, 120));

    for (const client of clients) {
      if (client !== ws && client.readyState === 1) {
        client.send(msg);
      }
    }
  });

  ws.on('close', () => {
    clients.delete(ws);
    console.log(`[WS] Client disconnected (total: ${clients.size})`);
  });
});

server.listen(PORT, '0.0.0.0', () => {
  const ips = getLanIps();
  const lanIp = ips[0]?.ip || 'localhost';
  const deviceInfo = createDeviceInfo({
    port: PORT,
    lanIp,
    hostName: getDeviceName(),
  });
  const discoveryProcess = startDiscoveryAdvertisement(deviceInfo);

  if (discoveryProcess) {
    const stopDiscovery = () => {
      discoveryProcess.kill();
      process.exit(0);
    };
    process.once('SIGINT', stopDiscovery);
    process.once('SIGTERM', stopDiscovery);
  }

  console.log(`\n  FlashDrop Dev Server`);
  console.log(`  Local:   http://localhost:${PORT}/`);
  console.log(`  LAN:     http://${lanIp}:${PORT}/`);
  console.log(`  WS:      ws://${lanIp}:${PORT}/ws`);
  console.log(`  NSD:     ${deviceInfo.serviceName} (${deviceInfo.serviceType})`);
  console.log(`\n  Android App connects to: flashdrop://connect?host=${lanIp}&port=${PORT}`);
  console.log(`  Open in browser to see QR code.\n`);
});
