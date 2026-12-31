#!/usr/bin/env bash
set -euo pipefail

APK_PATH="${1:-app/build/outputs/apk/foss/release/smoke-release.apk}"
if [ ! -f "$APK_PATH" ]; then
  APK_PATH="app/build/outputs/apk/foss/debug/app-foss-debug.apk"
fi

REC_PID=""

cleanup() {
  local rc=$?
  set +e
  adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
  sleep 2
  if [ -n "$REC_PID" ]; then
    kill "$REC_PID" >/dev/null 2>&1 || true
    wait "$REC_PID" >/dev/null 2>&1 || true
  fi
  adb pull /sdcard/smoke_demo.mp4 smoke_demo.mp4 >/dev/null 2>&1 || true
  adb logcat -d > smoke_logcat.txt || true
  if grep -q "FATAL EXCEPTION" smoke_logcat.txt 2>/dev/null; then
    echo "=== FATAL EXCEPTION IN LOGCAT ===" >&2
    grep -A 35 "FATAL EXCEPTION" smoke_logcat.txt >&2
  fi
  exit "$rc"
}
trap cleanup EXIT

dump_ui() {
  local out_file="$1"
  adb shell uiautomator dump /sdcard/window_dump.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/window_dump.xml > "$out_file.raw" 2>/dev/null || true
  python3 - "$out_file.raw" "$out_file" <<'PY'
import re, sys
raw = open(sys.argv[1], encoding="utf-8", errors="replace").read()
m = re.search(r"<hierarchy.*</hierarchy>", raw, re.S)
if not m:
    print(f"ERROR: no <hierarchy> in {sys.argv[1]} (len={len(raw)})", file=sys.stderr)
    sys.exit(1)
open(sys.argv[2], "w", encoding="utf-8").write(m.group(0))
PY
  rm -f "$out_file.raw"
}

log_nodes() {
  local xml_file="$1"
  python3 - "$xml_file" <<'PY'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
for n in root.iter("node"):
    t, d, c, b = n.attrib.get("text", ""), n.attrib.get("content-desc", ""), n.attrib.get("class", ""), n.attrib.get("bounds", "")
    if t or d or "EditText" in c:
        print(f"  node class={c} text={t!r} desc={d!r} bounds={b}")
PY
}

find_center() {
  local xml_file="$1"
  local needle="$2"
  local mode="${3:-any}"
  python3 - "$xml_file" "$needle" "$mode" <<'PY'
import re, sys, xml.etree.ElementTree as ET
xml_path, needle, mode = sys.argv[1], sys.argv[2], sys.argv[3]
root = ET.parse(xml_path).getroot()
needle_lower = needle.lower()
for node in root.iter("node"):
    if mode == "class":
        match = needle in node.attrib.get("class", "")
    elif mode == "exact_desc":
        match = node.attrib.get("content-desc", "").lower() == needle_lower
    else:
        txt = node.attrib.get("text", "")
        desc = node.attrib.get("content-desc", "")
        match = needle_lower in txt.lower() or needle_lower in desc.lower()
    if match:
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            sys.exit(0)
sys.exit(1)
PY
}

close_ime_if_open() {
  if adb shell dumpsys input_method | grep -q "mInputShown=true"; then
    adb shell input keyevent 4
    sleep 1
  fi
}

adb install -r "$APK_PATH"
adb logcat -c || true

adb shell rm -f /sdcard/smoke_demo.mp4 || true
adb shell screenrecord --bit-rate 2000000 --time-limit 60 /sdcard/smoke_demo.mp4 >/dev/null 2>&1 &
REC_PID=$!

adb shell am start -W -n com.autospanish.app/.MainActivity
sleep 12
adb exec-out screencap -p > smoke_home.png
dump_ui smoke_ui.xml

if ! grep -q "Smart Review" smoke_ui.xml; then
  sleep 10
  adb exec-out screencap -p > smoke_home.png
  dump_ui smoke_ui.xml
fi

grep -q "Smart Review" smoke_ui.xml
grep -q "Starter Essentials" smoke_ui.xml

echo "[smoke] Step 1: Open Add word via FAB"
coords=$(find_center smoke_ui.xml "Add" exact_desc || find_center smoke_ui.xml "Add word")
adb shell input tap $coords
sleep 2
dump_ui smoke_add.xml
log_nodes smoke_add.xml

echo "[smoke] Step 2: Type 'agua' and tap Translate & Add"
edit_coords=$(find_center smoke_add.xml "EditText" class)
adb shell input tap $edit_coords
sleep 1
adb shell input text "agua"
sleep 1
close_ime_if_open
dump_ui smoke_add_filled.xml
log_nodes smoke_add_filled.xml
btn_coords=$(find_center smoke_add_filled.xml "Translate")
adb shell input tap $btn_coords
sleep 4

echo "[smoke] Step 3: Return home and verify word count increased to 51"
close_ime_if_open
adb shell input keyevent 4
sleep 2
dump_ui smoke_after_add.xml
log_nodes smoke_after_add.xml
grep -q "51 words" smoke_after_add.xml

echo "[smoke] Step 4: Launch flashcard study and flip card"
study_coords=$(find_center smoke_after_add.xml "Study")
adb shell input tap $study_coords
sleep 2
dump_ui smoke_study.xml
log_nodes smoke_study.xml
card_coords=$(find_center smoke_study.xml "Tap to see the answer")
adb shell input tap $card_coords
sleep 2
dump_ui smoke_flipped.xml
log_nodes smoke_flipped.xml
grep -q "Again" smoke_flipped.xml

adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
sleep 2
kill "$REC_PID" >/dev/null 2>&1 || true
wait "$REC_PID" >/dev/null 2>&1 || true
REC_PID=""
adb pull /sdcard/smoke_demo.mp4 smoke_demo.mp4 >/dev/null 2>&1 || true
test -s smoke_demo.mp4

if ! adb shell pidof com.autospanish.app > /dev/null; then
  echo "App process is not running" >&2
  exit 1
fi
