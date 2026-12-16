// Real-time collaboration server for SkillSpike rooms.
//
// Speaks the standard y-websocket protocol, so the browser uses the stock WebsocketProvider.
// Each room is one Y.Doc held in memory:
//   - text "code"   the shared source file
//   - text "input"  shared custom input
//   - map  "run"    the latest run result, shown to everyone
//   - map  "meta"   shared settings (language)
// Access is checked with the Spring backend (GET /api/rooms/{code} with the user's JWT),
// and the code is saved back to MySQL a few seconds after edits stop and when the room empties.

import http from 'node:http';
import { WebSocketServer } from 'ws';
import * as Y from 'yjs';
import * as syncProtocol from 'y-protocols/sync';
import * as awarenessProtocol from 'y-protocols/awareness';
import * as encoding from 'lib0/encoding';
import * as decoding from 'lib0/decoding';

const PORT = Number(process.env.PORT ?? 1234);
const BACKEND_URL = (process.env.BACKEND_URL ?? 'http://localhost:8080').replace(/\/$/, '');
const INTERNAL_KEY = process.env.COLLAB_INTERNAL_KEY ?? 'dev-only-collab-key-change-me';
const MAX_PEERS = Number(process.env.MAX_PEERS_PER_ROOM ?? 10);
const SAVE_DEBOUNCE_MS = 3000;
const EMPTY_ROOM_TTL_MS = 60_000;
const MAX_CODE_CHARS = 65536;

const MSG_SYNC = 0;
const MSG_AWARENESS = 1;

/** @type {Map<string, Promise<Room>>} */
const rooms = new Map();

const log = (...a) => console.log(new Date().toISOString(), ...a);

class Room {
  constructor(code, content, language) {
    this.code = code;
    this.doc = new Y.Doc();
    this.doc.getText('code').insert(0, content);
    this.doc.getMap('meta').set('language', language || 'java');
    this.awareness = new awarenessProtocol.Awareness(this.doc);
    this.awareness.setLocalState(null); // the server itself has no cursor
    /** @type {Map<import('ws').WebSocket, Set<number>>} connection -> awareness client ids */
    this.conns = new Map();
    this.saveTimer = null;
    this.destroyTimer = null;
    this.lastSaved = content + '\u0000' + (language || 'java');

    this.doc.on('update', (update) => {
      const enc = encoding.createEncoder();
      encoding.writeVarUint(enc, MSG_SYNC);
      syncProtocol.writeUpdate(enc, update);
      this.broadcast(encoding.toUint8Array(enc));
      this.scheduleSave();
    });

    this.awareness.on('update', ({ added, updated, removed }, origin) => {
      const changed = added.concat(updated, removed);
      const ids = this.conns.get(origin);
      if (ids) {
        added.forEach((id) => ids.add(id));
        removed.forEach((id) => ids.delete(id));
      }
      const enc = encoding.createEncoder();
      encoding.writeVarUint(enc, MSG_AWARENESS);
      encoding.writeVarUint8Array(enc, awarenessProtocol.encodeAwarenessUpdate(this.awareness, changed));
      this.broadcast(encoding.toUint8Array(enc));
    });
  }

  broadcast(message) {
    for (const ws of this.conns.keys()) send(ws, message);
  }

  scheduleSave() {
    clearTimeout(this.saveTimer);
    this.saveTimer = setTimeout(() => this.save(), SAVE_DEBOUNCE_MS);
  }

