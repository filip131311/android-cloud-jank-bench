#!/bin/bash
# run.sh <adb-serial> <name>: measured run (no recorder), then a recorded run.
set -euo pipefail
S=$1; N=$2; P=com.argent.jankbench; A="adb -s $S"
$A install -r out/jankbench.apk >/dev/null
$A shell settings put global heads_up_notifications_enabled 0 || true
run() { $A shell am force-stop $P; $A logcat -c; $A shell dumpsys gfxinfo $P reset >/dev/null 2>&1 || true; }
# 1) measured, no screen recorder running
run; $A shell am start -W -n $P/.MainActivity >/dev/null; sleep 26
$A logcat -d -s JankBench:I | grep -o '{.*' | tail -1 > out/$N-result.json
$A shell dumpsys gfxinfo $P | grep -E 'Total frames|Janky frames:|percentile' | head -7 > out/$N-gfxinfo.txt
# 2) recorded
run; $A shell rm -f /sdcard/jb.mp4
$A shell screenrecord --bit-rate 8000000 --time-limit 30 /sdcard/jb.mp4 & R=$!
sleep 2; T0=$(python3 -c 'import time;print(time.time())')
$A shell am start -W -n $P/.MainActivity >/dev/null
wait $R; sleep 1
$A logcat -d -s JankBench:I | grep -o '{.*' | tail -1 > out/$N-result-recorded.json
$A pull /sdcard/jb.mp4 out/$N-raw.mp4 >/dev/null
echo "$N done"; cat out/$N-result.json; echo; cat out/$N-result-recorded.json; echo; cat out/$N-gfxinfo.txt
