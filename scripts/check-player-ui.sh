#!/usr/bin/env bash
set -euo pipefail
if ! ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.BrowseDockTest,com.example.LyricVisualTest; then
  python3 - <<'PYTHON'
from pathlib import Path
import xml.etree.ElementTree as ET
for path in Path('app/build/outputs/androidTest-results').rglob('*.xml'):
    for case in ET.parse(path).iter('testcase'):
        for failure in case.findall('failure') + case.findall('error'):
            print('::error::'+case.get('name','')+': '+str(failure.get('message') or failure.text)[:1400].replace('\n',' '))
PYTHON
  exit 1
fi
mkdir -p player-ui-evidence
for mode in dark light; do
  adb pull "/sdcard/Android/data/com.aistudio.auramusic.xkmqzp/files/lyrics-$mode-130.png" player-ui-evidence/
done
