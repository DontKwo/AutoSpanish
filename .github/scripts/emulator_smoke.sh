#!/usr/bin/env bash
set -euo pipefail
adb install -r app/build/outputs/apk/foss/debug/app-foss-debug.apk
adb logcat -c || true
adb shell am start -W -n com.autospanish.app/.MainActivity
sleep 25
adb exec-out screencap -p > smoke_home.png
if ! adb exec-out uiautomator dump /dev/tty > smoke_ui.xml 2>/dev/null || ! grep -q "<hierarchy" smoke_ui.xml; then
  adb shell uiautomator dump /sdcard/window_dump.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/window_dump.xml > smoke_ui.xml || true
fi
adb logcat -d > smoke_logcat.txt
if ! adb shell pidof com.autospanish.app > /dev/null; then echo "App process is not running" >&2; exit 1; fi
if grep -q "FATAL EXCEPTION" smoke_logcat.txt; then grep -A 25 "FATAL EXCEPTION" smoke_logcat.txt >&2; exit 1; fi
grep -q "Smart Review" smoke_ui.xml
grep -q "Starter Essentials" smoke_ui.xml
