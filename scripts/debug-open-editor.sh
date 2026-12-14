#!/usr/bin/env bash
# Opens the editor in the debug build and runs the instrumented suite on the same build.
#
# Two questions, both answered here and both reported as run annotations, because the run's
# log needs a sign-in and the annotations do not:
#   - does the debug build open the editor, and does the class verifier reject anything?
#   - which instrumented tests fail, and does a verifier rejection appear while they run?
# Every phase reports itself, so a failure says where it happened instead of only "exit 1".
set -uo pipefail
mkdir -p shots
trap 'adb logcat -d > shots/full-logcat.txt' EXIT
FAILS=$(mktemp)
say() { echo "::notice::phase: $*"; }
bad() { echo "::error::$*"; echo x >> "$FAILS"; }

PKG=com.cuscus.ffmpeggui.cliptest20261123

say "install the app"
if ! adb install -g -r -t "$RUNNER_TEMP/debug-under-test.apk"; then
  bad "the debug APK did not install"; exit 1
fi

say "hand it a clip"
adb push app/src/androidTest/assets/ci-test-video.mp4 /sdcard/Movies/ci-test-video.mp4
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Movies/ci-test-video.mp4 > /dev/null
sleep 4
adb shell content query --uri content://media/external/video/media --projection _id:_display_name > shots/media-rows.txt
id=$(grep ci-test-video shots/media-rows.txt | head -1 | sed -E 's/.*_id=([0-9]+).*/\1/')
if ! [[ ${id:-} =~ ^[0-9]+$ ]]; then bad "the clip never reached MediaStore"; exit 1; fi

say "open the editor"
adb shell am start -W --grant-read-uri-permission -a android.intent.action.VIEW \
  -d "content://media/external/video/media/$id" -t video/mp4 \
  -n "$PKG/com.cuscus.ffmpeggui.MainActivity" > /dev/null
