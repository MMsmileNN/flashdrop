import { spawn } from 'node:child_process';

const port = '18083';
const server = spawn(process.execPath, ['dev-server.mjs'], {
  cwd: import.meta.dirname,
  env: { ...process.env, PORT: port, FD_DISABLE_DISCOVERY: '1' },
  stdio: ['ignore', 'pipe', 'pipe'],
});

let serverOutput = '';
server.stdout.on('data', (data) => {
  serverOutput += data.toString();
});
server.stderr.on('data', (data) => {
  serverOutput += data.toString();
});

try {
  await waitForServer();

  const res = await fetch(`http://localhost:${port}/api/device`);
  const device = await res.json();

  if (device.serviceType !== '_flashdrop._tcp.') {
    throw new Error(`Expected FlashDrop NSD service type, got ${device.serviceType}`);
  }
  if (device.platform !== 'WEB') {
    throw new Error(`Expected WEB platform, got ${device.platform}`);
  }
  if (!device.wsUrl?.endsWith(`:${port}/ws`)) {
    throw new Error(`Expected WebSocket URL on ${port}, got ${device.wsUrl}`);
  }

  console.log('discovery-test passed');
} finally {
  server.kill();
}

async function waitForServer() {
  const start = Date.now();
  while (!serverOutput.includes('FlashDrop Dev Server')) {
    if (Date.now() - start > 5000) {
      throw new Error(`Dev server did not start:\n${serverOutput}`);
    }
    await new Promise((resolve) => setTimeout(resolve, 50));
  }
}
