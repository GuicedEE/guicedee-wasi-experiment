import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createHash } from 'node:crypto';

const sha256 = bytes => createHash('sha256').update(bytes).digest('hex');
const read = path => readFile(new URL('./render/target/' + path, import.meta.url));

export async function checkRendering(page, origin) {
  const [jvm, wasi, module, component] = await Promise.all(['jvm.txt', 'wasi.txt', 'render.wasm', 'generated/component.ts'].map(read));
  assert(jvm.equals(wasi));
  const fragments = await page.evaluate(() => {
    const render = window.probe.exports.renderBadge;
    return [...['Item', 'Tea & <leaf>', '', null].map(label => render(label, true)), render('Item', false)];
  });
  assert.equal(fragments.join('\n') + '\n', jvm.toString());
  await page.addStyleTag({ url: origin + '/bootstrap.css' });
  await page.addScriptTag({ url: origin + '/bootstrap.js' });
  const mount = markup => page.evaluate(html => { document.querySelector('#host-output').innerHTML = html; }, markup);
  const observe = () => page.locator('.badge').evaluate(badge => {
    const css = getComputedStyle(badge);
    return { text: badge.textContent, color: css.backgroundColor, radius: parseFloat(css.borderTopLeftRadius) };
  });
  await mount(fragments[4]);
  const legacy = await observe();
  await page.getByRole('button', { name: 'Details' }).click();
  assert.equal(await page.locator('#detail').isVisible(), false);
  await mount(fragments[1]);
  const adapted = await observe();
  assert.equal(adapted.text, 'Tea & <leaf>');
  assert.notEqual(adapted.color, legacy.color);
  assert(adapted.radius > legacy.radius);
  await page.getByRole('button', { name: 'Details' }).click();
  await page.locator('#detail.show').waitFor();
  await page.getByRole('button', { name: 'Details' }).click();
  await page.locator('#detail').waitFor({ state: 'hidden' });
  await page.goto(origin + '/angular/');
  const double = page.getByRole('button', { name: 'Double' });
  await double.waitFor();
  const values = [await page.locator('output').textContent()];
  for (const value of ['2', '4']) {
    await double.click();
    await page.waitForFunction(expected => document.querySelector('output')?.textContent === expected, value);
    values.push(await page.locator('output').textContent());
  }
  assert.deepEqual(values, ['1', '2', '4']);
  return { outputsCompared: fragments.length, outputSha256: sha256(jvm), wasiModule: sha256(module),
    legacy: { ...legacy, opens: false }, bootstrap5: { ...adapted, opensAndCloses: true },
    angularSource: sha256(component), values };
}
