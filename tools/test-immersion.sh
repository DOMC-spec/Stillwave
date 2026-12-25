#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base=app/src/main/java/io/domc/stillwave
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" "$base/ImmersionArt.java" tests/ui/ImmersionArtTest.java
java -Djava.awt.headless=true -ea -cp "$out" io.domc.stillwave.ImmersionArtTest "$@"
