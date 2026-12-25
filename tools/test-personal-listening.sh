#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=$(mktemp -d); trap 'rm -rf -- "$build"' EXIT
base=app/src/main/java/io/domc/stillwave
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$build" "$base"/{ListeningLedger,FavoriteScenes}.java tests/ui/{ListeningLedger,FavoriteScenes}Test.java
for name in FavoriteScenesTest ListeningLedgerTest; do java -cp "$build" "io.domc.stillwave.$name"; done
python3 tests/ui/home_surface_test.py
