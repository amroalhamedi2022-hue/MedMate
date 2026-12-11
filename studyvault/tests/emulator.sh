#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r fixture/build/outputs/apk/debug/fixture-debug.apk
adb shell settings put secure enabled_accessibility_services com.studyvault.offline/com.studyvault.offline.CaptureService
adb shell settings put secure accessibility_enabled 1
adb shell am start -n com.studyvault.fixture/.FixtureActivity
for i in $(seq 1 25); do
 if adb shell run-as com.studyvault.fixture ls files/reference.png 2>/dev/null | grep -q reference; then break; fi
 sleep 1
done
adb exec-out run-as com.studyvault.fixture cat files/reference.png > evidence/reference.png
adb shell uiautomator dump /sdcard/window.xml >/dev/null || true
adb pull /sdcard/window.xml evidence/window.xml || true
adb exec-out screencap -p > evidence/before.png
# The movable bubble uses 52dp diameter, x = width-60dp, y=200dp (plus status bar inset on some builds).
# Find its actual green circular pixels rather than guessing coordinates.
read -r X Y < <(python3 tests/check_capture.py bubble evidence/before.png)
adb shell input tap "$X" "$Y"
for i in $(seq 1 90); do
 dir=$(adb shell run-as com.studyvault.offline ls files/captures 2>/dev/null | tr -d '\r' | tail -n 1 || true)
 if [[ "$dir" == Capture-* ]]; then
  state=$(adb shell run-as com.studyvault.offline cat "files/captures/$dir/status.txt" 2>/dev/null | tr -d '\r' || true)
  if [[ -n "$state" && "$state" != "In progress / incomplete" ]]; then echo "$state" | tee evidence/status.txt;break;fi
 fi
 sleep 2
done
adb exec-out screencap -p > evidence/after.png
adb logcat -d -t 2500 > evidence/logcat.txt
[[ "$dir" == Capture-* ]]
mkdir -p evidence/capture
adb exec-out run-as com.studyvault.offline tar -cf - "files/captures/$dir" > evidence/capture.tar
tar -xf evidence/capture.tar -C evidence/capture
python3 tests/check_capture.py compare evidence/reference.png "evidence/capture/files/captures/$dir"
adb shell cmd connectivity airplane-mode enable
adb shell am start -n com.studyvault.offline/.MainActivity
sleep 2
adb exec-out screencap -p > evidence/offline-library.png
adb shell uiautomator dump /sdcard/library.xml >/dev/null
adb pull /sdcard/library.xml evidence/library.xml
grep -q "saved parts" evidence/library.xml
adb shell cmd connectivity airplane-mode disable
echo "PASS fixture capture, exact pixel continuity, offline library"