  async save() {
    clearTimeout(this.saveTimer);
    const content = this.doc.getText('code').toString();
    const language = String(this.doc.getMap('meta').get('language') || 'java');
    const key = content + '\u0000' + language;
    if (key === this.lastSaved) return;
    if (content.length > MAX_CODE_CHARS) {
      log(`room ${this.code}: code too large to save (${content.length} chars)`);
      return;
    }
    try {
      const res = await fetch(`${BACKEND_URL}/api/internal/rooms/${this.code}/content`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', 'X-Internal-Key': INTERNAL_KEY },
        body: JSON.stringify({ content, language }),
      });
      if (res.ok) this.lastSaved = key;
      else log(`room ${this.code}: save failed with HTTP ${res.status}`);
    } catch (e) {
      log(`room ${this.code}: save failed: ${e.message}`);
    }
  }

  join(ws) {
    clearTimeout(this.destroyTimer);
    this.conns.set(ws, new Set());

    // Start the sync handshake: send our state vector, then everyone's cursors.
    const enc = encoding.createEncoder();
    encoding.writeVarUint(enc, MSG_SYNC);
    syncProtocol.writeSyncStep1(enc, this.doc);
    send(ws, encoding.toUint8Array(enc));
    const states = this.awareness.getStates();
    if (states.size > 0) {
      const a = encoding.createEncoder();
      encoding.writeVarUint(a, MSG_AWARENESS);
      encoding.writeVarUint8Array(a, awarenessProtocol.encodeAwarenessUpdate(this.awareness, [...states.keys()]));
      send(ws, encoding.toUint8Array(a));
    }
  }

  handle(ws, data) {
    const decoder = decoding.createDecoder(new Uint8Array(data));
    const type = decoding.readVarUint(decoder);
    if (type === MSG_SYNC) {
      const enc = encoding.createEncoder();
      encoding.writeVarUint(enc, MSG_SYNC);
      syncProtocol.readSyncMessage(decoder, enc, this.doc, ws);
      if (encoding.length(enc) > 1) send(ws, encoding.toUint8Array(enc));
    } else if (type === MSG_AWARENESS) {
      awarenessProtocol.applyAwarenessUpdate(this.awareness, decoding.readVarUint8Array(decoder), ws);
    }
  }

  leave(ws) {
    const ids = this.conns.get(ws);
    this.conns.delete(ws);
    if (ids && ids.size) awarenessProtocol.removeAwarenessStates(this.awareness, [...ids], null);
    if (this.conns.size === 0) {
      this.save();
      // Keep the document briefly so a quick reconnect (page refresh) is instant.
      this.destroyTimer = setTimeout(() => {
        if (this.conns.size === 0) {
          rooms.delete(this.code);
          this.awareness.destroy();
          this.doc.destroy();
          log(`room ${this.code}: closed`);
        }
      }, EMPTY_ROOM_TTL_MS);
    }
  }
}

function send(ws, message) {
  if (ws.readyState !== ws.OPEN) return;
  ws.send(message, (err) => { if (err) ws.close(); });
}

/** Asks the backend whether this token may open this room; returns the room (with saved code). */
async function authorize(code, token) {
  const res = await fetch(`${BACKEND_URL}/api/rooms/${code}`, { headers: { Authorization: `Bearer ${token}` } });
  if (res.status === 401) throw Object.assign(new Error('unauthorized'), { closeCode: 4401 });
  if (res.status === 404) throw Object.assign(new Error('room not found'), { closeCode: 4404 });
  if (!res.ok) throw Object.assign(new Error(`backend HTTP ${res.status}`), { closeCode: 1011 });
  return res.json();
}

function getRoom(code, info) {
  let room = rooms.get(code);
  if (!room) {
    room = Promise.resolve(new Room(code, info.content ?? '', info.language));
    rooms.set(code, room);
    log(`room ${code}: opened`);
  }
  return room;
}

const server = http.createServer((req, res) => {
  if (req.url === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ status: 'UP', rooms: rooms.size }));
    return;
  }
  res.writeHead(404).end();
});

const wss = new WebSocketServer({ server, maxPayload: 1024 * 1024 });

wss.on('connection', (ws, req) => {
  const url = new URL(req.url, 'http://localhost');
  const match = url.pathname.match(/^\/(?:collab\/)?([a-z0-9]{6,16})$/);
  const token = url.searchParams.get('token');
  if (!match || !token) {
    ws.close(4400, 'bad request');
    return;
  }
  const code = match[1];
  ws.binaryType = 'arraybuffer';

  // Messages can arrive before the access check finishes; queue them until then.
  const pending = [];
  let room = null;
  ws.on('message', (data) => {
    if (room) safeHandle(room, ws, data); else pending.push(data);
  });
  ws.on('close', () => { if (room) room.leave(ws); });

  let alive = true;
  ws.on('pong', () => { alive = true; });
  const ping = setInterval(() => {
    if (!alive) { ws.terminate(); return; }
    alive = false;
    ws.ping();
  }, 30_000);
  ws.on('close', () => clearInterval(ping));

  authorize(code, token)
    .then((info) => getRoom(code, info))
    .then((r) => {
      if (ws.readyState !== ws.OPEN) return;
      if (r.conns.size >= MAX_PEERS) {
        ws.close(4429, 'room is full');
        return;
      }
      room = r;
      room.join(ws);
      for (const data of pending.splice(0)) safeHandle(room, ws, data);
    })
    .catch((e) => {
      ws.close(e.closeCode ?? 1011, e.message.slice(0, 100));
    });
});

function safeHandle(room, ws, data) {
  try {
    room.handle(ws, data);
  } catch (e) {
    log(`room ${room.code}: bad message: ${e.message}`);
    ws.close(4400, 'bad message');
  }
}

async function shutdown() {
  log('shutting down, saving rooms...');
  await Promise.all([...rooms.values()].map(async (p) => (await p).save()));
  process.exit(0);
}
process.on('SIGTERM', shutdown);
process.on('SIGINT', shutdown);

server.listen(PORT, () => log(`collab server on :${PORT}, backend ${BACKEND_URL}`));
