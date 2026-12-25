#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../../..}; d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
cp "$ROOT/tests/adversarial/servicestubs.py" "$d"
python3 immersion_framework.py "$d"; p="$d/servicestubs"; pkg="$ROOT/app/src/main/java/io/domc/stillwave"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$ROOT/app/src/main/java" -d "$d/classes" $(find "$p" -name '*.java') "$pkg"/{ImmersionView,ImmersionArt,MixProfile}.java ImmersionProbe.java
java -Xmx40m -cp "$d/classes" io.domc.stillwave.ImmersionProbe
