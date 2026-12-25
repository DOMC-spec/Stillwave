#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../../..}; d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$d" "$ROOT/app/src/main/java/io/domc/stillwave/EndlessScore.java" LongScoreProbe.java
java -Xmx32m -cp "$d" io.domc.stillwave.LongScoreProbe
