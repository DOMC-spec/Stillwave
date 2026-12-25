#!/bin/bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../..}
python3 servicestubs.py; python3 servicealarm_framework.py servicestubs; mkdir -p serviceclasses
pkg="$ROOT/app/src/main/java/io/domc/stillwave"
java -m jdk.compiler/com.sun.tools.javac.Main -d serviceclasses $(find servicestubs -name '*.java') "$ROOT"/app/src/main/java/io/domc/stillwave/{AlarmScheduler,AlarmTime,WakeAlarmReceiver,PlaybackService,MixProfile,GainRamp,PlaybackOutput,PlayGate,SessionTimer}.java "$pkg"/{Cadence,WalkSteps}.java "${2:-$pkg/AudioVisualSignal.java}" WakeFixtures.java DawnServiceHost.java ServiceHost.java v14/{CadenceHost,WalkServiceHost,ContextBalanceHost}.java
java -cp serviceclasses io.domc.stillwave.DawnServiceHost
java -cp serviceclasses io.domc.stillwave.ServiceHost
java -cp serviceclasses io.domc.stillwave.CadenceHost
java -cp serviceclasses io.domc.stillwave.WalkServiceHost
java -cp serviceclasses io.domc.stillwave.ContextBalanceHost
