import { bootstrapApplication } from '@angular/platform-browser';
import { FixtureComponent } from '../target/generated/component';

interface Guest {
  instance: WebAssembly.Instance;
  exports: { main(args: string[]): void; twice(value: number): number };
}
declare global {
  interface Window {
    TeaVM: { wasmGC: { load(url: string, options: { installImports(imports: Record<string, unknown>): void }): Promise<Guest> } };
    guicedTwice(value: number): number;
  }
}
async function launch() {
  const guest = await window.TeaVM.wasmGC.load('/fixture.wasm', {
    installImports(imports) { imports['guicedHost'] = { start: () => -1 }; }
  });
  if (!(guest.instance instanceof WebAssembly.Instance)) throw new Error('Missing WebAssembly instance');
  guest.exports.main([]);
  window.guicedTwice = value => guest.exports.twice(value);
  await bootstrapApplication(FixtureComponent);
}
void launch();
