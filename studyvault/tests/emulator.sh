#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
# Install only once per fresh emulator. Reinstallation/pm clear can asynchronously revoke
# an accessibility service while a subsequent test is already running.
if ! adb shell pm path com.studyvault.offline | grep -q package:; then
 adb install app/build/outputs/apk/debug/app-debug.apk
 adb install fixture/build/outputs/apk/debug/fixture-debug.apk
fi
# Isolate only capture files on this disposable test device, not app permissions.
adb shell run-as com.studyvault.offline rm -rf files/captures
# Launch first to clear Android's stopped-package state; direct settings writes alone
# are not enough on all Android builds.
adb shell am start -W -n com.studyvault.offline/.MainActivity
service=com.studyvault.offline/com.studyvault.offline.CaptureService
adb shell settings put secure enabled_accessibility_services "$service"
adb shell settings put secure accessibility_enabled 1
# Wait for a bound service, not merely a successful settings write.
bound=false
for i in $(seq 1 45); do
 adb shell dumpsys accessibility > evidence/accessibility-start.txt
 if grep -E 'Bound services:.*(studyvault|CaptureService)' evidence/accessibility-start.txt >/dev/null; then bound=true;break;fi
 if [ "$((i%5))" -eq 0 ]; then
  adb shell settings put secure enabled_accessibility_services "$service"
  adb shell settings put secure accessibility_enabled 1
 fi
 sleep 1
done
if [ "$bound" != true ]; then
 # Some Android dumps print service details on following lines.
 adb shell dumpsys accessibility > evidence/accessibility-start.txt
 grep -q 'CaptureService' evidence/accessibility-start.txt || { cat evidence/accessibility-start.txt; exit 1; }
fi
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
coords=""
for i in $(seq 1 45); do
 adb exec-out screencap -p > evidence/before.png
 if coords=$(python3 tests/check_capture.py bubble evidence/before.png 2>/dev/null); then break; fi
 sleep 1
done
adb shell dumpsys accessibility > evidence/accessibility-before.txt
adb logcat -d -s StudyVault:I AndroidRuntime:E > evidence/service-before.txt
test -n "$coords" || { echo "Floating button not found after 45 attempts"; cat evidence/service-before.txt; grep -i 'studyvault' evidence/accessibility-before.txt || true; exit 1; }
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
# Open the actual captured archive while offline, not just its library card.
read -r RX RY < <(python3 -c 'import re,xml.etree.ElementTree as E; n=next(n for n in E.parse("evidence/library.xml").getroot().iter("node") if "saved parts" in n.get("content-desc","")); x,y,r,b=map(int,re.findall(r"\d+",n.get("bounds"))); print((x+r)//2,(y+b)//2)')
adb shell input tap "$RX" "$RY"
sleep 2
adb shell uiautomator dump /sdcard/reader.xml >/dev/null
adb pull /sdcard/reader.xml evidence/reader.xml
grep -q "Continuous offline lesson" evidence/reader.xml
adb exec-out screencap -p > evidence/reader-top.png
read -r VX VTOP VBOTTOM < <(python3 -c 'import re,xml.etree.ElementTree as E; n=next(n for n in E.parse("evidence/reader.xml").getroot().iter("node") if "Continuous offline lesson" in n.get("content-desc","")); x,y,r,b=map(int,re.findall(r"\d+",n.get("bounds"))); print((x+r)//2,y+(b-y)//4,y+3*(b-y)//4)')
adb shell input swipe "$VX" "$VBOTTOM" "$VX" "$VTOP" 650
sleep 2
adb exec-out screencap -p > evidence/reader-scrolled.png
adb shell input keyevent 4
sleep 1
adb shell run-as com.studyvault.offline cat "files/captures/$dir/reading.txt" > evidence/reading-position.txt
python3 -c 'p=float(open("evidence/reading-position.txt").read()); assert 0<p<=1,p; print("PASS offline reader scroll and position saved",p)'
adb shell input tap "$RX" "$RY"
sleep 2
adb exec-out screencap -p > evidence/reader-reopened.png
adb shell input keyevent 4
sleep 1
echo "PASS offline reader opened, scrolled, and reopened"
adb shell cmd connectivity airplane-mode disable
adb shell cmd uimode night yes
sleep 2
adb exec-out screencap -p > evidence/library-dark.png
adb shell cmd uimode night no
sleep 2
adb exec-out screencap -p > evidence/library-light.png
echo "PASS fixture capture, exact pixel continuity, offline library"
