import { startBackend, checkBackend } from './backend-checks.mjs';
import { startHostFixture } from './host-checks.mjs';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFile, mkdir, writeFile, rm } from 'node:fs/promises';
import { createServer } from 'node:http';
import { once } from 'node:events';
import { fileURLToPath } from 'node:url';
import { chromium, firefox } from 'playwright';

const local = path => fileURLToPath(new URL(path, import.meta.url));
const sha256 = bytes => createHash('sha256').update(bytes).digest('hex');
const output = local('./target/evidence/');
await mkdir(output, { recursive: true });
await rm(output + 'result.json', { force: true });
const wasm = await readFile(local('./target/bundle/fixture.wasm'));
const scopes = await readFile(local('./target/bundle/scopes.wasm'));
const loader = await readFile(local('./target/bundle/fixture.wasm-runtime.js'));
const html = await readFile(local('./fixture/index.html'));
const files = new Map([
  ['/', ['text/html', html]],
  ['/host.js', ['application/javascript', await readFile(local('./fixture/host.js'))]],
  ['/bounded-fetch.js', ['application/javascript', await readFile(local('./fixture/bounded-fetch.js'))]],
  ['/serial.js', ['application/javascript', await readFile(local('./fixture/serial.js'))]],
  ['/serial-denied', ['text/html', html]],
  ['/worker.js', ['application/javascript', await readFile(local('./fixture/worker.js'))]],
  ['/scopes.wasm', ['application/wasm', scopes]],
  ['/fixture.wasm', ['application/wasm', wasm]],
  ['/fixture.wasm-runtime.js', ['application/javascript', loader]],
  ['/invalid.wasm', ['application/wasm', Buffer.from('invalid module')]],
]);
const server = createServer((req, res) => {
  const path = new URL(req.url, 'http://localhost').pathname;
  const file = files.get(path);
  if (path === '/serial-denied') res.setHeader('Permissions-Policy', 'serial=()');
  res.writeHead(file ? 200 : 404, { 'Content-Type': file?.[0] ?? 'text/plain', 'Cache-Control': 'no-store' });
  res.end(file?.[1] ?? 'Missing fixture');
});
server.listen(0, '127.0.0.1');
await once(server, 'listening');
const url = 'http://127.0.0.1:' + server.address().port;
const host = await startHostFixture(server, url);
let backend;
const result = { status: 'FAIL', wasm: sha256(wasm), scopes: sha256(scopes), loader: sha256(loader), browsers: [] };
try {
  backend = await startBackend();
  for (const engine of [chromium, firefox]) {
    const browser = await engine.launch(engine === chromium ? { channel: 'chromium' } : {});
    const record = { engine: engine.name(), version: browser.version(), cases: [] };
    result.browsers.push(record);
    try {
      assert.equal(record.version, engine === chromium ? '159.0.8154.6' : '159.0');
      const context = await browser.newContext();
      await context.tracing.start({ screenshots: true, snapshots: true });
      try {
        for (const name of ['valid', 'missing', 'invalid', 'missing-import']) {
          const page = await context.newPage();
          const log = [];
          const errors = [];
          const responses = [];
          page.on('console', msg => log.push(msg.text()));
          page.on('pageerror', error => errors.push(error.message));
          page.on('response', res => responses.push({ path: new URL(res.url()).pathname, status: res.status() }));
          await page.goto(url + '/?case=' + name);
          const expected = name === 'valid' ? 'Result 42' : 'Module load failed';
          await page.waitForFunction(text => document.querySelector('#status').textContent === text, expected, { timeout: 10000 });
          const guest = await page.evaluate(() => ({
            instantiated: window.probe?.instance instanceof WebAssembly.Instance,
            value: window.probe?.exports.twice(13) ?? null,
          }));
          const requestedPath = ['valid', 'missing-import'].includes(name) ? '/fixture.wasm' : '/' + name + '.wasm';
          assert(responses.some(res => res.path === requestedPath && res.status === (name === 'missing' ? 404 : 200)));
          assert.deepEqual(guest, { instantiated: name === 'valid', value: name === 'valid' ? 26 : null });
          assert.equal(log.includes('GUICED_BROWSER_READY'), name === 'valid');
          assert.deepEqual(errors, []);
          record.cases.push({ name, status: expected, guest, responses, console: log });
          await page.close();
        }
        record.host = await host.check(context);
        record.backend = await checkBackend(context, backend.origin, url);
      } finally {
        await context.tracing.stop({ path: output + engine.name() + '.zip' });
      }
    } finally {
      await browser.close();
    }
  }
  result.status = 'PASS';
} finally {
  await backend?.close();
  await host.close();
  server.close();
  await once(server, 'close');
  await writeFile(output + 'result.json', JSON.stringify(result, null, 2) + '\n');
  console.log(result.status, output + 'result.json');
}
