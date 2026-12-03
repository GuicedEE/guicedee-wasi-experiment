import assert from 'node:assert/strict';

export async function checkComponents(page) {
  const result = await page.evaluate(async () => {
    const api = window.probe.exports;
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
    return { events, delay, lifecycle: api.clientLifecycle(), baud: api.serialBaudRate('9600'),
      invalidBaud: api.serialBaudRate('42'), serialAvailable: 'serial' in navigator };
  });
  assert.equal(result.lifecycle, 'client lifecycle ok');
  assert.deepEqual(result.events, ['callback-13', 'timer-42']);
  assert.equal(result.baud, 9600);
  assert.equal(result.invalidBaud, -1);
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
    return { ...result, grantedPorts: allowed, restrictedEnumeration: denied, chooserWithoutActivation: noGesture, unavailable };
  } finally { await deniedPage.close(); }
}
