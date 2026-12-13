#!/usr/bin/env bash
# Run after :app:assembleDebug. No downloads: use Gradle 8.11.1's matching
# Kotlin compiler and the same compiled classes as the Debug artifact.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${GRADLE_HOME:?Set GRADLE_HOME to the Gradle 8.11.1 installation}"
lib="$GRADLE_HOME/lib"
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
prod=app/build/tmp/kotlin-classes/debug
stdlib="$lib/kotlin-stdlib-2.0.20.jar"
test -d "$prod" && test -f "$stdlib" || { echo 'First assembleDebug with Gradle 8.11.1' >&2; exit 1; }
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
"$java" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -Xfriend-paths="$prod" -classpath "$prod:$stdlib" -d "$out" tools/*Smoke.kt
for file in tools/*Smoke.kt; do
    pkg=$(sed -n 's/^package \(.*\)$/\1./p' "$file")
    cls=$(basename "$file" .kt)
    "$java" -cp "$prod:$stdlib:$out" "${pkg}${cls}Kt"
    echo "$cls PASSED"
done
