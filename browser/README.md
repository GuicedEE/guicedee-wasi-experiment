# Java 25 browser Wasm fixture

TeaVM 0.16.0 compiles the Java entry point and its exported `twice(int)` method to a Wasm GC module. Its matching loader runs in the page. A static loopback server supplies files on an ephemeral port. The page calls Java with 21 and the test calls the same export with 13, checks the actual WebAssembly instance, and observes the console marker from Java. A missing binary (404) and an invalid binary (200) each produce a visible failure and no guest instance.

Run from the repository root with JDK 25, Node.js 24.22.1, the Maven wrapper and Playwright's pinned Linux browser builds.

```sh
./browser/build.sh
cd browser
npm ci
npx --no-install playwright install chromium firefox
npm test
```

Use `playwright install --with-deps chromium firefox` on a fresh Ubuntu CI runner. The local run used Oracle JDK 25.0.5.1, Maven 4.0.0-rc-7, Node.js 24.22.1 and Playwright 1.65.2. Its browser versions, bundle hashes, console and network observations are in the [qualification record](evidence/core-components.json). Each run creates the module and runtime under `target/bundle/` and writes a result manifest and per-engine Playwright traces in `target/evidence/`. The verifier exits nonzero on assertion, launch or browser errors and closes its local server and browsers.

## Browser host bridge

The Wasm import `guicedHost.start(operation: i32, input: i32) -> i32` returns a positive request handle. Java allows one pending operation. The page owns the DOM, abort controller, socket and worker and calls the Wasm export `completeHost(handle, value)` on completion. Unknown operations, absent features and stale handles return −1. Network failure returns −2 and cancellation returns −3. This fixture reserves negative values for errors.

| Operation | Result in the two-browser fixture |
| --- | --- |
| 1 · DOM | Writes the supplied number to the page and reads it back. |
| 2–4 · Fetch | Reads 37 from a second loopback origin with CORS enabled. The browser rejects a response without an allow-origin header. An aborted slow request completes with −3. The endpoint receives neither the seeded cookie nor an authorization header. |
| 5 · WebSocket | Opens a browser socket to the echo fixture, exchanges text and closes it. |
| 6 · Worker | Posts a number to a dedicated browser worker, receives its incremented value and terminates the worker. |

The verifier withholds the import to exercise a failed instantiation. It also checks an unsupported operation, a stale callback and an empty request table after cancellation. Host checks run with the same build and test commands as the loader checks. The server binds ephemeral loopback ports and closes both listeners after the run.

## AOT metadata

The Java fixture registers one method on an explicit class token and one text resource through TeaVM's reflection and resource policies. Inside Wasm it invokes the registered method, reads its runtime annotation, checks that an unregistered method is inaccessible, reads the resource, and rejects an unknown class and a missing resource. Real Java ServiceLoader discovery deduplicates two entries for the same provider. Broad dynamic class discovery and dynamic proxies have separate compatibility requirements. The standalone Guice reflection backport runs on a different backend.

The two clean local builds of this fixture produced identical Wasm and loader hashes. The [browser observations](evidence/core-components.json) record the bundle identity and each engine's metadata results. Use the clean build and verification commands above for either run.

## Guiced runtime subsets

