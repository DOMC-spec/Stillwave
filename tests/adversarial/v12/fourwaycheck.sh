#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../../..}; d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
cp "$ROOT/tests/adversarial/stubs.py" "$d";python3 "$d/stubs.py"
pkg="$ROOT/app/src/main/java/io/domc/stillwave"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$d/classes" $(find "$d/stubs" -name '*.java') "$pkg"/{BalanceAxes,BalancePadLayout,BalancePresentation,BalanceMixerView,LayerLabels}.java FourWayProbe.java
java -Xmx40m -cp "$d/classes" io.domc.stillwave.FourWayProbe
