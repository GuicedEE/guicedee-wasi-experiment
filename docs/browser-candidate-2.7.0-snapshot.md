# Guiced 2.7.0-SNAPSHOT browser support matrix

Chrome for Testing **159.0.8154.6** and Firefox **159.0** passed the same browser suite on Linux x86-64 at revision `7358a2e2644aca284162d7d89b14cf6ad49c8cf0`. Both engines instantiated the Wasm module and exercised Java, browser APIs and the fixture services. All Guiced inputs use the 2.7.0-SNAPSHOT line, pinned by timestamp and JAR SHA-256. [Frozen source](https://github.com/GuicedEE/guicedee-wasi-experiment/tree/7358a2e2644aca284162d7d89b14cf6ad49c8cf0) · [Hosted result and Playwright traces](https://github.com/GuicedEE/guicedee-wasi-experiment/actions/runs/47216452532) · [Dependency checksums](https://github.com/GuicedEE/guicedee-wasi-experiment/blob/7358a2e2644aca284162d7d89b14cf6ad49c8cf0/browser/guiced-inputs.sha256)

## Reproduction and build identity

The Ubuntu 24.04 run used Temurin 25.0.5+8, Maven 4.0.0-rc-7, Node 24.22.1, Playwright 1.65.2 and TeaVM 0.16.0 for browser Wasm GC. The standalone rendering comparison used TeaVM 0.13.0 and Wasmtime 50.0.1. Build from the frozen revision using the following commands. [Build script](https://github.com/GuicedEE/guicedee-wasi-experiment/blob/7358a2e2644aca284162d7d89b14cf6ad49c8cf0/browser/build.sh) · [Hosted workflow](https://github.com/GuicedEE/guicedee-wasi-experiment/blob/7358a2e2644aca284162d7d89b14cf6ad49c8cf0/.github/workflows/browser-probes.yml)

```sh
git checkout 7358a2e2644aca284162d7d89b14cf6ad49c8cf0
./browser/build.sh
cd browser
npm ci
npx --no-install playwright install --with-deps chromium firefox
npm test
```

| Hosted output | SHA-256 |
| --- | --- |
| `target/bundle/fixture.wasm` | `780a98ce8f68324e0f295961ff9456084a036730526c1792bc5953f0f20b6ccf` |
| `target/bundle/scopes.wasm` | `d08d91e94241b4c4a7ebb694106684d4a265d1dea65a440bf02c8c7687d894d2` |
| `target/bundle/fixture.wasm-runtime.js` | `4fa1e0e0d686cc6e0a0d111e606cb876f7168bd695d9e3d639e7d5684453089b` |
| `target/bundle/readiness.js` | `247df9fa8c2ced1fd8772e9b4563fae9b289abae6d1ccf70fef895c30fd9de4f` |
| `render/target/render.wasm` | `4da05fab17a894e45361d572d19adb4c9d3041d5772e57b1122664bb42ff59c7` |
| `render/target/generated/component.ts` | `82418f95770dc12ae4982cb1646df985ae2a8955e58dfb93914d4109ea9a1b1e` |

The [hosted artifact](https://github.com/GuicedEE/guicedee-wasi-experiment/actions/runs/47216452532/artifacts/15778508431) includes the compiled Angular application, module bytes, build identity, results and browser traces. GitHub records archive SHA-256 `eb76a63527455b9dbf09e9e4de4f9b9656da667b528dfd1d47775bb341bbfa50`. The [committed local observations](https://github.com/GuicedEE/guicedee-wasi-experiment/blob/7358a2e2644aca284162d7d89b14cf6ad49c8cf0/browser/evidence/core-components.json) provide a durable per-engine comparison. The local and hosted builds record their own binary identities.

## Qualified components

Each row describes the behavior exercised in both browsers. Browser Wasm uses a JavaScript host for browser APIs. The [fixture guide](https://github.com/GuicedEE/guicedee-wasi-experiment/blob/7358a2e2644aca284162d7d89b14cf6ad49c8cf0/browser/README.md) describes the input and failure cases in detail.

| Issue and component | Execution and observed boundary |
| --- | --- |
| [#6 Loader](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/6) | Browser Wasm GC loads and calls Java. Missing or invalid binaries surface a page error. |
| [#7 Host bridge](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/7) | The page owns the DOM, Fetch, WebSocket and worker. Missing imports, CORS rejection, cancellation and stale handles exercise error paths. |
| [#8 AOT metadata](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/8) | Wasm invokes an explicitly registered method and discovers a service provider. Missing resources, methods and classes exercise lookup limits. |
| [#10 Client](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/10) | Wasm starts and destroys an explicitly registered service, checks duplicates, missing entries and idempotent shutdown. |
| [#11 Injection](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/11) | The browser runs real Guice constructor, provider, singleton and custom scope checks. Browser coverage is synchronous. Thread interruption belongs to the standalone comparison. |
| [#12 Vert.x](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/12) | Wasm uses a Vert.x callback with a page microtask and timer. The page cancels a timer. Netty and deployment run on the JVM. |
| [#13 Cerial](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/13) | Wasm parses a baud rate. The page tests Web Serial enumeration, absent API and denied chooser without a user gesture. Physical transfers require separate hardware qualification. |
| [#14 CDI](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/14) | Wasm recognizes published CDI annotation providers and manages one registered bean through injection, reuse and destruction. |
| [#15 MicroProfile Config](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/15) | Wasm resolves an explicit page override and annotation default, rejects malformed input and recovers. |
| [#16 Kotlin](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/16) | A page dispatcher resumes or cancels a real coroutine job. The browser checks cleanup and late completion. The production Vert.x dispatcher and Mutiny adapters run on the JVM. |
| [#17 JSON](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/17) | A bounded Wasm codec round-trips a DTO and a typed list against JVM Jackson output. The browser rejects malformed or wrong-shaped input. |
| [#18 Fault Tolerance](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/18) | The browser retries transient HTTP 503, stops on 400, aborts a timeout and propagates cancellation. |
| [#19 Runtime Autoconfigure](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/19) | Wasm reads a build-selected profile, accepts a page path and rejects an external URL. Cloud discovery stays on the JVM. |
| [#20 XML](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/20) | The page parses and serializes a bounded text element with the Guiced policy. DTD, malformed, nested and oversized inputs fail. |
| [#21 Excel](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/21) | The browser supplies an XLSX file to the JVM Guiced ExcelReader. Valid cells round-trip and a malformed upload returns 422. |
| [#22 REST contracts](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/22) | Wasm and JVM compile the same annotated contract and DTO. The JVM registers the POST route. |
| [#23 Web](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/23) | Vert.x serves the Wasm and matching loader. The browser instantiates the module, updates the DOM and checks missing assets. |
| [#24 REST Client](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/24) | Wasm supplies request metadata and the DTO codec. Fetch carries headers and JSON, reports HTTP and decoding errors and cancels a slow request. |
| [#25 WebSockets](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/25) | After an error close, the browser reconnects, sends binary data, receives its echo and closes normally. |
| [#26 GraphQL](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/26) | The JVM runs the schema. The browser submits variables, decodes a typed result in Wasm and observes validation errors. |
| [#27 JWT](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/27) | The JVM issues and verifies the fixture credential. The browser displays one authorized claim through an HttpOnly-cookie session. A request without credentials returns 401. |
| [#28 OpenAPI](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/28) | The host selects the document and generates a client. Both browsers invoke its readiness operation. |
| [#29 Service Registry](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/29) | Wasm maps an approved service name to a page path, admits a local override and rejects unknown names or an external URL. |
| [#30 Telemetry](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/30) | The page honors consent and sends a bounded timing event. Tests cover missing collectors and rejected payload fields. |
| [#31 Health](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/31) | Both pages render JVM-reported UP (200), DOWN (503) and recovery. |
| [#32 MCP](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/32) | Excluded by owner decision. No compatibility claim. |
| [#33 JWebMP rendering](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/33) | JVM, standalone Wasmtime and browser Wasm produce identical fragments for five inputs. With Bootstrap 5.3.8 the adapted badge gains the primary color and pill styling, and collapse opens and closes. |
| [#34 Swagger UI](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/34) | The browser loads the real UI assets and document, then executes its readiness GET against the JVM. |
| [#35 Service Discovery](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/35) | The JVM provides a scoped public path. Empty and unknown services, private API access and another browser origin exercise the boundary. |
| [#36 Metrics](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/36) | The page and fixture collector count accepted observations and check opt-out and rejected fields. |
| [#37 JWebMP Angular](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/37) | The host generates component members and AOT-builds Angular 22.2.6 with CLI/build 22.2.7 and TypeScript 6.0.3. Two button clicks call Wasm and display 1, 2, 4. |
| [#38 Consul](https://github.com/GuicedEE/guicedee-wasi-experiment/issues/38) | The published JVM endpoint resolver uses a disposable Consul protocol fixture. The browser receives the scoped catalog path. Cluster credentials and registration belong to the service. |

## Portable and JVM comparisons

The independent 2.7.0-SNAPSHOT baseline passed seven probes. It records 14 JVM tests, 120 raw outbound requests, 150 typed outbound requests, 18 inbound wire requests, and the standalone Guice scope and metadata results. These receipts identify the WASI modules and their host. Browser support in this matrix comes from the two browser executions above. [Portable run records](portable-baseline-2.7.0-snapshot.json) · [Reproduction commands](portable-baseline.md)

Database access, broker connections, SMTP, clusters and inbound servers belong to the JVM. Native-image tooling and BOM resolution belong to the build host. The scope roster assigns these boundaries by module. Native deployments and JVM performance benchmarks have independent evidence. [Scope and module roster](browser-scope.md)
