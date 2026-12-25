#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
o=$(mktemp -d)
trap 'rm -rf "$o"' EXIT
cp tests/adversarial/servicestubs.py "$o"
python3 tests/adversarial/v12/immersion_framework.py "$o"
python3 tests/adversarial/v13/view_framework.py "$o"
p=app/src/main/java/io/domc/stillwave
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$o/classes" $(find "$o/servicestubs" -name '*.java') "$p/ImmersionArt.java" "$p/ImmersionView.java" "$p/ResonanceField.java" "$p/ImmersionStyle.java" "$p/MixProfile.java" tests/ui/ReactiveViewProbe.java
java -Xmx40m -cp "$o/classes" io.domc.stillwave.ReactiveViewProbe
