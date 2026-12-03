import { readFile, writeFile } from 'node:fs/promises';
import assert from 'node:assert/strict';

const spec = JSON.parse(await readFile(new URL('./contracts/src/main/resources/browser-openapi.json', import.meta.url)));
const [path, resource] = Object.entries(spec.paths).find(([, route]) => route.get?.operationId === 'readiness');
const schema = resource.get.responses['200'].content['application/json'].schema.$ref.split('/').at(-1);
const values = spec.components.schemas[schema].properties.status.enum;
assert(path.startsWith('/') && !path.startsWith('//') && values.includes('UP') && values.includes('DOWN'));
await writeFile(new URL('./target/bundle/readiness.js', import.meta.url),
  `export async function readiness() {
    const response = await fetch(${JSON.stringify(path)}, {credentials: 'omit', cache: 'no-store'});
    const {status} = await response.json();
    if (!${JSON.stringify(values)}.includes(status)) throw new Error('Unknown readiness status');
    return {code: response.status, status};
  }\n`);
