#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$out" app/src/main/java/io/domc/stillwave/MixCollection.java tests/ui/MixCollectionTest.java
java -cp "$out" io.domc.stillwave.MixCollectionTest