The Maven builds pin the published Guiced 2.7.0-SNAPSHOT artifacts for Client, Vert.x, Cerial, Guice and AOP Alliance by timestamp. The build verifies the SHA-256 of the resolved JAR bytes. The Vert.x callback API is 5.2.3. TeaVM 0.16.0 builds the browser fixture and a second Wasm GC module for Guice scopes. Both use the same loader. [Guiced snapshot repository](https://maven.guiced.net/snapshots/) · [Input checksums](guiced-inputs.sha256)

| Component | Browser behavior measured |
| --- | --- |
| Client | A registered service implements the actual startup, pre-destroy, enablement and ordering interfaces. The test checks startup, lookup, unknown and duplicate registrations, ownership and idempotent shutdown. Async Vert.x startup futures and full framework scanning are outside this fixture. |
| Injection | A browser loads `scopes.wasm` and runs Guice constructor injection, providers, singleton identity, custom scope, failed provision, cleanup with primary and suppressed failures, and successful subsequent requests. The browser entry point is outside the model scanned for reflection. Calling the standalone thread interruption test on this backend overflows the TeaVM fiber stack in both engines. The browser gate covers synchronous request lifetimes. |
| Vert.x | A Wasm callback uses the actual Vert.x Handler interface and Guiced event annotation to specify the timer delay. The browser records microtask and timer order and cancels a pending timer. JVM service deployment, event-bus routing and Netty sockets remain on the host. |
| CDI | The page registers one CDI `Contextual` bean. The published Guiced CDI injection-point and scope providers recognize its annotations. The page constructs it with an injected dependency, reuses its instance, invokes its lifecycle methods, releases the creational context once and rejects lookup after close. This fixture owns destruction and covers explicit registration. |
| MicroProfile Config | The Guiced config provider resolves a registered `@ConfigProperty` name. A SmallRye map-backed source receives an explicit page input. The guest applies the annotation default, accepts a valid override, ignores an unregistered key, rejects malformed values and recovers after the override is removed. |
| Runtime Autoconfigure | The build pins a `@CloudRuntimeOptions` page profile with host discovery disabled. The guest reads the configured health path, accepts an allowed page override and rejects an external URL. Cloud detection and registration run on the JVM. |
| Fault Tolerance | Wasm reads the Guiced retry and timeout options. The page retries transient HTTP 503 responses up to two times, stops on HTTP 400, aborts slow Fetch calls at the deadline and propagates caller cancellation. The loopback server verifies each request count. |
| Representations XML | A bounded `IXmlRepresentation` implementation uses the published DTD and external-entity policy defaults. The browser parses and serializes one text-only XML element, preserves escaped text, rejects malformed, nested, oversized and DTD-bearing documents and then accepts another valid item. |
| Representations Excel | The browser receives a small XLSX file, selects it in a file input and uploads it to a loopback JVM route. The published ExcelReader reads the text and numeric cells. A malformed upload returns 422. Apache POI and workbook parsing run on the JVM. |
| REST contracts and Web | The same annotated resource interface and DTO record compile for both hosts. The JVM registers the POST method with the Guiced REST method handler and the Guiced Web router SPI. The browser loads the real Wasm and loader from Vert.x, updates the DOM and checks the endpoint and missing assets. |
| REST Client | The Wasm module reads the published endpoint annotation, encodes the DTO, decodes the response and classifies HTTP errors through the Guiced client exception. Browser Fetch carries the JSON and fixture header and cancels a slow request. Both engines exercise unsupported media, missing routes and malformed responses. |
| WebSockets | A real socket closes with a server error (1011), reports it through the Guiced exception, reconnects and echoes a binary frame before a normal close. The text-frame control exercises the same loopback server. |
| GraphQL | A schema on the JVM executes a parameterized query at the Guiced GraphQL route. The browser decodes a typed DTO through Wasm and checks the validation error envelope for an invalid variable. |
| JWT | Vert.x issues and verifies a short-lived fixture JWT in an HttpOnly cookie. The JVM Guiced JWT adapter returns a single display claim, selected by its Guiced claim literal in Wasm. Fetch without credentials returns 401. |
| OpenAPI and Swagger UI | The JVM selects the checked-in OpenAPI document through the Guiced configuration SPI. The generated browser client reads its readiness operation. The real Guiced Swagger UI assets load that document and execute the permitted GET in each browser. |
| Service Registry, Discovery and Consul | Wasm projects a Guiced service entry to an allowed page path and checks overrides and unknown names. The JVM runs the Guiced endpoint resolver and Vert.x Consul client against a private loopback Consul health response. The browser sees only the public path. Empty results, unknown names, private API access and a different browser origin exercise the failure boundaries. |
| Telemetry and Metrics | Guiced options select a consent-controlled browser collector and a diagnostic count. It receives only event, elapsed milliseconds and count. The test checks opt-out, a missing collector, rejection of extra fields and the actual number of accepted observations. |
| Health | The page renders server-reported readiness. Both engines observe UP (200), DOWN (503) and recovery at the published Guiced health path. |
| JWebMP and Bootstrap | A fresh implementation of the JWebMP renderer SPI uses its HTML tag and Bootstrap enums. The JVM, Wasmtime and browser produce identical output for original, changed, empty, invalid and legacy cases. Stock Bootstrap 5.3.8 leaves the legacy badge transparent and the collapse closed. The adapter emits the 5.3 attributes and classes. Both engines observe the primary color, pill radius and open/close behavior. |
| JWebMP Angular | JWebMP ComponentConfiguration generates Angular imports, fields and methods from annotations. The host creates the standalone component and AOT-builds it with Angular 22.2.6, CLI/build 22.2.7 and TypeScript 6.0.3. The generated button calls a browser Wasm export twice and displays 1, 2, 4. The command compares repeated generation. The build host owns the project shell and Angular compiler. |
| Kotlin | Kotlin 2.4.21 compiles a suspending function with a real coroutine job, continuation and Vert.x result promise. The published Guiced `CoroutineCall` cancels the job. A browser microtask resumes one call and a timer cancels a second. Each path runs cleanup before the result settles and rejects a late completion. The dispatcher is page-owned. The production Vert.x dispatcher and Mutiny adapters have a JVM boundary. |
| Representations JSON | A bounded implementation of the published `IJsonCodec` reads and writes one immutable DTO and a parameterized list using Gson's strict tree reader and Guiced's `StringToBoolean` converter. Both browsers reproduce Jackson JVM output byte for byte, reject malformed and wrong-shaped input and recover. The browser codec supports explicit DTOs and lists. The application-wide Jackson binder stays on the JVM. |
| Cerial | Wasm parses a baud rate through the published Cerial enum. A fresh browser context enumerates previously granted ports. With serial permissions disabled, Chromium rejected enumeration and Firefox returned an empty list. An explicit feature-detection case checks an absent API. Both engines reject a chooser request without user activation. The fixture uses zero device grants and does not transfer physical serial data. |

The [component results](evidence/core-components.json) identify both Wasm modules and contain the per-engine results. The two-browser CI archive contains their bytes and Playwright traces.
