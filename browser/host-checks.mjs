import { checkComponents } from './component-checks.mjs';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { once } from 'node:events';
import { WebSocketServer } from 'ws';

export async function startHostFixture(server, pageOrigin) {
  const hits = [];
  const api = createServer((req, res) => {
    hits.push({ path: req.url, origin: req.headers.origin,
      credentials: Boolean(req.headers.cookie || req.headers.authorization) });
    if (req.url !== '/denied') res.setHeader('Access-Control-Allow-Origin', pageOrigin);
    if (req.url === '/slow' || req.url === '/ft-timeout' || req.url === '/ft-cancel') return;
    if (req.url.startsWith('/ft-')) {
      const count = hits.filter(hit => hit.path === req.url).length;
      res.statusCode = req.url === '/ft-400' ? 400 : req.url === '/ft-recover' && count === 2 ? 200 : 503;
      res.end('recovered');
      return;
    }
    res.end('37');
  });
  api.listen(0, '127.0.0.1');
  await once(api, 'listening');
  const apiOrigin = 'http://127.0.0.1:' + api.address().port;
  const ws = new WebSocketServer({ server, path: '/echo' });
  ws.on('connection', socket => socket.on('message', (data, binary) => {
    if (!binary && data.toString() === 'fixture-close') { socket.close(1011, 'fixture failure'); return; }
    socket.send(data, { binary });
  }));
  return {
    async check(context) {
      const page = await context.newPage();
      try {
        hits.length = 0;
        await context.addCookies([{ name: 'fixture', value: 'local-test', url: apiOrigin }]);
        await page.goto(pageOrigin + '/?api=' + encodeURIComponent(apiOrigin));
        await page.waitForFunction(() => Boolean(window.probe));
        const checkpoints = [];
        page.on('console', message => {
          if (message.text().startsWith('BROWSER_GUICE_')) checkpoints.push(message.text());
        });
        const scopesInstantiated = await page.evaluate(async () => {
          const scopes = await TeaVM.wasmGC.load('/scopes.wasm');
          await scopes.exports.main([]);
          return scopes.instance instanceof WebAssembly.Instance;
        });
        assert(scopesInstantiated);
        assert.deepEqual(checkpoints, [
          'BROWSER_GUICE_PROVIDERS_SINGLETON_OK', 'BROWSER_GUICE_SCOPE_LIFECYCLE_OK',
          'BROWSER_GUICE_PROVISION_FAILURES_OK', 'BROWSER_GUICE_CLEANUP_RECOVERY_OK',
        ]);
        const socketLifecycle = await page.evaluate(async () => {
          const connect = () => new Promise((resolve, reject) => {
            const socket = new WebSocket(location.origin.replace(/^http/, 'ws') + '/echo');
            socket.binaryType = 'arraybuffer';
            socket.onopen = () => resolve(socket);
            socket.onerror = () => reject(new Error('WebSocket connection failed'));
          });
          const first = await connect();
          const failure = new Promise(resolve => { first.onclose = event => resolve(probe.exports.socketError(event.code)); });
          first.send('fixture-close');
          const failed = await failure;
          const next = await connect();
          const receive = new Promise(resolve => { next.onmessage = event => resolve(Array.from(new Uint8Array(event.data))); });
          next.send(new Uint8Array([1, 27, 255]));
          const bytes = await receive;
          const closed = new Promise(resolve => { next.onclose = event => resolve(event.code); });
          next.close(1000);
          return { failed, bytes, closed: await closed };
        });
        assert.deepEqual(socketLifecycle, { failed: 'socket closed 1011', bytes: [1, 27, 255], closed: 1000 });
        const components = await checkComponents(page);
        const pendingCancel = page.waitForRequest(apiOrigin + '/ft-cancel');
        const running = page.evaluate(async origin => {
          const { boundedFetch } = await import('/bounded-fetch.js');
          const controller = new AbortController();
          window.cancelFixture = () => controller.abort();
          const invoke = route => boundedFetch(origin + route, probe.exports, controller.signal);
          const results = [];
          for (const path of ['/ft-recover', '/ft-exhaust', '/ft-400', '/ft-timeout', '/ft-cancel']) results.push(await invoke(path));
          return results;
        }, apiOrigin);
        await pendingCancel;
        await page.evaluate(() => window.cancelFixture());
        const resilience = await running;
        assert.deepEqual(resilience, [
          { state: 'recovered', attempt: 2 }, { state: 'HTTP 503', attempt: 3 }, { state: 'HTTP 400', attempt: 1 },
          { state: 'timeout', attempt: 1 }, { state: 'cancelled', attempt: 1 },
        ]);
        assert.deepEqual(['/ft-recover', '/ft-exhaust', '/ft-400', '/ft-timeout', '/ft-cancel']
          .map(path => hits.filter(hit => hit.path === path).length), [2, 3, 1, 1, 1]);
        const metadata = await page.evaluate(() => ({
          registered: probe.exports.checkMetadata('com.guicedee.wasi.browser.MetadataFixture$Endpoint'),
          missing: probe.exports.checkMetadata('com.guicedee.missing.Type'),
        }));
        assert.deepEqual(metadata, { registered: 'metadata ok', missing: 'class unavailable' });
        const checks = await page.evaluate(async () => ({
          dom: await host.request(1, 7), text: document.querySelector('#host-output').textContent,
          fetch: await host.request(2, 0), denied: await host.request(3, 0),
          echo: await host.request(5, 23), worker: await host.request(6, 13),
          unsupported: await host.request(99, 0), stale: probe.exports.completeHost(12345, 1),
        }));
        assert.deepEqual(checks, { dom: 7, text: '7', fetch: 37, denied: -2,
          echo: 23, worker: 14, unsupported: -1, stale: -1 });
        const outgoing = page.waitForRequest(apiOrigin + '/slow');
        const cancelled = page.evaluate(() => host.request(4, 0));
        await outgoing;
        await page.evaluate(() => host.cancel());
        assert.equal(await cancelled, -3);
        assert.equal(await page.evaluate(() => host.active()), 0);
        assert(hits.some(h => h.path === '/allowed'));
        assert(hits.some(h => h.path === '/denied'));
        assert(hits.every(h => !h.credentials && h.origin === pageOrigin));
        return { ...checks, socketLifecycle, resilience, checkpoints, scopesInstantiated, components, metadata, cancelled: -3, active: 0, wire: hits.map(h => ({ path: h.path, credentials: h.credentials })) };
      } finally { await page.close(); }
    },
    async close() {
      for (const client of ws.clients) client.terminate();
      await new Promise(resolve => ws.close(resolve));
      api.closeAllConnections();
      await new Promise(resolve => api.close(resolve));
    },
  };
}
