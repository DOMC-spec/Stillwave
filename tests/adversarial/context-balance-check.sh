#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "${1:-$here/../..}" && pwd)
o=$(mktemp -d)
trap 'rm -rf -- "$o"' EXIT
cp "$here/stubs.py" "$o/"
python3 "$o/stubs.py"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$o/classes" $(find "$o/stubs" -name '*.java') \
 "$root/app/src/main/java/io/domc/stillwave/"{SceneBalanceView,BalancePadLayout,BalancePresentation}.java "$here/SceneBalanceHost.java"
java -cp "$o/classes" io.domc.stillwave.SceneBalanceHost

# Real service and MixerEngine with deterministic Android framework boundaries.
python3 "$here/v12/engine_framework.py" "$o"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$root/app/src/main/java" \
 -d "$o/wire" $(find "$o/servicestubs" -name '*.java') "$here/v14/ContextLoadingHost.java"
java -cp "$o/wire" io.domc.stillwave.ContextLoadingHost
