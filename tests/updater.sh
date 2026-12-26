#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT
javac -d "$out" android/src/com/lordniranth/miningpuzzle/Updater.java tests/UpdaterTest.java
java -cp "$out" com.lordniranth.miningpuzzle.UpdaterTest
