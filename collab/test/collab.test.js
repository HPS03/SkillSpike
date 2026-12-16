// End-to-end test: fake backend + real collab server + two real Yjs clients.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { spawn } from 'node:child_process';
import WebSocket from 'ws';
import * as Y from 'yjs';
import { WebsocketProvider } from 'y-websocket';

const BACKEND_PORT = 18080;
const COLLAB_PORT = 11234;
const saved = [];
let backend;
let collab;

const waitFor = async (fn, ms = 5000) => {
  const end = Date.now() + ms;
  while (Date.now() < end) {
    if (fn()) return;
    await new Promise((r) => setTimeout(r, 25));
  }
  throw new Error('timed out waiting');
};

before(async () => {
  backend = http.createServer((req, res) => {
    if (req.method === 'GET' && req.url === '/api/rooms/room123abc') {
      if (req.headers.authorization !== 'Bearer good') { res.writeHead(401).end(); return; }
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ code: 'room123abc', content: 'public class Main {}', language: 'java' }));
    } else if (req.method === 'PUT' && req.url === '/api/internal/rooms/room123abc/content') {
      let body = '';
      req.on('data', (c) => { body += c; });
      req.on('end', () => {
        const b = JSON.parse(body);
        saved.push({ key: req.headers['x-internal-key'], content: b.content, language: b.language });
        res.writeHead(204).end();
      });
    } else {
      res.writeHead(404).end();
    }
  }).listen(BACKEND_PORT);

  collab = spawn(process.execPath, ['server.js'], {
    env: { ...process.env, PORT: String(COLLAB_PORT), BACKEND_URL: `http://localhost:${BACKEND_PORT}`, COLLAB_INTERNAL_KEY: 'k1' },
    stdio: ['ignore', 'pipe', 'inherit'],
  });
  await new Promise((r) => collab.stdout.once('data', r));
});

after(() => {
  collab.kill('SIGKILL');
  backend.closeAllConnections();
  backend.close();
  collab.stdout.destroy();
});

function client(token = 'good', name = 'user') {
  const doc = new Y.Doc();
  const provider = new WebsocketProvider(`ws://localhost:${COLLAB_PORT}/collab`, 'room123abc', doc, {
    WebSocketPolyfill: WebSocket, params: { token }, disableBc: true, connect: true,
  });
  provider.awareness.setLocalStateField('user', { name });
  return { doc, provider, text: doc.getText('code') };
}

test('two users edit the same file in real time and see each other', async () => {
  const a = client('good', 'alice');
  const b = client('good', 'bob');
  await waitFor(() => a.provider.synced && b.provider.synced);

  // Both start from the saved code (inserted once by the server, never duplicated).
  assert.equal(a.text.toString(), 'public class Main {}');
  assert.equal(b.text.toString(), 'public class Main {}');

  a.text.insert(a.text.length - 1, '\n  // alice was here\n');
  await waitFor(() => b.text.toString().includes('alice was here'));

  // Simultaneous edits at the same spot merge without losing either.
  a.text.insert(0, 'A');
  b.text.insert(0, 'B');
  await waitFor(() => a.text.toString() === b.text.toString() && a.text.toString().startsWith('AB') || a.text.toString().startsWith('BA'));
  await waitFor(() => a.text.toString() === b.text.toString());
  assert.ok(/^(AB|BA)/.test(a.text.toString()));

  // Live cursors / presence: each sees the other's name.
  await waitFor(() => [...b.provider.awareness.getStates().values()].some((s) => s.user?.name === 'alice'));

  // Code is saved to the backend with the internal key.
  await waitFor(() => saved.some((s) => s.content.includes('alice was here')), 8000);
  assert.equal(saved.at(-1).key, 'k1');

  // The shared language is part of the room and is saved too.
  assert.equal(b.doc.getMap('meta').get('language'), 'java');
  a.doc.getMap('meta').set('language', 'python');
  await waitFor(() => b.doc.getMap('meta').get('language') === 'python');
  await waitFor(() => saved.some((s) => s.language === 'python'), 8000);

  a.provider.destroy();
  b.provider.destroy();
});

test('a bad token is rejected', async () => {
  const ws = new WebSocket(`ws://localhost:${COLLAB_PORT}/collab/room123abc?token=bad`);
  const code = await new Promise((r) => ws.on('close', (c) => r(c)));
  assert.equal(code, 4401);
});

test('a missing room is rejected', async () => {
  const ws = new WebSocket(`ws://localhost:${COLLAB_PORT}/collab/nosuchroom?token=good`);
  const code = await new Promise((r) => ws.on('close', (c) => r(c)));
  assert.equal(code, 4404);
});
