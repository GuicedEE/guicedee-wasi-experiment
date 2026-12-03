import { grantedPorts } from './serial.js';

// A page owns each request's browser objects. Java receives integer handles and results.
export function createHost({ document, apiOrigin, getGuest }) {
  let sequence = 0;
  let settle;
  const resources = new Map();

  async function perform(operation, input, signal) {
    switch (operation) {
      case 1: {
        const output = document.querySelector('#host-output');
        output.textContent = String(input);
        return Number(output.textContent);
      }
      case 2:
      case 3:
      case 4: {
        const route = { 2: 'allowed', 3: 'denied', 4: 'slow' }[operation];
        const endpoint = new URL('/' + route, apiOrigin);
        if (endpoint.hostname !== '127.0.0.1' || endpoint.protocol !== 'http:') return -2;
        const response = await fetch(endpoint, {
          credentials: 'omit', signal,
        });
        return response.ok ? Number(await response.text()) : -2;
      }
      case 5: {
        const ws = new WebSocket(location.origin.replace(/^http/, 'ws') + '/echo');
        try {
          return await new Promise((resolve, reject) => {
            ws.onopen = () => ws.send(String(input));
            ws.onmessage = event => resolve(Number(event.data));
            ws.onerror = () => reject(new Error('socket failed'));
            ws.onclose = () => reject(new Error('socket closed'));
            signal.addEventListener('abort', () => reject(signal.reason), { once: true });
          });
        } finally {
          ws.close();
        }
      }
      case 7: return grantedPorts(navigator.serial);
      case 6: {
        const worker = new Worker('/worker.js');
        try {
          return await new Promise((resolve, reject) => {
            worker.onmessage = event => resolve(event.data);
            worker.onerror = reject;
            signal.addEventListener('abort', () => reject(signal.reason), { once: true });
            worker.postMessage(input);
          });
        } finally {
          worker.terminate();
        }
      }
    }
  }

  function start(operation, input) {
    if (operation < 1 || operation > 7 || (operation === 6 && typeof Worker !== 'function')
        || (operation === 7 && !navigator.serial)
        || (operation === 5 && typeof WebSocket !== 'function')
        || ([2, 3, 4].includes(operation) && typeof fetch !== 'function')) return -1;
    const handle = ++sequence;
    const controller = new AbortController();
    resources.set(handle, controller);
    Promise.resolve().then(() => perform(operation, input, controller.signal))
      .catch(() => controller.signal.aborted ? -3 : -2)
      .then(result => {
        resources.delete(handle);
        settle(getGuest().exports.completeHost(handle, result));
      });
    return handle;
  }

  return {
    imports: { start },
    request(operation, value) {
      if (resources.size) return Promise.reject(new Error('Request pending'));
      return new Promise((resolve, reject) => {
        settle = resolve;
        try {
          const immediate = getGuest().exports.requestHost(operation, value);
          if (!resources.size) resolve(immediate);
        } catch (error) { reject(error); }
      });
    },
    cancel() { for (const controller of resources.values()) controller.abort(); },
    active() { return resources.size; },
  };
}
