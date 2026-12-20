#!/usr/bin/env bash
# Keep the tested app installed until screenshots have been copied; connectedAndroidTest may uninstall it.
set -euo pipefail
pkg=com.aistudio.auramusic.xkmqzp
mkdir -p player-ui-evidence
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t "$(find app/build/outputs/apk/androidTest/debug -name '*.apk' -print -quit)"
runner=$(adb shell pm list instrumentation | tr -d '\r' | awk -v target="(target=$pkg)" '$2==target {sub(/^instrumentation:/,"",$1);print $1;exit}')
test -n "$runner"
log=player-ui-evidence/instrumentation.txt
adb shell am instrument -w -e class com.example.BrowseDockTest,com.example.LyricVisualTest,com.example.PortraitLyricsPageTest,com.example.GlassSamplingTest,com.example.DockFrameTest,com.example.TabRestorationTest,com.example.ScrollingArtworkTest "$runner" | tr -d '\r' | tee "$log"
if ! grep -Eq '^OK \([1-9][0-9]* tests?\)' "$log"; then
  grep -A5 -E 'FAILURES|Error|Exception|Assertion|INSTRUMENTATION_(FAILED|RESULT)' "$log" | head -30 | while IFS= read -r line; do echo "::error::$line"; done
  exit 1
fi
for ms in 11000 12000; do adb pull "/sdcard/Android/data/$pkg/files/portrait-lyrics-$ms.png" player-ui-evidence/; done
for mode in dark light; do adb pull "/sdcard/Android/data/$pkg/files/lyrics-$mode-130.png" player-ui-evidence/; done
adb pull "/sdcard/Android/data/$pkg/files/dock-frame-metrics.txt" player-ui-evidence/
cat player-ui-evidence/dock-frame-metrics.txt | tee -a "$GITHUB_STEP_SUMMARY"
