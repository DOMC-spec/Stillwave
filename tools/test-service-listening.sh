#!/usr/bin/env bash
# Isolated Android-boundary stubs; no generated source or classes in the checkout.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd); b=$(mktemp -d); trap 'rm -rf "$b"' EXIT; cd "$b"
cp "$root/tests/adversarial/"{servicestubs,alarmstubs,servicealarm_framework}.py .; python3 servicestubs.py; python3 servicealarm_framework.py servicestubs
base="$root/app/src/main/java"; pkg="$base/io/domc/stillwave"; mkdir classes
java -m jdk.compiler/com.sun.tools.javac.Main -sourcepath "$base" -d classes $(find servicestubs -name '*.java') "$pkg/PlaybackService.java" "$root/tests/adversarial/WakeFixtures.java" "$root/tests/adversarial/ServiceHost.java" "$root/tests/adversarial/v15/ListeningServiceTest.java"
java -cp classes io.domc.stillwave.ListeningServiceTest
