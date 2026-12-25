#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../../..}; d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
python3 engine_framework.py "$d"
pkg="$ROOT/app/src/main/java/io/domc/stillwave"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -sourcepath "$ROOT/app/src/main/java" -d "$d/classes" $(find "$d/servicestubs" -name '*.java') "$pkg"/{PlaybackService,PlaybackOutput,GainRamp,PlayGate,SessionTimer,MixProfile,MixerEngine,EndlessScore,SleepArrangement,DeepSleepScore,SceneScore,MusicStream,AndroidScoreOutput}.java ../WakeFixtures.java TransportProbe.java
java -Xmx40m -cp "$d/classes" io.domc.stillwave.TransportProbe
