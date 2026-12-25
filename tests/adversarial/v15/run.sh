#!/usr/bin/env bash
# Real production source; Android framework replaced at its boundaries. No SDK or phone needed.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "${1:-$here/../../..}" && pwd)
pkg=$root/app/src/main/java/io/domc/stillwave
w=$(mktemp -d); trap 'rm -rf -- "$w"' EXIT
python3 "$here/framework.py" "$root" "$w"
mapfile -d '' -t stubs < <(find "$w/servicestubs" -name '*.java' -print0)
probes=(UpgradeProbe)
# 1.4 (versionCode 5) predates the 1.5 contract. Later versions must exercise it.
code=$(awk '$1=="versionCode" {print $2}' "$root/app/build.gradle")
[[ "$code" =~ ^[1-9][0-9]*$ ]] || { echo "Missing or ambiguous versionCode: $code" >&2; exit 1; }
if ((code >= 6)); then
    probes+=(InteractionsProbe)
fi
probeFiles=(); for probe in "${probes[@]}"; do probeFiles+=("$here/$probe.java"); done
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$root/app/src/main/java" -d "$w/classes" "${stubs[@]}" "$pkg/PlaybackService.java" "$pkg/AlarmScheduler.java" "$pkg/WakeAlarmReceiver.java" "$pkg/WakeStartLease.java" "${probeFiles[@]}"
for probe in "${probes[@]}"; do java -ea -cp "$w/classes" "io.domc.stillwave.$probe"; done
