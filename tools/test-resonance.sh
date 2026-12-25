#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
o=$(mktemp -d)
trap 'rm -rf "$o"' EXIT
p=app/src/main/java/io/domc/stillwave
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$p/../../.." -d "$o" "$p/ImmersionArt.java" tests/ui/ResonanceTest.java
java -Djava.awt.headless=true -Xmx40m -cp "$o" io.domc.stillwave.ResonanceTest "$@"
