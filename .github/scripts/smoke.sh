#!/usr/bin/env bash
set -u

fail() {
  echo "SMOKE TEST FAILED: $1"
  adb logcat -d -v brief > logcat.txt || true
  tail -n 200 logcat.txt || true
  exit 1
}

if ! adb install -r app/build/outputs/apk/debug/app-debug.apk; then
  fail "install failed"
fi
echo "--- set Hive as default home for a clean UI run ---"
adb shell cmd role add-role-holder --user 0 android.app.role.HOME dev.hive.launcher || true
adb logcat -c

echo "--- displays (initial) ---"
adb shell dumpsys display | grep -E "mDisplayId=|DisplayDeviceInfo" | head -40 || true

echo "--- simulate a second display ---"
adb shell settings put global overlay_display_devices "1280x720/213" || true
sleep 6
echo "--- displays (after overlay) ---"
adb shell dumpsys display | grep -E "mDisplayId=|DisplayDeviceInfo" | head -40 || true

echo "--- launch activity ---"
adb shell am start -n dev.hive.launcher/.MainActivity || fail "am start failed"
sleep 15
adb logcat -d -v brief > logcat.txt

if grep -q "FATAL EXCEPTION" logcat.txt; then
  fail "FATAL EXCEPTION after launch"
fi
pidof_app=$(adb shell pidof dev.hive.launcher | tr -d '\r')
if [ -z "$pidof_app" ]; then
  fail "app process not running after launch"
fi
echo "APP RUNNING after launch with simulated second display (pid $pidof_app)"

echo "--- remove simulated second display ---"
adb shell settings delete global overlay_display_devices || true
sleep 5
adb logcat -d -v brief > logcat.txt
if grep -q "FATAL EXCEPTION" logcat.txt; then
  fail "FATAL EXCEPTION after display removal"
fi
pidof_app=$(adb shell pidof dev.hive.launcher | tr -d '\r')
if [ -z "$pidof_app" ]; then
  fail "app process died after display removal"
fi
echo "APP STILL RUNNING after display removal"

echo "--- relaunch check ---"
adb shell input keyevent 4 || true
adb shell am force-stop dev.hive.launcher
adb logcat -c
adb shell am start -n dev.hive.launcher/.MainActivity || fail "relaunch am start failed"
sleep 10
adb logcat -d -v brief > logcat.txt
if grep -q "FATAL EXCEPTION" logcat.txt; then
  fail "FATAL EXCEPTION after relaunch"
fi
pidof_app=$(adb shell pidof dev.hive.launcher | tr -d '\r')
if [ -z "$pidof_app" ]; then
  fail "app process not running after relaunch"
fi
echo "APP RUNNING after relaunch"

echo "--- UI edit-mode checks ---"
if ! python3 .github/scripts/ui_check.py; then
  fail "UI edit-mode checks failed"
fi
echo "SMOKE TEST PASSED"
