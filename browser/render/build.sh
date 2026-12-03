#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
maven=(./mvnw -B -ntp -s .mvn/experiment-settings.xml -Dmaven.repo.local="$PWD/.cache/m2" -f browser/render/pom.xml)
"${maven[@]}" clean install org.apache.maven.plugins:maven-dependency-plugin:3.11.0:build-classpath -Dmdep.outputFile=target/classpath.txt
"${maven[@]}" -Pstandalone-render process-classes
(cd .cache/m2 && sha256sum --check ../../browser/render/inputs.sha256)
render=browser/render/target
classpath="$render/classes:$(cat "$render/classpath.txt")"
java -cp "$classpath" com.guicedee.wasi.render.BadgeRenderer > "$render/jvm.txt"
wasmtime=$(python3 scripts/wasmtime_tool.py)
"$wasmtime" "$render/render.wasm" > "$render/wasi.txt"
cmp "$render/jvm.txt" "$render/wasi.txt"
java -cp "$classpath" com.guicedee.wasi.render.AngularSource "$render/generated/component.ts"
npm --prefix browser/render ci --no-audit --no-fund
npm --prefix browser/render run build
