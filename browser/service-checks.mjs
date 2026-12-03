import assert from 'node:assert/strict';

export async function checkServices(page) {
  const results = await page.evaluate(async () => {
    const api = probe.exports;
    const post = (path, data) => fetch(path, { method: 'POST', credentials: 'omit', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(data) });
    const query = 'query Read($name: String!) { item(name: $name) { name enabled } }';
    const execute = async variables => (await post('/graphql', { query, variables })).json();
    const graph = await execute({ name: 'browser Ω' });
    const error = await execute({ name: 17 });
    const name = api.displayClaim();
    const unsigned = await fetch('/identity', { credentials: 'omit' });
    await fetch('/fixture/session', { method: 'POST' });
    const identity = await (await fetch('/identity', { credentials: 'same-origin' })).json();
    const output = document.querySelector('#host-output');
    output.textContent = identity[name];
    const display = output.textContent;
    const spec = await (await fetch('/openapi.json')).json();
    const path = api.healthRoute();
    const { readiness } = await import('/readiness.js');
    const states = [];
    for (const state of ['up', 'down', 'up']) {
      await post('/fixture/readiness/' + state, {});
      const ready = await readiness();
      output.textContent = ready.status;
      states.push([ready.code, output.textContent]);
    }
    const count = async () => Number(await (await fetch('/fixture/observation-count')).text());
    const before = await count();
    const emit = async (consent, route) => {
      const endpoint = api.observationPath(consent);
      if (!endpoint) return 'disabled';
      const start = performance.now();
      await readiness();
      const value = { event: 'readiness', elapsedMs: Math.round(performance.now() - start), count: api.countObservation() };
      return (await post(route ?? endpoint, value)).status;
    };
    const disabled = await emit(false);
    const afterOptOut = await count();
    const accepted = await emit(true);
    const unavailable = await emit(true, '/unavailable-collector');
    const extra = await post('/observations', { event: 'readiness', elapsedMs: 0, count: 1, extra: 'unused' });
    return { graphql: api.jsonRoundTrip(JSON.stringify(graph.data.item), false), invalidVariables: error.errors?.length > 0,
      identity: [unsigned.status, display, Object.keys(identity), document.cookie.includes('fixtureSession=')],
      operation: spec.paths[path].get.operationId, states, diagnostics: [disabled, afterOptOut - before, accepted,
        unavailable, extra.status, (await count()) - before, api.countObservation()],
      registry: [api.visibleService('inventory', null), api.visibleService('inventory', '/catalog/alternate'),
        api.visibleService('missing', null), api.visibleService('inventory', 'https://example.invalid')] };
  });
  assert.deepEqual(results, { graphql: '{"name":"browser Ω","enabled":true}', invalidVariables: true,
    identity: [401, 'fixture reader', ['preferred_username'], false], operation: 'readiness',
    states: [[200, 'UP'], [503, 'DOWN'], [200, 'UP']], diagnostics: ['disabled', 0, 204, 404, 400, 1, 3],
    registry: ['/catalog/inventory', '/catalog/alternate', '', ''] });
  return results;
}
