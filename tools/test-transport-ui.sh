#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -d "$tmp" app/src/main/java/io/domc/stillwave/TransportPresentation.java tests/ui/TransportPresentationTest.java
java -cp "$tmp" io.domc.stillwave.TransportPresentationTest
