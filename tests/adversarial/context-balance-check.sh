#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "${1:-$here/../..}" && pwd)
o=$(mktemp -d)
trap 'rm -rf -- "$o"' EXIT
cp "$here/stubs.py" "$o/"
python3 "$o/stubs.py"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$o/classes" $(find "$o/stubs" -name '*.java') \
 "$root/app/src/main/java/io/domc/stillwave/SceneBalanceView.java" "$here/SceneBalanceHost.java"
java -cp "$o/classes" io.domc.stillwave.SceneBalanceHost
