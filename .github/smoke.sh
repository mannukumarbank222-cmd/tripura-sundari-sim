#!/bin/bash
# Emulator smoke test: install, open menu, start a journey, drive a little, screenshot, check for crashes.
set -x
mkdir -p shots
adb install -r smoke.apk || exit 1
adb logcat -c
adb shell am start -n com.playrang.trainsim/.MainActivity
sleep 6
adb exec-out screencap -p > shots/01_menu.png
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml shots/ui.xml
B=$(python3 - <<'PY'
import re
s=open('shots/ui.xml',encoding='utf-8').read()
m=re.search(r'text="नई यात्रा"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
print("%d %d"%(((int(m.group(1))+int(m.group(3)))//2,(int(m.group(2))+int(m.group(4)))//2)) if m else "")
PY
)
echo "new journey button at: $B"
if [ -z "$B" ]; then echo "button not found"; adb logcat -d | grep -E "FATAL|AndroidRuntime" | head -50; exit 1; fi
adb shell input tap $B
sleep 8
adb exec-out screencap -p > shots/02_boarding_backview.png
SIZE=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); A=${SIZE%x*}; C=${SIZE#*x}
if [ $A -gt $C ]; then WW=$A; HH=$C; else WW=$C; HH=$A; fi
TX=$((WW*7/100)); TY=$((HH*25/100)); HX=$TX; HY=$((HH*86/100))
sleep 28
adb exec-out screencap -p > shots/03_green_flag.png
adb shell input swipe $HX $HY $HX $HY 1500   # horn
adb shell input tap $TX $TY                   # throttle notch ~7
sleep 4
adb exec-out screencap -p > shots/04_departing.png
sleep 25
adb exec-out screencap -p > shots/05_running.png
adb shell input tap $((WW/2)) $((HH*40/100))   # vigilance / any touch
sleep 30
adb exec-out screencap -p > shots/06_running2.png
adb shell input tap $((WW - TX)) $((HH*55/100)) # brake ~70%
sleep 15
adb exec-out screencap -p > shots/07_braking.png
adb shell dumpsys gfxinfo com.playrang.trainsim | head -30 > shots/gfxinfo.txt
# demo runs with the built-in autopilot: day (Agartala, 1:30) and night hill section (New Haflong, tunnels)
for RUN in "day 0 3 18" "night 6 8 16"; do
  set -- $RUN
  adb shell am force-stop com.playrang.trainsim
  adb shell am start -n com.playrang.trainsim/.MainActivity --ez demo true --ei dscale 30 --ei dstart $2 --ei dend $3
  for i in $(seq -w 1 $4); do sleep 14; adb exec-out screencap -p > shots/demo_$1_$i.png; done
  adb shell pidof com.playrang.trainsim || echo "DIED during demo $1"
done
PID=$(adb shell pidof com.playrang.trainsim)
adb logcat -d > shots/logcat.txt
grep -E "FATAL EXCEPTION|AndroidRuntime: " shots/logcat.txt | head -40
if [ -z "$PID" ]; then echo "APP DIED"; exit 1; fi
if grep -q "FATAL EXCEPTION" shots/logcat.txt; then echo "CRASH"; exit 1; fi
echo "SMOKE OK pid=$PID"
