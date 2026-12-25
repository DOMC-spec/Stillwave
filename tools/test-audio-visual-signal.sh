#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base="app/src/main/java/io/domc/stillwave"
python3 tests/audio-host/native_fakes.py "$out/fakes"
find "$out/fakes" -type f -name '*.java' -print > "$out/sources"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" "@$out/sources" \
    "$base"/{MusicStream,SceneScore,ActivityScore,ActivityPart,EndlessScore,DeepSleepScore,SleepArrangement,AudioVisualSignal,RecordedEnvelope,RecordedEnvelopeData,MixerEngine,GainRamp,MixProfile}.java \
    tests/io/domc/stillwave/{AudioVisualSignalTest,SignalTransportTest}.java tests/audio-host/SignalRecordingHost.java
for test in AudioVisualSignalTest SignalTransportTest;do java -Xmx40m -cp "$out" io.domc.stillwave.$test;done
OPENBLAS_NUM_THREADS=1 python3 tests/audio-host/envelope_reference.py "$out/reference"
java -Xmx40m -cp "$out" io.domc.stillwave.SignalRecordingHost "$out/reference"
