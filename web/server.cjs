const http = require('http');
const crypto = require('crypto');
const os = require('os');

const PORT = process.env.PORT || 18081;
const clients = new Set();

const server = http.createServer((req, res) => {
  res.writeHead(200, { 'Content-Type': 'text/plain', 'Access-Control-Allow-Origin': '*' });
  res.end('FlashDrop Signaling Server v2\n');
});

server.on('upgrade', (req, socket, head) => {
  if (req.url !== '/ws') { socket.destroy(); return; }
  const key = req.headers['sec-websocket-key'];
  if (!key) { socket.destroy(); return; }

  const accept = crypto.createHash('sha1')
    .update(key + '258EAFA5-E914-47DA-95CA-5AB9FC078F33').digest('base64');

  socket.write(`HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${accept}\r\n\r\n`);

  const id = crypto.randomBytes(4).toString('hex');
  socket._id = id;
  clients.add(socket);

  const ts = () => new Date().toISOString().substr(11, 8);
  console.log(`[${ts()}] +join  ${id}  peers=${clients.size}`);

  socket.on('data', (buf) => {
    for (const msg of decode(buf)) {
      if (msg === null) { cleanup(); return; }
      console.log(`[${ts()}] ← ${id} ${msg.substring(0, 120)}`);
      for (const peer of clients) {
        if (peer !== socket && !peer.destroyed) send(peer, msg);
      }
    }
  });
  socket.on('close', cleanup);
  socket.on('error', cleanup);

  function cleanup() {
    clients.delete(socket);
    console.log(`[${ts()}] -leave ${id}  peers=${clients.size}`);
    if (!socket.destroyed) socket.destroy();
  }
});

function decode(buf) {
  const msgs = []; let o = 0;
  while (o < buf.length) {
    if (buf.length - o < 2) break;
    const op = buf[o] & 0x0f;
    if (op === 0x8) { msgs.push(null); return msgs; }
    const masked = (buf[o+1] & 0x80) !== 0;
    let len = buf[o+1] & 0x7f; o += 2;
    if (len === 126) { len = buf.readUInt16BE(o); o += 2; }
    else if (len === 127) { len = Number(buf.readBigUInt64BE(o)); o += 8; }
    let mask = null;
    if (masked) { mask = buf.slice(o, o+4); o += 4; }
    if (buf.length - o < len) break;
    const payload = buf.slice(o, o + len);
    if (mask) for (let i = 0; i < payload.length; i++) payload[i] ^= mask[i%4];
    o += len;
    if (op === 0x1) msgs.push(payload.toString('utf8'));
  }
  return msgs;
}

function send(sock, text) {
  const d = Buffer.from(text, 'utf8');
  let h;
  if (d.length < 126) { h = Buffer.alloc(2); h[0]=0x81; h[1]=d.length; }
  else if (d.length < 65536) { h = Buffer.alloc(4); h[0]=0x81; h[1]=126; h.writeUInt16BE(d.length,2); }
  else { h = Buffer.alloc(10); h[0]=0x81; h[1]=127; h.writeBigUInt64BE(BigInt(d.length),2); }
  try { sock.write(Buffer.concat([h, d])); } catch {}
}

function getLanIps() {
  return Object.values(os.networkInterfaces()).flat()
    .filter(i => i.family === 'IPv4' && !i.internal).map(i => i.address);
}

server.listen(PORT, '0.0.0.0', () => {
  const ips = getLanIps();
  console.log(`\n  FlashDrop Signaling Server v2`);
  console.log(`  ─────────────────────────────`);
  console.log(`  Port:     ${PORT}`);
  console.log(`  Endpoint: ws://localhost:${PORT}/ws`);
  ips.forEach(ip => console.log(`  LAN:      ws://${ip}:${PORT}/ws`));
  console.log(`\n  QR deep link:`);
  ips.forEach(ip => console.log(`  flashdrop://connect?host=${ip}&port=${PORT}&ws=ws://${ip}:${PORT}/ws`));
  console.log(`\n  Protocol: hello → offer/answer → ice-candidate → DataChannel\n`);
});
