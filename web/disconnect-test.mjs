import { spawn } from 'node:child_process';
import { chromium } from 'playwright';

const server = spawn(process.execPath, ['dev-server.mjs'], {
  cwd: import.meta.dirname,
  env: { ...process.env, PORT: '18080' },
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

  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 430, height: 932 } });

  await ctx.addInitScript(() => {
    const NativeWebSocket = window.WebSocket;
    window.__flashdropSockets = [];

    window.WebSocket = class FlashDropTestWebSocket extends NativeWebSocket {
      constructor(url, protocols) {
        super(url, protocols);
        window.__flashdropSockets.push(this);
      }
    };
  });

  const page = await ctx.newPage();
  await page.goto('http://localhost:18080');

  const peerPage = await ctx.newPage();
  await peerPage.goto('http://localhost:18080');

  await page.waitForFunction(() => document.getElementById('mainView')?.classList.contains('active'));

  await page.evaluate(() => {
    window.__flashdropSockets[0]?.close();
  });

  await page.waitForFunction(() => document.getElementById('connectView')?.classList.contains('active'), null, {
    timeout: 3000,
  });

  const hint = await page.locator('#autoConnectHint').textContent();
  if (!hint?.includes('Connection lost')) {
    throw new Error(`Expected connection lost hint, got: ${hint}`);
  }

  await browser.close();
  console.log('disconnect-test passed');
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
