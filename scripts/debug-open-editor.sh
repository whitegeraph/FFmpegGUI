#!/usr/bin/env bash
# Opens the editor in the debug build and fails if the class verifier rejected
# ConfigScreenKt, which is what kept this variant from opening at all.
set -euo pipefail
mkdir -p shots
trap 'adb logcat -d > shots/full-logcat.txt' EXIT
PKG=com.cuscus.ffmpeggui.cliptest20261123
adb install -g -r -t "$RUNNER_TEMP/debug-under-test.apk"
adb push app/src/androidTest/assets/ci-test-video.mp4 /sdcard/Movies/ci-test-video.mp4
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Movies/ci-test-video.mp4
sleep 4
adb shell content query --uri content://media/external/video/media --projection _id:_display_name > shots/media-rows.txt
id=$(grep ci-test-video shots/media-rows.txt | head -1 | sed -E 's/.*_id=([0-9]+).*/\1/')
[[ $id =~ ^[0-9]+$ ]]
adb shell am start -W --grant-read-uri-permission -a android.intent.action.VIEW \
  -d "content://media/external/video/media/$id" -t video/mp4 \
  -n "$PKG/com.cuscus.ffmpeggui.MainActivity"
# The app asks which format first: MP4 is the one this clip is.
sleep 15
adb shell uiautomator dump /sdcard/ui.xml > /dev/null
adb pull /sdcard/ui.xml shots/chooser.xml > /dev/null
python3 - <<'PY2' > /tmp/tap.txt
import re, xml.etree.ElementTree as ET
for n in ET.parse('shots/chooser.xml').iter('node'):
    if (n.attrib.get('text') or '').strip() == 'MP4':
        a, b, c, d = map(int, re.findall(r'\d+', n.attrib['bounds']))
        print((a + c) // 2, (b + d) // 2)
        break
else:
    raise SystemExit('no MP4 in the format chooser')
PY2
read -r x y < /tmp/tap.txt
adb shell input tap "$x" "$y"
sleep 30
adb exec-out screencap -p > shots/editor.png
adb shell uiautomator dump /sdcard/ui.xml > /dev/null
adb pull /sdcard/ui.xml shots/editor.xml > /dev/null
adb logcat -d > shots/opened-logcat.txt
python3 - <<'PY'
import sys, xml.etree.ElementTree as ET
texts = { (n.attrib.get('text') or '').strip() for n in ET.parse('shots/editor.xml').iter('node') }
texts |= { (n.attrib.get('content-desc') or '').strip() for n in ET.parse('shots/editor.xml').iter('node') }
missing = [w for w in ('ci-test-video.mp4', 'Export') if w not in texts]
if missing:
    sys.exit('the editor did not open; missing from the screen: ' + ', '.join(missing))
print('editor opened')
PY
if grep -qE 'VerifyError|Verifier rejected class' shots/opened-logcat.txt; then
  echo "the class verifier rejected a class:"
  grep -E 'VerifyError|Verifier rejected class' shots/opened-logcat.txt | head -5
  exit 1
fi
echo "no verifier rejection in the log"
