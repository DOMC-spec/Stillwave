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
if grep -q 'versionName.*1\.5\.' "$root/app/build.gradle"; then
    # Do not silently downgrade an incomplete 1.5 candidate to the upgrade-only suite.
    probes+=(InteractionsProbe)
fi
probeFiles=(); for probe in "${probes[@]}"; do probeFiles+=("$here/$probe.java"); done
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$root/app/src/main/java" -d "$w/classes" "${stubs[@]}" "$pkg/PlaybackService.java" "$pkg/AlarmScheduler.java" "$pkg/WakeAlarmReceiver.java" "$pkg/WakeStartLease.java" "${probeFiles[@]}"
for probe in "${probes[@]}"; do java -ea -cp "$w/classes" "io.domc.stillwave.$probe"; done
