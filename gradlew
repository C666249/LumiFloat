#!/bin/sh
# Offline-friendly Gradle launcher. The official wrapper JAR can be generated
# using `gradle wrapper --gradle-version 8.11.1` once Gradle is installed.
set -e
DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
if [ -f "$DIR/gradle/wrapper/gradle-wrapper.jar" ]; then
    exec java -classpath "$DIR/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"
fi
if command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
fi
echo 'Gradle wrapper jar is not bundled in this offline source candidate.' >&2
echo 'Use GitHub Actions or install Gradle 8.11.1 and run: gradle wrapper --gradle-version 8.11.1' >&2
exit 1
