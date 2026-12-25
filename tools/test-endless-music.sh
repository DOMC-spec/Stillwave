#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base="app/src/main/java/io/domc/stillwave"
set -- "$base/ActivityPart.java" "$base/ActivityScore.java" "$base/AudioVisualSignal.java" "$base/EndlessScore.java" "$base/MusicStream.java" "$base/SleepArrangement.java" "$base/DeepSleepScore.java" "$base/SceneScore.java" tests/io/domc/stillwave/EndlessScoreTest.java tests/io/domc/stillwave/MusicStreamTest.java tests/io/domc/stillwave/DeepSleepTest.java tests/io/domc/stillwave/SceneScoreTest.java
if command -v javac >/dev/null; then javac -encoding UTF-8 -d "$out" "$@"
else java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" "$@"; fi
java -Xmx40m -ea -cp "$out" io.domc.stillwave.EndlessScoreTest
java -ea -cp "$out" io.domc.stillwave.MusicStreamTest
java -Xmx40m -ea -cp "$out" io.domc.stillwave.DeepSleepTest long
java -Xmx40m -ea -cp "$out" io.domc.stillwave.SceneScoreTest
python3 tests/audio-host/native_fakes.py "$out/fakes"
# Paths below contain no spaces (mktemp's generated directory).
find "$out/fakes" -type f -name '*.java' -print > "$out/sources"
set -- -cp "$out" -d "$out" "@$out/sources" "$base/RecordedEnvelope.java" "$base/RecordedEnvelopeData.java" "$base/MixerEngine.java" "$base/MixProfile.java" "$base/GainRamp.java" tests/audio-host/RecordingHost.java
if command -v javac >/dev/null; then javac -encoding UTF-8 "$@"
else java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 "$@"; fi
java -ea -cp "$out" io.domc.stillwave.RecordingHost
