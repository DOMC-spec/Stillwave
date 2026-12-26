#!/bin/bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../..}
python3 alarmstubs.py; mkdir -p alarmclasses
java -m jdk.compiler/com.sun.tools.javac.Main -d alarmclasses $(find alarmstubs -name '*.java') "$ROOT"/app/src/main/java/io/domc/stillwave/{AlarmScheduler,AlarmEditorReview,AlarmTime,MixProfile}.java AlarmHost.java DawnAlarmHost.java
java -cp alarmclasses io.domc.stillwave.AlarmHost
java -cp alarmclasses io.domc.stillwave.DawnAlarmHost
