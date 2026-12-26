#!/usr/bin/env bash
# Compile real production scheduler/service with the existing isolated framework stubs.
set -euo pipefail
root=$(cd -- "$(dirname -- "$0")/.." && pwd)
here="$root/tests/adversarial/v15"
pkg="$root/app/src/main/java/io/domc/stillwave"
w=$(mktemp -d); trap 'rm -rf -- "$w"' EXIT
python3 "$here/framework.py" "$root" "$w"
mapfile -d '' -t stubs < <(find "$w/servicestubs" -name '*.java' -print0)
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$root/app/src/main/java" -d "$w/classes" "${stubs[@]}" "$pkg/PlaybackService.java" "$pkg/AlarmScheduler.java" "$pkg/WakeAlarmReceiver.java" "$pkg/WakeStartLease.java" "$here/AlarmReviewProbe.java"
java -ea -cp "$w/classes" io.domc.stillwave.AlarmReviewProbe
