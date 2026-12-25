#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
dest=${1:-build/sw15-immersion}
o=$(mktemp -d)
trap 'rm -rf "$o"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath app/src/main/java -d "$o" tests/ui/ImmersionArtTest.java tests/ui/ImmersionEditionPreview.java
mkdir -p "$o/cache"
XDG_CACHE_HOME="$o/cache" java -Xmx128m -Djava.awt.headless=true -cp "$o" io.domc.stillwave.ImmersionEditionPreview "$dest"
