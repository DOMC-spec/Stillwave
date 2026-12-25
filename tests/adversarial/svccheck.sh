#!/bin/bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../..}
python3 servicestubs.py; mkdir -p serviceclasses
java -m jdk.compiler/com.sun.tools.javac.Main -d serviceclasses $(find servicestubs -name '*.java') "$ROOT"/app/src/main/java/io/domc/stillwave/{PlaybackService,MixProfile,GainRamp,PlaybackOutput,PlayGate,SessionTimer}.java ServiceHost.java
java -cp serviceclasses io.domc.stillwave.ServiceHost
