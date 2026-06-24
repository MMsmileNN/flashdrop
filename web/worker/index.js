export class SignalingRoom {
  constructor(state) {
    this.state = state;
    this.clients = new Set();
  }

  async fetch(request) {
    if (request.headers.get('Upgrade') !== 'websocket') {
      return new Response('Expected WebSocket', { status: 426 });
    }

    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);

    server.accept();
    this.clients.add(server);

    server.addEventListener('message', (event) => {
      this.broadcast(server, event.data);
    });

    const cleanup = () => {
      this.clients.delete(server);
    };
    server.addEventListener('close', cleanup);
    server.addEventListener('error', cleanup);

    return new Response(null, {
      status: 101,
      webSocket: client,
    });
  }

  broadcast(sender, data) {
    for (const client of this.clients) {
      if (client !== sender && client.readyState === 1) {
        client.send(data);
      }
    }
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (url.pathname === '/ws') {
      const session = normalizeSession(url.searchParams.get('session'));
      const id = env.SIGNALING_ROOMS.idFromName(session);
      const room = env.SIGNALING_ROOMS.get(id);
      return room.fetch(request);
    }

    if (url.pathname === '/api/network') {
      return json({
        port: url.protocol === 'https:' ? 443 : 80,
        ips: [],
        primary: url.hostname,
      });
    }

    return env.ASSETS.fetch(request);
  },
};

function normalizeSession(session) {
  if (!session) return 'public';
  return session.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 64) || 'public';
}

function json(data) {
  return new Response(JSON.stringify(data), {
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Access-Control-Allow-Origin': '*',
    },
  });
}
