# GuicedEE WASI experiment

Java 25 fixtures for Guiced browser WebAssembly and standalone WASI. The [Guiced 2.7.0-SNAPSHOT support matrix](docs/browser-candidate-2.7.0-snapshot.md) lists the qualified browser components, standalone Guice probes, JVM comparisons, hosted hashes and reproduction commands.

**Current result.** The TeaVM 0.16 C → wasi-sdk route runs the real Guice
constructor, provider, singleton, scope and registered method-interception probes in Wasmtime with Guiced **2.7.0-SNAPSHOT**. Two separate WASI HTTP components
exercise raw outbound requests and a Guice-injected Jackson DTO client against
a loopback fixture. See the [standalone proof and clean-build instructions](docs/standalone-wasi-proof.md).
A separate [inbound JSON reactor](docs/inbound-json-proof.md) exercises one
bounded Guice-injected route behind WASI HTTP.

The [class-library continuation](docs/classlib-compatibility.md),
[C/WASI experiment](docs/c-wasi-compatibility.md), and
[original baseline](docs/results-2026-11-15.md) record the earlier gates.
The [Native Image assessment](docs/native-image-route.md) covers the executable,
Web Image, and LLVM-intermediate alternatives.

## Gates

| Probe | What it verifies | What it does not establish |
| --- | --- | --- |
| `jvm` | JVM checks for injection, scopes, reflection, concurrency, and selected DTO bindings | WASI compatibility |
| `c-guice-metadata` | Real Guice constructor injection through the reflection and metadata profile | Interception or framework bootstrap |
| `c-guice-scopes` | Guice providers, singleton and request scope, failure cleanup, and cooperative request isolation | Host-parallel scheduling or Vert.x scopes |
| `c-http` | Raw WASI HTTP component with loopback wire verification and resource controls | Inbound HTTP or Guice request handling |
| `c-typed-http` | Guice-injected Jackson 3 DTO client in a separate outbound component | Production reactive REST client or unrestricted Jackson |
| `baseline` | Java 25 bytecode compiles to WASI and runs in Wasmtime: allocation, collections, exceptions and stdout | HTTP/component interfaces or Guice |
| `guice-minimal` | A Wasmtime command constructs the service through Guice on the maintained C backend | Full Guice functionality |
| `guice` | Guice constructs a service through a provider, reuses a singleton, isolates request scopes and intercepts a registered method across two injectors | Full GuicedEE bootstrap, Vert.x CallScoper or integrations |
| `c-baseline` | Original Java probe through TeaVM 0.16 C + wasi-sdk | Guice or HTTP |
| `c-runtime` | Heap growth/GC, independent array clones and a cooperative timer | OS threads or general scheduler compatibility |
| `c-reflection` | Reflective constructor/method invocation, constructor annotations and generic field metadata | Complete JDK reflection or Guice |
| `c-guice-minimal` | The original C constructor-injection gate uses the same pinned compatibility stack as `guice-minimal` | Full framework compatibility |
| `c-guice-compat` | Constructor injection plus reflective invocation, generic metadata and exception checks in the same module | Interception in the reflection-only profile |
| `c-concurrency` | FIFO queue/iterator behavior, identity CAS/retry, owner-aware reentrant locking across cooperative threads, and explicit unsupported-operation checks | Shared-memory threads, blocking contention or conditions |
| `c-guice-classlib` | Constructor injection, FIFO queues, atomic updates, cooperative locking and unsupported locking operations in the same module | Full Guice, HTTP or complete JDK concurrency |

Each gate returns nonzero on compilation failure, runtime failure, timeout, or missing success output.
The workflow keeps failed gates red and uploads their logs. A working baseline must not mask a failed Guice probe.

## Reproduce

Run the commands below from the repository root. Each Guice command independently builds the required compiler extensions and checks the Guice and AOP Alliance JAR hashes against the [pinned 2.7.0-SNAPSHOT inputs](docs/portable-baseline-2.7.0-snapshot.json). On Linux, the qualification run used a 32 MiB soft stack limit (`ulimit -s 32768`).

