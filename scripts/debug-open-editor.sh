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
say() { echo "::notice::phase: $*"; }
bad() { echo "::error::$*"; }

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

# The route the runtime check's rate-badge job takes: Gradle's own connected task, on a
# booted emulator, exactly as that job runs it. It fails there in twenty-four seconds, and
# the reason is only in its log, so the reason comes back as annotations from here.
say "the rate-badge route: gradle connectedDebugAndroidTest"
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.cuscus.ffmpeggui.RateBadgeRuntimeTest \
  --stacktrace > "$RUNNER_TEMP/connected.log" 2>&1
say "connected finished with $?"
grep -E '^(e: |FAILURE|BUILD FAILED|> Task .*FAILED)' "$RUNNER_TEMP/connected.log" | head -15 | while IFS= read -r line; do bad "connected: ${line}"; done
sed -n '/\* What went wrong/,/^\* Try/p' "$RUNNER_TEMP/connected.log" | head -20 | while IFS= read -r line; do bad "connected why: ${line}"; done
exit 0
