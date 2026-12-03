import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';

export async function checkComponents(page) {
  const result = await page.evaluate(async () => {
    const api = window.probe.exports;
    const { dataset } = document.documentElement;
    const readConfig = () => api.configuredAttempts(dataset.configKey ?? 'browser.attempts', dataset.configValue ?? null);
    const readHealth = () => api.healthPath(dataset.healthPath ?? null);
    const configuration = [readConfig(), readHealth()];
    dataset.configValue = '4';
    dataset.healthPath = '/health/live';
    configuration.push(readConfig(), readHealth());
    dataset.configKey = 'unregistered';
    dataset.healthPath = 'https://example.invalid';
    configuration.push(readConfig(), readHealth());
    dataset.configKey = 'browser.attempts';
    dataset.configValue = 'six';
    configuration.push(readConfig());
    delete dataset.configValue;
    configuration.push(readConfig());
    const coroutine = [api.startCoroutine()];
    await new Promise(resolve => queueMicrotask(() => { coroutine.push(api.finishCoroutine(false)); resolve(); }));
    coroutine.push(api.startCoroutine());
    await new Promise(resolve => setTimeout(() => { coroutine.push(api.finishCoroutine(true)); resolve(); }, 0));
    coroutine.push(api.finishCoroutine(false));
    const xml = ['<item>tea &amp; Ω</item>', '<item>', '<!DOCTYPE item><item>ok</item>',
      '<item><sub/></item>', '<item>' + 'x'.repeat(4096) + '</item>', '<item>again</item>'].map(input => api.xmlRoundTrip(input));
    const delay = api.timerDelay();
    if (delay !== 5) throw new Error('Guiced event timeout mismatch: ' + delay);
    const events = [];
    const cancelled = setTimeout(() => events.push('cancelled'), delay);
    clearTimeout(cancelled);
    const fired = new Promise(resolve => setTimeout(() => {
      events.push('timer-' + api.timerCallback(42));
      resolve();
    }, delay));
    queueMicrotask(() => events.push('callback-' + api.timerCallback(13)));
    await fired;
    return { events, delay, xml, configuration, coroutine, cdi: api.cdiLifecycle(), lifecycle: api.clientLifecycle(), baud: api.serialBaudRate('9600'),
      invalidBaud: api.serialBaudRate('42'), serialAvailable: 'serial' in navigator };
  });
  assert.deepEqual(result.coroutine, ['suspended', 'resumed:42,cleanup,complete', 'suspended', 'cancelled,cleanup,failed', 'idle']);
  assert.deepEqual(result.xml, ['<item>tea &amp; Ω</item>', 'invalid XML', 'invalid XML', 'invalid XML', 'invalid XML', '<item>again</item>']);
  assert.equal(result.cdi, "created,started,reused,destroyed,released");
  assert.deepEqual(result.configuration, [2, '/health/ready', 4, '/health/live', 2, 'unsupported route', -1, 2]);
  assert.equal(result.lifecycle, 'client lifecycle ok');
  assert.deepEqual(result.events, ['callback-13', 'timer-42']);
  assert.equal(result.baud, 9600);
  assert.equal(result.invalidBaud, -1);
  const reference = JSON.parse(await readFile(new URL('./target/json-reference.json', import.meta.url), 'utf8'));
  const json = await page.evaluate(({ single, list }) => {
    const roundTrip = window.probe.exports.jsonRoundTrip;
    return {
      single: roundTrip(single, false), list: roundTrip(list, true),
      malformed: roundTrip('[{', true), wrongType: roundTrip('{}', true),
      invalidMember: roundTrip('[{"name":"sample","enabled":"unknown"}]', true),
      recovered: roundTrip(single, false), empty: roundTrip('[]', true),
    };
  }, reference);
  assert.deepEqual(json, { single: reference.single, list: reference.list, malformed: 'invalid JSON',
    wrongType: 'invalid JSON', invalidMember: 'invalid JSON', recovered: reference.single, empty: '[]' });
  const allowed = await page.evaluate(() => host.request(7, 0));
  assert.equal(allowed, result.serialAvailable ? 0 : -1);
  const deniedPage = await page.context().newPage();
  try {
    await deniedPage.goto(new URL('/serial-denied', page.url()).href);
    await deniedPage.waitForFunction(() => Boolean(window.probe));
    const denied = await deniedPage.evaluate(() => host.request(7, 0));
    // Engines can hide the granted list or reject enumeration under a restrictive policy.
    assert(result.serialAvailable ? [-4, 0].includes(denied) : denied === -1);
    const noGesture = await deniedPage.evaluate(() => new Promise(resolve => {
      // Playwright evaluation carries transient activation. Wait for it to expire before
      // checking the browser's actual chooser permission gate.
      const check = async () => {
        if (navigator.userActivation.isActive) { setTimeout(check, 100); return; }
        if (!navigator.serial) { resolve('unavailable'); return; }
        try { await navigator.serial.requestPort(); resolve('unexpected port'); }
        catch (error) { resolve(error.name); }
      };
      check();
    }));
    assert(result.serialAvailable ? ['SecurityError', 'NotAllowedError'].includes(noGesture) : noGesture === 'unavailable');
    const unavailable = await page.evaluate(async () => {
      const { grantedPorts } = await import('/serial.js');
      return grantedPorts(undefined);
    });
    assert.equal(unavailable, -1);
    return { ...result, json, grantedPorts: allowed, restrictedEnumeration: denied, chooserWithoutActivation: noGesture, unavailable };
  } finally { await deniedPage.close(); }
}
