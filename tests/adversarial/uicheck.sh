#!/bin/bash
set -eu
cd "$(dirname "$0")"; ROOT=${1:-../..}
python3 stubs.py
java -m jdk.compiler/com.sun.tools.javac.Main -d classes $(find stubs -name '*.java') "$ROOT"/app/src/main/java/io/domc/stillwave/{BalanceAxes,BalancePadLayout,BalancePresentation,BalanceMixerView,MixerPresentation,LayerLabels}.java UiHost.java "$ROOT"/tests/ui/LayerLabelsTest.java
java -cp classes io.domc.stillwave.LayerLabelsTest
for phase in ok redraw race prefs; do echo "--- $phase"; java -cp classes io.domc.stillwave.UiHost ${phase#ok} || bad=1; done
exit ${bad:-0}
