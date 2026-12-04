#!/bin/bash
# Gate suite runner (harness reconstructed 2026-12-03, v1.43 — the
# suite itself is tools/ShellAllowlistTest.java, "compiled standalone
# against the live sources" per the version docs; through v1.42 the
# exact invocation was unrecorded and the re-run stayed owed).
# Compiles ALL app sources + the test against the SDK android.jar and
# the vendored libs (same classpath as app/build.sh), then runs the
# test's main on a plain JVM. The cases exercise pure-Java paths only
# (validators, plan logic, endpoint math, pill wording); android.jar
# stubs are never invoked. Exit code = the test's.
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_SDK_ROOT:-$HOME/workspace/meta-muse-widget/tools/sdk}"
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/custom-skills/local-rea/tools/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
LIB_CP="$(ls app/libs/*.jar | tr '\n' ':' | sed 's/:$//')"
javac -source 11 -target 11 \
  -cp "$SDK/platforms/android-35/android.jar:$LIB_CP" \
  -d "$OUT/classes" \
  $(find app/src -name '*.java') tools/ShellAllowlistTest.java 2>/dev/null
java -cp "$OUT/classes:$SDK/platforms/android-35/android.jar:$LIB_CP" ShellAllowlistTest
