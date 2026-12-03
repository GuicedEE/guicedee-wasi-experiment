#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
maven=(./mvnw -B -ntp -s .mvn/experiment-settings.xml -Dmaven.repo.local="$PWD/.cache/m2")
./browser/render/build.sh
"${maven[@]}" -f browser/contracts/pom.xml clean install
"${maven[@]}" -f browser/backend/pom.xml clean compile org.apache.maven.plugins:maven-dependency-plugin:3.11.0:build-classpath \
  -Dmdep.outputFile=target/classpath.txt
(cd .cache/m2 && sha256sum --check ../../browser/backend/guiced-inputs.sha256)
"${maven[@]}" -f browser/pom.xml clean process-classes
"${maven[@]}" -f browser/pom.xml org.codehaus.mojo:exec-maven-plugin:3.6.3:java \
  -Dexec.mainClass=com.guicedee.wasi.browser.JvmJsonReference -Dexec.args="$PWD/browser/target/json-reference.json"
for module in classlib compatibility metadata; do
  "${maven[@]}" -f "$module/pom.xml" -DskipTests install
done
"${maven[@]}" clean test
"${maven[@]}" -Pwasi,guice-compat,classlib-compat,metadata-compat -DskipTests \
  -Dteavm.version=0.16.0 -Dprobe.mainClass=com.guicedee.wasi.browser.GuiceScopeEntry \
  -Dprobe.targetType=WEBASSEMBLY_GC -Dprobe.outputDirectory="$PWD/browser/target/bundle" \
  -Dprobe.targetFileName=scopes.wasm process-classes
(cd .cache/m2 && sha256sum --check ../../browser/guiced-inputs.sha256)
node browser/generate-openapi-client.mjs
