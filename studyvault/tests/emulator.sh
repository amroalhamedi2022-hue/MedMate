#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r fixture/build/outputs/apk/debug/fixture-debug.apk
# Fresh product state for each fixture prevents a previous archive from satisfying this run.
adb shell pm clear com.studyvault.offline
adb shell pm clear com.studyvault.fixture
# Launch first to clear Android's stopped-package state; direct settings writes alone
# are not enough on all Android builds.
adb shell am start -W -n com.studyvault.offline/.MainActivity
adb shell settings put secure enabled_accessibility_services com.studyvault.offline/com.studyvault.offline.CaptureService
adb shell settings put secure accessibility_enabled 1
adb shell am force-stop com.studyvault.fixture
adb shell run-as com.studyvault.fixture rm -f files/reference.png || true
adb shell am start -W -n com.studyvault.fixture/.FixtureActivity --ez chat "${CHAT_FIXTURE:-false}"
trap 'adb logcat -d -t 4000 > evidence/logcat.txt || true; adb shell dumpsys accessibility > evidence/accessibility.txt || true; adb shell dumpsys window > evidence/windows.txt || true; adb exec-out screencap -p > evidence/final.png || true; adb shell dumpsys meminfo com.studyvault.offline > evidence/memory.txt || true' EXIT
for i in $(seq 1 60); do
 if adb shell run-as com.studyvault.fixture ls files/reference.png 2>/dev/null | grep -q reference; then break; fi
 sleep 1
done
adb exec-out run-as com.studyvault.fixture cat files/reference.png > evidence/reference.png
python3 -c 'from PIL import Image; im=Image.open("evidence/reference.png"); im.load(); print("PASS complete reference",im.size)'
adb shell uiautomator dump /sdcard/window.xml >/dev/null || true
adb pull /sdcard/window.xml evidence/window.xml || true
# Wait for actual service attachment and overlay, not a fixed sleep.
for i in $(seq 1 30); do
 adb exec-out screencap -p > evidence/before.png
 if coords=$(python3 tests/check_capture.py bubble evidence/before.png 2>/dev/null); then break; fi
 sleep 1
done
adb shell dumpsys accessibility > evidence/accessibility-before.txt
adb logcat -d -s StudyVault:I AndroidRuntime:E > evidence/service-before.txt
test -n "$coords" || { echo "Floating button not found after 30s"; cat evidence/service-before.txt; grep -i 'studyvault' evidence/accessibility-before.txt || true; exit 1; }
read -r X Y <<< "$coords"
# Independently confirm fixture is rendered and scrollable before testing the product.
adb shell uiautomator dump /sdcard/window.xml >/dev/null
adb pull /sdcard/window.xml evidence/window.xml
python3 tests/check_capture.py preflight evidence/before.png evidence/reference.png evidence/window.xml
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
adb shell cmd uimode night yes
sleep 2
adb exec-out screencap -p > evidence/library-dark.png
adb shell cmd uimode night no
sleep 2
adb exec-out screencap -p > evidence/library-light.png
echo "PASS fixture capture, exact pixel continuity, offline library"
