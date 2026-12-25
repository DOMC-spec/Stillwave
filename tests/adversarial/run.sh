#!/bin/bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../..}; DST=classes; mkdir -p "$DST"
java -m jdk.compiler/com.sun.tools.javac.Main -d "$DST" "$ROOT"/app/src/main/java/io/domc/stillwave/{BalanceAxes,MixProfile,MixPreset,GainRamp}.java Independent.java
java -cp "$DST" io.domc.stillwave.Independent
java -cp "$DST" io.domc.stillwave.Independent ratio
