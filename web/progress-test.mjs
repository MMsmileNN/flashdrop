import { chromium } from 'playwright';

const browser = await chromium.launch();
const ctx = await browser.newContext({ viewport: { width: 430, height: 932 } });
const port = process.env.PORT || '18081';

const page = await ctx.newPage();
await page.goto(`http://localhost:${port}`);
await page.waitForTimeout(1500);

// Trigger second client to get hello
const page2 = await ctx.newPage();
await page2.goto(`http://localhost:${port}`);
await page2.waitForTimeout(1500);

// Go back to page1 — should be on main view now
await page.bringToFront();
await page.waitForTimeout(500);

// Simulate transfer view by directly manipulating DOM
await page.evaluate(() => {
  // Show transfer view
  document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
  document.getElementById('transferView').classList.add('active');

  // Set sending state
  document.getElementById('txDirection').textContent = 'Sending';
  document.getElementById('txPeer').textContent = 'Pixel 8 Pro';
  document.getElementById('txPct').textContent = '47%';
  document.getElementById('txRate').textContent = '12.3 MB/s';
  document.getElementById('txCurrent').textContent = 'vacation-photo-03.jpg';
  document.getElementById('txStats').textContent = '23.5 MB / 50.1 MB';

  // Set ring progress
  const arc = document.getElementById('txArc');
  arc.setAttribute('stroke-dashoffset', String(553 * (1 - 0.47)));

  // Add file list
  const list = document.getElementById('txFileList');
  list.innerHTML = `
    <li class="tx-file">
      <span class="tx-file-name">vacation-photo-01.jpg</span>
      <span class="tx-file-status" data-s="done">Done</span>
    </li>
    <li class="tx-file">
      <span class="tx-file-name">vacation-photo-02.jpg</span>
      <span class="tx-file-status" data-s="done">Done</span>
    </li>
    <li class="tx-file">
      <span class="tx-file-name">vacation-photo-03.jpg</span>
      <span class="tx-file-status" data-s="sending">Sending...</span>
    </li>
    <li class="tx-file">
      <span class="tx-file-name">document.pdf</span>
      <span class="tx-file-status" data-s="pending">Waiting</span>
    </li>
  `;
});

await page.waitForTimeout(300);
await page.screenshot({ path: '/tmp/flashdrop-sending.png' });

// Now show receiving state
await page.evaluate(() => {
  document.getElementById('txDirection').textContent = 'Receiving';
  document.getElementById('txPct').textContent = '72%';
  document.getElementById('txRate').textContent = '8.6 MB/s';
  document.getElementById('txCurrent').textContent = 'report-2026.pdf';
  document.getElementById('txStats').textContent = '36.1 MB / 50.1 MB';

  const arc = document.getElementById('txArc');
  arc.setAttribute('stroke-dashoffset', String(553 * (1 - 0.72)));
  arc.setAttribute('stroke', 'var(--brand)');

  const list = document.getElementById('txFileList');
  list.innerHTML = `
    <li class="tx-file">
      <span class="tx-file-name">screenshot.png</span>
      <span class="tx-file-status" data-s="done">Done</span>
    </li>
    <li class="tx-file">
      <span class="tx-file-name">report-2026.pdf</span>
      <span class="tx-file-status" data-s="sending">Sending...</span>
    </li>
    <li class="tx-file">
      <span class="tx-file-name">notes.txt</span>
      <span class="tx-file-status" data-s="pending">Waiting</span>
    </li>
  `;
});

await page.waitForTimeout(300);
await page.screenshot({ path: '/tmp/flashdrop-receiving.png' });

await browser.close();
console.log('Done');
