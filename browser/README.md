# Java 25 browser Wasm fixture

TeaVM 0.16.0 compiles the Java entry point and its exported `twice(int)` method to a Wasm GC module. Its matching loader runs in the page. A static loopback server supplies files on an ephemeral port. The page calls Java with 21 and the test calls the same export with 13, checks the actual WebAssembly instance, and observes the console marker from Java. A missing binary (404) and an invalid binary (200) each produce a visible failure and no guest instance.

Run from the repository root with JDK 25, Node.js 24.22.1, the Maven wrapper and Playwright's pinned Linux browser builds.

```sh
./mvnw -B -ntp -s .mvn/experiment-settings.xml -Dmaven.repo.local=.cache/m2 -f browser/pom.xml clean process-classes
cd browser
npm ci
npx --no-install playwright install chromium firefox
npm test
```

Use `playwright install --with-deps chromium firefox` on a fresh Ubuntu CI runner. The local run used Oracle JDK 25.0.5.1, Maven 4.0.0-rc-7, Node.js 24.22.1 and Playwright 1.65.2. Its browser versions, bundle hashes, console and network observations are in the [qualification record](evidence/loader.json). Each run creates the module and runtime under `target/bundle/` and writes a result manifest and per-engine Playwright traces in `target/evidence/`. The verifier exits nonzero on assertion, launch or browser errors and closes its local server and browsers.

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

The two clean local builds of this fixture produced identical Wasm and loader hashes. The [browser observations](evidence/metadata.json) record the bundle identity and each engine's metadata results. Use the clean build and verification commands above for either run.
