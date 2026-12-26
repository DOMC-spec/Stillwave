#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
w=$(mktemp -d); trap 'rm -rf -- "$w"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -d "$w" app/src/main/java/io/domc/stillwave/AlarmTime.java tests/io/domc/stillwave/AlarmTimeTest.java app/src/main/java/io/domc/stillwave/AlarmEditorReview.java tests/io/domc/stillwave/AlarmEditorReviewTest.java
java -cp "$w" io.domc.stillwave.AlarmTimeTest
java -cp "$w" io.domc.stillwave.AlarmEditorReviewTest
