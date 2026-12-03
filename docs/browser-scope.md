# Browser WebAssembly scope

The [frozen candidate matrix](browser-candidate-2.7.0-snapshot.md) records the final outcomes against this scope.

Every project deliverable targets **Guiced 2.7.0-SNAPSHOT**. Resolve timestamped Guiced artifacts or pin the exact 2.7.0-SNAPSHOT source revision for each fixture. Website and IDE support statements follow the frozen candidate for this same line.

The owner approved issue #4’s initial target and host boundaries on 3 December 2026. The first browser qualification target is **Google Chrome for Testing 159.0.8154.6 on Linux x86-64** (Playwright Chromium build 1255). Issue #6 requires this browser and an approved secondary browser to pass the same runnable fixture. The owner approved **Firefox 159.0 on Linux x86-64** (Playwright build 1572) as the secondary browser. Both engines passed the valid, missing and invalid module cases. [Browser qualification run](https://github.com/GuicedEE/guicedee-wasi-experiment/actions/runs/47203062672)

Ship a TeaVM Wasm GC module with its matching JavaScript runtime. Serve both from the fixture origin over loopback HTTP, with `application/wasm` for the module. The page loads the module and calls an exported Java method with a fixture input. Record the returned value, browser and compiler versions, module and loader hashes, and an unsuccessful load with the module withheld. The compiler pin and runnable fixture belong to #6. [TeaVM loader API](https://teavm.org/docs/wasm-gc-backend/loader.html)

Use the browser event loop and explicit imports for DOM, timers and network I/O. Browser fixtures use same-origin services except where the issue tests cross-origin behavior. Report a missing API, permission denial, timeout or cancellation from the calling client. Register services and reflective metadata at build time when required. Wasmtime command modules, WASI HTTP components, JVM services and browser tests of generated frontend assets each have their own execution evidence. [Standalone proof](standalone-wasi-proof.md) · [Inbound service proof](inbound-json-proof.md)

## Runtime roster

