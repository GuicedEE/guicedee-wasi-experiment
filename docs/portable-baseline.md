# Portable baseline at 450446b

On 3 December 2026, a fresh Linux x86-64 worktree built the portable controls from [450446b67780bc944842ebb0a15e75fbfd5ff5d9](https://github.com/GuicedEE/guicedee-wasi-experiment/commit/450446b67780bc944842ebb0a15e75fbfd5ff5d9). The Guice probes use the published `com.guicedee.modules.services:guice:2.5.1`. The JVM, standalone command and WASI HTTP component runs below identify what executed in each host. Browser qualification begins with a page that loads the candidate Wasm and exercises an export in that browser.

## Reproduce the standalone run

Use Bash on Linux x86-64 with Oracle JDK 25.0.5.1+4, Python 3.15.2 and a fresh directory. The wrapper selects Maven 4.0.0-rc-7. The direct WASI compiler is TeaVM 0.13.0. The C route uses TeaVM 0.16.0, wasi-sdk 34 and Wasmtime 50.0.1. Real Guice uses compiler backport revision 2, and the typed client and inbound reactor use revision 3 plus the checked Jackson profile. [Standalone toolchain](standalone-wasi-proof.md) · [Inbound fixture](inbound-json-proof.md)

```bash
set -eu
revision=450446b67780bc944842ebb0a15e75fbfd5ff5d9
run_dir=$(mktemp -d)
git archive "$revision" | tar -xf - -C "$run_dir"
cd "$run_dir"
unset MAVEN_ARGS MAVEN_OPTS WASMTIME WASI_SDK_PATH MVNW_REPOURL
ulimit -Ss 32768
for probe in jvm baseline c-http c-guice-metadata c-guice-scopes c-typed-http c-inbound-json; do
  python3 scripts/run_probe.py "$probe"
done
```

Maven started with an empty worktree-local dependency cache. The local run reused copies of the pinned Linux release archives, WIT archive and command adapter in `.tools`. The runners verified their checksums and extracted the tools. From an empty directory the same runners download the pins. The HTTP fixtures use loopback. Results, runtime logs and request observations are under `target/evidence/<probe>/`. The [run manifest](portable-baseline-2026-12-03.json) records gate results, Wasm identities, tool and dependency hashes, and the CI comparisons.

## Results from the fresh worktree

| Probe | Execution | Observed result |
| --- | --- | --- |
| `jvm` | JVM | All 14 tests passed. |
| `baseline` | Wasmtime command | The sum and exception checks passed. The 329,422-byte module matched the published SHA-256. |
| `c-http` | Wasmtime outbound HTTP component | 129 calls, including 120 verified requests and nine refused connections. The component matched the published SHA-256. |
| `c-guice-metadata` | Wasmtime command | The real Guice constructor-injection marker was emitted. |
| `c-guice-scopes` | Wasmtime command | All five checkpoints passed for providers, singleton, request scope, failure cleanup and cooperative isolation. |
| `c-typed-http` | Wasmtime outbound HTTP component | The loopback server verified 150 requests. Both intentional resource leaks exhausted their limits, as they also did for raw HTTP. |
| `c-inbound-json` | Wasmtime inbound HTTP reactor | All 18 wire checks passed, including a successful dispatch after rejected inputs. |

## Published controls

The unmodified Guice probes and the patched Guice probes exercise different compiler paths. The [CI run at the same source revision](https://github.com/GuicedEE/guicedee-wasi-experiment/actions/runs/44818891217) ran all eleven jobs in its legacy matrix. Its six passing jobs were `jvm`, `baseline`, `c-baseline`, `c-runtime`, `c-reflection` and `c-concurrency`.

| CI probe | Where it stopped | Lines in missing-API report |
| --- | --- | ---: |
| `guice-minimal` and `guice` | TeaVM 0.13 WASI compilation | 38 each |
| `c-guice-minimal` | Stock TeaVM C compilation | 35 |
| `c-guice-compat` | Reflection profile, Java to C | 27 |
| `c-guice-classlib` | Reflection and class library profiles, Java to C | 11 |

All five failures precede Wasmtime execution. The standalone metadata and scope probes add the compiler backport and metadata required for real constructor injection. The experiment's CI uploads each failing probe's diagnostics alongside the successful artifacts. Retrieve the exact bundle with `gh run download 44818891217 -R GuicedEE/guicedee-wasi-experiment -D target/upstream-ci`.

## Unpublished prototype handoff

The original working copy has an overlay on `5bad0752cf6c2afe4b893f248448cd9d9aceabd3`. The published standalone and inbound source pins supersede that checkout for the controls above. The following observations come from saved local manifests. Reproducing them requires the corresponding fixture source, compiler revision and locked inputs in a separate worktree.

| Fixture and owner handoff | Execution mode and recorded outcome | Prerequisite for the component issue |
| --- | --- | --- |
| Reflection, scopes and coroutine diagnostics (#8, #11, #16) | Standalone Wasmtime and compiler controls. Patched future, coroutine, metadata and GC cases have passing records alongside failed stock or earlier-revision controls. | Pin the exact compatibility sources and backport revision for the case. Exercise metadata and cancellation in the browser event loop. |
| Typed REST, redirects and TLS (#24) | JVM Vert.x client compared with a Wasmtime guest and host-provided HTTP/TLS. Local runs include private-trust and credential-rotation fixtures. | Identify the client revision, DTO profile and transport. Exercise browser Fetch, cancellation and browser-controlled TLS. |
| JWebMP and Bootstrap (#33) | JVM and Wasmtime render HTML/CSS. A separate browser fixture consumes the emitted assets. The Bootstrap 5.3.8 controls pass, while the generated badge colors/pill and collapse open/close checks fail. | Obtain the render input lock and fixture sources. Recheck the markup with those assets and call a browser-loaded Wasm export. |
| Angular (#37) | JVM and Wasmtime generate source. The host compiled TypeScript and Angular AOT, and Chromium exercised the generated application. The component manifest passes. The top-level migrated 2.6.0 project manifest records FAIL before a guest result. | Pin the component and project runs independently, including the generator, local Maven input lock and host toolchain. Verify a UI action backed by a browser-loaded module. |

For a handoff, retain the original result manifest, input hashes, compiler profile and success or failure logs together. The published [Wasm research teaser](https://github.com/GuicedEE/wasm-website-teaser/blob/dd5d62c00724abd6ad78de86b3b65a713c00fe4e/README.md) is a host-generated Angular preview. Browser runtime qualification belongs to the component fixtures.
