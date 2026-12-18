#!/usr/bin/env bash
set -euo pipefail
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.BrowseDockTest,com.example.LyricVisualTest
mkdir -p player-ui-evidence
for mode in dark light; do
  adb pull "/sdcard/Android/data/com.aistudio.auramusic.xkmqzp/files/lyrics-$mode-130.png" player-ui-evidence/
done