The unit of scope is the Maven subproject in the DevelopmentSuite `guicedee` profile. Paths below are relative to `GuicedEE/`. The final column names a prerequisite and the observable result required for the proposed browser subset. Every candidate still requires its own browser evidence. [Source roster at 57e3a64](https://github.com/GuicedEE/DevelopmentSuite/blob/57e3a641d600b6276b9ef68bdda7db172245b271/pom.xml#L62-L100)

| Subproject | Issue | Role | Fixture and acceptance boundary |
| --- | --- | --- | --- |
| `client` | #10 | Browser contracts | Compile actual interfaces and a registered service. Check lookup, managed startup and shutdown. |
| `inject` | #11 | Browser subset | Supply AOT metadata. Exercise real Guice injection, providers, singleton and custom scope, including cleanup after failure. |
| `vertx` | #12 | Browser bridge | Map callbacks and timers to the browser event loop. Check order and cancellation. Server sockets and Vert.x deployment stay in the JVM. |
| `cerial` | #13 | Web Serial bridge | Use a permitted device or controlled fixture. Exercise feature detection, user permission and denied access. Native serial drivers stay on the host. |
| `cdi` | #14 | Browser subset | Register a bean explicitly. Verify injection, scope and destruction through the supported CDI API. |
| `config` | #15 | Browser subset | Supply an explicit page configuration. Assert default and runtime override precedence. |
| `kotlin` | #16 | Build parent and candidate runtime | Exercise resume, cancel and cleanup with a browser dispatcher in the runtime child. Qualify Mutiny adapters only when linked. The Vert.x coroutine wrapper targets host Vert.x and the basic example is a fixture. |
| `representations/json` | #17 | Browser codec | Supply DTO metadata. Compare DTO and generic list round trips with JVM output, including recovery after malformed input. |
| `fault-tolerance` | #18 | Browser subset | Give Fetch a failing endpoint. Check bounded attempts, timeout, cancellation and cleanup. |
| `runtime-autoconfigure` | #19 | Build selection and browser config | Generate an explicit feature list and check override precedence against fixture defaults. |
| `representations/xml` | #20 | Browser codec candidate | Use a small XML fixture and a parser with external entities disabled. Compare round trip and invalid input handling. |
| `representations/excel` | #21 | Browser feasibility | Read a small workbook from browser-supplied bytes. If the POI path cannot compile, record the failing dependency and exercise a JVM conversion endpoint. |
| `rest` | #22 | Browser contracts, JVM routing | Compile shared request and DTO types. Exercise the contract against a JVM resource. |
| `web` | #23 | Browser bridge, JVM asset host | Serve a fixture asset and exercise the loader and a DOM update from the module. |
| `rest-client` | #24 | Fetch bridge | Exercise the typed contract against a JSON fixture, including headers, cancellation and HTTP and parse errors. |
| `websockets` | #25 | WebSocket bridge | Use a loopback server. Check frames, errors, reconnect and clean close in the browser. |
| `graphql` | #26 | Browser client, JVM schema | Send a typed Fetch query with variables. Decode success and a GraphQL error envelope. |
| `jwt` | #27 | Browser presentation, JVM authority | Use a fixture credential to display claims. Have the server verify the token and reject an invalid one. |
| `openapi` | #28 | Browser contract, host generation | Load a fixture specification and call an operation through its generated client contract. |
| `service-registry` | #29 | Browser subset | Supply browser-visible logical names. Check resolution, override and unknown service. |
| `telemetry` | #30 | Browser bridge | Emit timing to a fixture collector. Check consent, payload and collector failure. |
| `health` | #31 | Browser client, JVM probes | Toggle fixture readiness and disconnect it. Render ready, failed and unavailable states. |
| `swagger-ui` | #34 | Browser assets, JVM document | Load a real document in the UI and execute a permitted fixture request. Identify the Wasm interaction separately. |
| `service-discovery` | #35 | JVM discovery, browser client | Resolve through a scoped backend. Check allowed and denied origins, isolation and a failed lookup. |
| `metrics` | #36 | Browser counters, JVM monitoring | Increment a fixture counter and observe it, or document the JVM-only collector with an actual dependency check. |
| `consul-service-resolver` | #38 | JVM resolver, browser client | Resolve an authorized name through the backend. Check denial and unknown names. Keep cluster credentials in the service. |
| `consul` | #38 | JVM service | The backend owns registration, health checks and KV access. Expose only the scoped resolver fixture. |
| `persistence` | — | JVM service | Hibernate sessions, database connections and transactions run behind the application API. |
| `hazelcast` | — | JVM service | Cluster membership and distributed state run in JVM members. |
| `ibmmq` | — | JVM connector | The service owns the queue manager connection and credentials. |
| `rabbitmq` | — | JVM connector | AMQP channels and acknowledgements run in the service. |
| `kafka` | — | JVM connector | Kafka producers, consumer groups and offsets run in the service. |
| `mailclient` | — | JVM connector | SMTP connections and credentials stay in the service. |
| `webservices` | — | JVM service | Apache CXF and its inbound SOAP transport run in Vert.x. |
| `native-image` | — | Native build input | GraalVM reflection and interception registration apply during native-image construction. |

## Additional board fixtures and build inputs

| Scope | Issue | Fixture or role |
| --- | --- | --- |
| `GuicedEE/mcp` | #32 | Excluded from the 2.7.0-SNAPSHOT delivery by owner decision on 4 December 2026. |
| Plain JWebMP and Bootstrap | #33 | Compare HTML/CSS with JVM output and check a Wasm-backed DOM interaction. Independently exercise badge styling and collapse with the approved Bootstrap 5.3.8 assets in a fresh public fixture. |
| JWebMP Angular | #37 | Generate source for the approved public fixture and run Angular 22.2.6 AOT with CLI 22.2.7 and TypeScript 6.0.3 on the build host. In the browser, exercise a UI action that calls the loaded Wasm module and assert its result. |
| Parent POMs, BOMs, Maven plugins and native packagers | — | Build metadata and tooling. Record resolved runtime dependencies separately for each candidate. |
| DevSuite services wrappers, examples, TCKs, websites and IDE tooling | — | Attribute wrappers linked by a candidate to that fixture's classpath. Examples and TCKs supply reference behavior. Documentation, site delivery and IDE integration have separate project issues. |

The approved initial scope keeps database, broker, SMTP, cluster and inbound-server operations on the JVM and native-image and BOM tooling at build time. Browser qualification and any expansion of support require the component’s own fixture and run evidence.
