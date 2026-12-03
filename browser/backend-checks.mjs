import { checkRendering } from './render-checks.mjs';
import { checkServices } from './service-checks.mjs';
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { readFile } from 'node:fs/promises';
import { delimiter } from 'node:path';
import { createInterface } from 'node:readline';
import { fileURLToPath } from 'node:url';

export async function startBackend() {
  const path = name => fileURLToPath(new URL(name, import.meta.url));
  const classpath = (await readFile(path('./backend/target/classpath.txt'), 'utf8')).trim();
  const child = spawn('java', ['-cp', path('./backend/target/classes') + delimiter + classpath,
    'com.guicedee.wasi.server.FixtureServer', path('./')], { stdio: ['pipe', 'pipe', 'inherit'] });
  const done = once(child, 'exit');
  const lines = createInterface({ input: child.stdout });
  const timeout = setTimeout(() => child.kill(), 30000);
  try {
    for await (const line of lines) {
      if (!line.startsWith('FIXTURE_ORIGIN=')) continue;
      const origin = line.substring('FIXTURE_ORIGIN='.length);
      assert.match(origin, /^http:\/\/127\.0\.0\.1:\d+$/);
      return { origin, async close() { child.stdin.end(); const [status] = await done; assert.equal(status, 0); } };
    }
    throw new Error('JVM fixture exited before publishing its origin');
  } catch (error) { child.kill(); throw error; }
  finally { clearTimeout(timeout); }
}

export async function checkBackend(context, origin, otherOrigin) {
  const page = await context.newPage();
  try {
    const receipts = [];
    page.on('response', response => receipts.push([new URL(response.url()).pathname, response.status()]));
    await page.goto(origin);
    await page.waitForFunction(() => Boolean(window.probe));
    const waitForSlow = page.waitForRequest(origin + '/slow-item');
    const running = page.evaluate(async () => {
      const api = window.probe.exports;
      const dom = await host.request(1, 27);
      const fileInput = document.createElement('input');
      fileInput.type = 'file';
      document.body.append(fileInput);
      const workbook = await (await fetch('/sample.xlsx')).blob();
      const transfer = new DataTransfer();
      transfer.items.add(new File([workbook], 'sample.xlsx'));
      fileInput.files = transfer.files;
      const upload = await fetch('/workbook', { method: 'POST', body: fileInput.files[0] });
      const badUpload = await fetch('/workbook', { method: 'POST', body: 'invalid fixture' });
      fileInput.remove();
      const post = (body, media = 'application/json') => fetch(api.itemEndpoint(), { method: api.itemMethod(),
        headers: { 'Content-Type': media, 'X-Fixture': 'snapshot-client' }, credentials: 'omit', body });
      const dto = api.jsonRoundTrip('{"name":"Ω","enabled":"yes"}', false);
      const response = await post(dto);
      const item = api.jsonRoundTrip(await response.text(), false);
      const badMedia = await post(dto, 'text/plain');
      const malformed = api.jsonRoundTrip(await (await fetch('/invalid-json')).text(), false);
      const missing = await fetch('/absent-item');
      const controller = new AbortController();
      window.cancelItem = () => controller.abort();
      let cancelled;
      try { await fetch('/slow-item', { signal: controller.signal }); cancelled = false; }
      catch (failure) { cancelled = failure.name === 'AbortError'; }
      return { instantiated: probe.instance instanceof WebAssembly.Instance, dom, status: response.status, item,
        workbook: [upload.status, await upload.text(), badUpload.status], badMedia: badMedia.status, malformed,
        missing: [missing.status, api.httpFailure(missing.status)], cancelled };
    });
    await Promise.race([waitForSlow, running.then(() => { throw new Error('Missing slow request'); })]);
    await page.evaluate(() => window.cancelItem());
    const results = await running;
    assert.deepEqual(results, { instantiated: true, dom: 27, status: 200, item: '{"name":"Ω","enabled":true}',
      workbook: [200, 'Guiced/27', 422], badMedia: 415, malformed: 'invalid JSON', missing: [404, 'client error'], cancelled: true });
    assert(receipts.some(([path, status]) => path === '/fixture.wasm' && status === 200));
    const services = await checkServices(page);
    const rendering = await checkRendering(page, origin);
    await page.goto(origin + '/swagger/index.html');
    await page.locator('.info .title').filter({ hasText: 'Guiced browser fixture' }).waitFor();
    await page.locator('.opblock-summary').filter({ hasText: '/health/ready' }).click();
    await page.getByRole('button', { name: 'Try it out' }).click();
    const requested = page.waitForResponse(response => new URL(response.url()).pathname === '/health/ready');
    await page.getByRole('button', { name: 'Execute' }).click();
    assert.equal((await requested).status(), 200);
    const discovery = await page.evaluate(async () => {
      const read = await fetch('/discovery/inventory');
      const entry = await read.json();
      const item = await (await fetch(entry.path)).json();
      return { entry, item, missing: (await fetch('/discovery/missing')).status,
        unavailable: (await fetch('/discovery/empty')).status, privateApi: (await fetch('/v1/health/service/inventory')).status };
    });
    assert.deepEqual(discovery, { entry: { path: '/catalog/inventory' }, item: { name: 'inventory', enabled: true },
      missing: 404, unavailable: 503, privateApi: 404 });
    await page.goto(otherOrigin);
    const denied = await page.evaluate(async url => {
      try { await fetch(url, { credentials: 'omit' }); return false; } catch (error) { return error.name === 'TypeError'; }
    }, origin + '/discovery/inventory');
    assert(denied);
    return { ...results, services, rendering, discovery: { ...discovery, otherOriginDenied: denied }, swagger: { document: '/openapi.json', request: '/health/ready', status: 200 }, receipts };
  } finally { await page.close(); }
}
