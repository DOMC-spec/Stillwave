#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
w=$(mktemp -d); trap 'rm -rf -- "$w"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -d "$w" app/src/main/java/io/domc/stillwave/SessionTimerPresentation.java tests/ui/SessionTimerPresentationTest.java
java -cp "$w" io.domc.stillwave.SessionTimerPresentationTest