Requires JDK 25 and Python 3.12+ on x86-64 Windows or Linux. The Maven wrapper downloads Maven 4.0.0-rc-7.
The script downloads Wasmtime 50.0.1 into `.tools` and checks the official release archive SHA-256.
Set `WASMTIME` to use another local executable; its actual version is captured in the evidence.

```text
python scripts/run_probe.py jvm
python scripts/run_probe.py baseline
python scripts/run_probe.py guice-minimal
python scripts/run_probe.py guice
python scripts/run_probe.py c-baseline
python scripts/run_probe.py c-runtime
python scripts/run_probe.py c-reflection
python scripts/run_probe.py c-guice-minimal
python scripts/run_probe.py c-guice-compat
python scripts/run_probe.py c-concurrency
python scripts/run_probe.py c-guice-classlib
```

Logs and machine-readable results are under `target/evidence/<probe>`; Wasm output is under `target/wasi/<probe>`.
C-route output is under `target/c/<probe>`; its pinned, checksum-verified wasi-sdk 34 is downloaded into `.tools`.
The SDK download is approximately 619 MB on Windows or 192 MB on Linux. Set `WASI_SDK_PATH` for an existing SDK.
Dependencies resolve from Maven Central and the Guiced snapshot repository through an isolated `.cache/m2` repository and checked-in settings,
so locally modified DevSuite artifacts and personal Maven repository settings cannot silently influence the baseline.

The direct TeaVM 0.13 baseline uses this compiler command.

```text
./mvnw -B -ntp -s .mvn/experiment-settings.xml -gs .mvn/experiment-settings.xml -Dmaven.repo.local=.cache/m2 -Pwasi -DskipTests -Dprobe=baseline -Dprobe.mainClass=com.guicedee.wasi.experiment.BaselineProbe process-classes
```

Use `mvnw.cmd` on Windows. For the full Guice gate run `python scripts/run_probe.py guice`. The build JVM uses the pinned Guice enhancer emitter to generate the subclass for `GuiceProbe.Service.value()`. The WASI command calls its constructor and super-method trampolines directly. Guice selects the interceptors at runtime and supplies each instance’s callbacks. Additional intercepted types and methods require build-time registration.

## Deliberate boundaries

- The Guice command probes use `guiced.net.services:guice` and `aopalliance-core` from 2.7.0-SNAPSHOT, both pinned to `2.7.0-20261129.185613-6`.
- The plain `baseline` retains TeaVM 0.13.0 direct WASI. All five standalone Guice gates use TeaVM 0.16.0 C output, compiler backport revision 2 and wasi-sdk 34. Wasmtime runs the resulting command modules without a JavaScript host.
- The small explicit request scope tests Guice's `Scope` API. It is not a substitute for GuicedEE's Vert.x-backed `CallScoper`.
- The Guice probes emit WASI command modules. The outbound probes emit WASI HTTP components and use native loopback fixtures.
- Maven 4, Java 25, GuicedEE BOM, separate JPMS main/test modules, and test package conventions follow the GuicedEE Creator skill. Its full-framework bootstrap check is deliberately inapplicable here: these substrate probes must not start Vert.x through `GuiceApplication` before the compiler/Guice gates have been assessed.
- No existing framework source, repository, submodule registration, release workflow or default Maven plugin version is changed.

## Upstream references

- [TeaVM 0.13 Java 25 support](https://teavm.org/docs/release-notes/0.13.0.html)
- [TeaVM 0.13 compiler targets](https://github.com/konsoletyper/teavm/blob/0.13.0/tools/core/src/main/java/org/teavm/tooling/TeaVMTargetType.java)
- [GraalVM Web Image: JavaScript runtime requirement](https://www.graalvm.org/dev/reference-manual/web-image/)
- [Wasmtime release and archive checksums](https://github.com/bytecodealliance/wasmtime/releases/tag/v50.0.1)
- [WASI components and HTTP worlds](https://component-model.bytecodealliance.org/running-components/wasmtime.html)
