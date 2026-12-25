#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" \
  app/src/main/java/io/domc/stillwave/{MixProfile,MixerSections,StepOptIn}.java tests/ui/{MixerSectionsTest,StepOptInTest}.java
for suite in MixerSectionsTest StepOptInTest; do java -cp "$out" "io.domc.stillwave.$suite"; done
