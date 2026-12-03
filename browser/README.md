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
