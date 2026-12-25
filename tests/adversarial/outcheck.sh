#!/bin/bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../..}
java -m jdk.compiler/com.sun.tools.javac.Main -d classes "$ROOT"/app/src/main/java/io/domc/stillwave/{PlaybackOutput,GainRamp}.java OutputAdversary.java
java -cp classes io.domc.stillwave.OutputAdversary
