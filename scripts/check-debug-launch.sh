#!/usr/bin/env bash
# Fresh emulator only. Verify the shipped APK, not a test harness Activity.
set -euo pipefail
pkg=com.aistudio.auramusic.xkmqzp
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -b crash -c
trap 'if [[ $? != 0 ]]; then adb logcat -b crash -d > startup-crash.txt; cat startup-crash.txt; fi' EXIT
# A same-signer update must preserve the private sandbox; never uninstall or clear data.
adb shell run-as "$pkg" touch files-install-probe
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell run-as "$pkg" test -f files-install-probe
adb shell run-as "$pkg" rm files-install-probe
for launch in 1 2; do
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$pkg/com.aura.music.MainActivity"
  seen=false
  for attempt in {1..10}; do
    adb shell pidof "$pkg" > /dev/null || break
    if adb shell uiautomator dump /sdcard/aura-window.xml >/dev/null && adb shell cat /sdcard/aura-window.xml > startup-ui.xml && grep -Eq '下一步|text="Next"|次へ' startup-ui.xml; then
      seen=true; break
    fi
    sleep 1
  done
  [[ "$seen" = true ]] || { echo '::error::No onboarding screen after launching the installed APK'; exit 1; }
  sleep 3
  adb shell pidof "$pkg" >/dev/null
  if adb logcat -b crash -d | grep -F "Process: $pkg," > /dev/null; then exit 1; fi
done
