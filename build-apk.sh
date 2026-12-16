#!/usr/bin/env bash
# Rebuilds the debug APK using the project-local toolchain and copies it to the repo root.
set -e
cd "$(dirname "$0")"

export JAVA_HOME="${JAVA_HOME:-$(ls -d "$(pwd)"/.toolchain/jdk-17* 2>/dev/null | head -n 1)}"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew assembleFullDebug --console=plain

cp app/build/outputs/apk/full/debug/app-full-debug.apk ./AutoSpanish-debug.apk
echo "APK ready: $(pwd)/AutoSpanish-debug.apk"