sleep 15
# The app asks which format first: MP4 is the one this clip is.
adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
adb pull /sdcard/ui.xml shots/chooser.xml > /dev/null 2>&1
python3 - <<'PY2' > /tmp/tap.txt || true
import re, xml.etree.ElementTree as ET
for n in ET.parse('shots/chooser.xml').iter('node'):
    if (n.attrib.get('text') or '').strip() == 'MP4':
        a, b, c, d = map(int, re.findall(r'\d+', n.attrib['bounds']))
        print((a + c) // 2, (b + d) // 2)
        break
else:
    print('')
PY2
if read -r x y < /tmp/tap.txt && [[ ${x:-} =~ ^[0-9]+$ ]]; then
  adb shell input tap "$x" "$y"
else
  bad "no MP4 in the format chooser"
fi

# The editor can be slow on a cold start: look for it, rather than sleep once and hope.
opened=no
for attempt in 1 2 3 4 5 6; do
  sleep 10
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml shots/editor.xml > /dev/null 2>&1
  if python3 - <<'PY3'
import sys, xml.etree.ElementTree as ET
texts = { (n.attrib.get('text') or '').strip() for n in ET.parse('shots/editor.xml').iter('node') }
texts |= { (n.attrib.get('content-desc') or '').strip() for n in ET.parse('shots/editor.xml').iter('node') }
sys.exit(0 if {'ci-test-video.mp4', 'Export'} <= texts else 1)
PY3
  then opened=yes; say "the editor opened on attempt $attempt"; break; fi
done
if [ "$opened" = no ]; then
  bad "the editor did not open in six tries; see shots/editor.xml"
else
  adb exec-out screencap -p > shots/editor.png
fi

adb logcat -d > shots/opened-logcat.txt
if grep -qE 'VerifyError|Verifier rejected class' shots/opened-logcat.txt; then
  grep -E 'VerifyError|Verifier rejected class' shots/opened-logcat.txt | head -5 | while IFS= read -r line; do bad "while opening: ${line}"; done
else
  say "no verifier rejection while opening the editor"
fi

say "install the on-device tests"
if ! adb install -g -r -t "$RUNNER_TEMP/debug-androidTest.apk" > /dev/null; then
  bad "the androidTest APK did not install"; exit 1
fi
inst=$(adb shell pm list instrumentation | tr -d '\r' | grep "target=com.cuscus.ffmpeggui" | head -1 | sed -E 's/^instrumentation:([^ ]+).*/\1/')
if [ -z "${inst:-}" ]; then bad "no instrumentation registered after installing the test APK"; exit 1; fi

# The transition between two clips, on the real engine: does the exported file carry it?
say "the transition and the two watermark methods, on the real engine"
out3=$(adb shell am instrument -w -e class com.cuscus.ffmpeggui.TransitionRuntimeTest,com.cuscus.ffmpeggui.WatermarkMethodsRuntimeTest,com.cuscus.ffmpeggui.WatermarkPanelExportTest,com.cuscus.ffmpeggui.WatermarkBoxMinimumTest,com.cuscus.ffmpeggui.ExportSheetLabelsTest \
  "$inst" 2>&1)
printf '%s\n' "$out3" > shots/transition.txt
printf '%s\n' "$out3" | grep -E "^(OK|FAILURES|INSTRUMENTATION_|There (was|were))" | while IFS= read -r line; do say "instrument: ${line}"; done
if printf '%s\n' "$out3" | grep -qE '^OK \('; then
  say "the transition test finished green"
else
  bad "the transition test did not finish green"
fi
adb logcat -d -s CI-TRANSITION CI-WM CI-PANEL CI-BOX CI-LABELS CI-A11Y System.out | tail -80 | while IFS= read -r line; do say "log: ${line}"; done
# The numbers the tests write, pulled from the app's own files: a log buffer is not a channel.
adb pull "/sdcard/Android/data/com.cuscus.ffmpeggui.cliptest20261123/files/ci-wm-numbers.txt" /tmp/ci-wm-numbers.txt > /dev/null 2>&1
if [ -s /tmp/ci-wm-numbers.txt ]; then
  while IFS= read -r line; do say "numbers: ${line}"; done < /tmp/ci-wm-numbers.txt
else
  bad "the watermark numbers file was not written"
fi
# The three crops the watermark test wrote from the exported files, for the picture.
for crop in plain fill blur; do
  if adb pull "/sdcard/Android/data/com.cuscus.ffmpeggui.cliptest20261123/files/ci-wm-$crop.png" "shots/ci-wm-$crop.png" > /dev/null 2>&1; then
    say "the $crop crop came back, $(wc -c < "shots/ci-wm-$crop.png") bytes"
  else
    bad "the $crop crop did not come back"
  fi
done
# The panel test's own before-and-after crops, pulled the same way.
for which in before after; do
  for method in blur fill; do
    name="ci-panel-$method-$which.png"
    if adb pull "/sdcard/Android/data/com.cuscus.ffmpeggui.cliptest20261123/files/$name" "shots/$name" > /dev/null 2>&1; then
      say "the panel's $method $which crop came back, $(wc -c < "shots/$name") bytes"
    else
      say "no panel $method $which crop (that export did not get that far)"
    fi
  done
done
# The panel test's own view of the screen before it drew.
if adb pull "/sdcard/Android/data/com.cuscus.ffmpeggui.cliptest20261123/files/ci-panel-screen.png" "shots/ci-panel-screen.png" > /dev/null 2>&1; then
  say "the placement screen came back, $(wc -c < shots/ci-panel-screen.png) bytes"
fi
# Every screenshot the tests took, and the last accessibility dump, whatever happened.
mkdir -p shots/ci-shots
adb pull /sdcard/ci-shots/ shots/ci-shots/ > /dev/null 2>&1 && say "the test screenshots came back: $(ls shots/ci-shots | tr '\n' ' ')"
adb pull /sdcard/ui.xml shots/ui-last.xml > /dev/null 2>&1
# A run that found problems is a red run: the annotations above say what they were, and this
# makes the job agree with them instead of reporting success over a crashed suite.
if [ -s "$FAILS" ]; then
  bad "this run failed: $(wc -l < "$FAILS") problems, listed above"
  exit 1
fi
exit 0
