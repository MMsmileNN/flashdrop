import { spawn } from 'node:child_process';
import { chromium } from 'playwright';

const port = '18082';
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

  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 430, height: 932 } });
  await page.goto(`http://localhost:${port}`);

  const metrics = await page.evaluate(() => {
    const needleEl = document.querySelector('.radar-needle');
    const sweepEl = document.querySelector('.radar-sweep');
    const sweepAnimation = getComputedStyle(sweepEl).animationName;
    const sweepKeyframe = [...document.styleSheets]
      .flatMap((sheet) => {
        try {
          return [...sheet.cssRules];
        } catch {
          return [];
        }
      })
      .find((rule) => rule.type === CSSRule.KEYFRAMES_RULE && rule.name === sweepAnimation);
    const sweepStartFrame = [...sweepKeyframe.cssRules]
      .find((rule) => rule.keyText === '0%' || rule.keyText === 'from');

    needleEl.style.animation = 'none';
    needleEl.style.transform = 'translateX(-50%) rotate(0deg)';
    sweepEl.style.animation = 'none';
    sweepEl.style.transform = sweepStartFrame.style.transform;

    const ring = document.querySelector('.radar-ring').getBoundingClientRect();
    const needle = needleEl.getBoundingClientRect();
    const sweep = sweepEl.getBoundingClientRect();
    const ringCenterX = ring.left + ring.width / 2;
    const ringCenterY = ring.top + ring.height / 2;
    const needleCenterX = needle.left + needle.width / 2;
    const sweepCenterX = sweep.left + sweep.width / 2;
    const sweepCenterY = sweep.top + sweep.height / 2;

    return {
      needleDelta: Math.max(
        Math.abs(ringCenterX - needleCenterX),
        Math.abs(ringCenterY - needle.bottom),
      ),
      sweepDelta: Math.max(
        Math.abs(ringCenterX - sweepCenterX),
        Math.abs(ringCenterY - sweepCenterY),
      ),
    };
  });

  if (metrics.needleDelta > 0.25) {
    throw new Error(`Radar needle is off center by ${metrics.needleDelta}px`);
  }
  if (metrics.sweepDelta > 0.25) {
    throw new Error(`Radar sweep is off center by ${metrics.sweepDelta}px`);
  }

  await browser.close();
  console.log('radar-visual-test passed');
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
