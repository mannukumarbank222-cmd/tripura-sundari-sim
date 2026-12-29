#!/bin/bash
# Emulator smoke test for Rang Recharge: full demo flow on a 720x1640 screen, with screenshots.
set -x
cd "$(dirname "$0")"
PKG=com.playrang.recharge
mkdir -p shots
UI() { python3 ui.py "$@"; }
shot() { sleep 1; adb exec-out screencap -p > "shots/$1.png"; }
hide_ime() { if adb shell dumpsys input_method | grep -q "mInputShown=true"; then adb shell input keyevent 4; sleep 1; fi; }
# tap <mode> <value> [last]: find (scrolling down if needed) and tap
tap() {
  for i in 1 2 3 4 5 6; do
    P=$(UI "$@")
    if [ -n "$P" ]; then adb shell input tap $P; sleep 1.5; return 0; fi
    adb shell input swipe 360 1150 360 650 300; sleep 1
  done
  echo "NOT FOUND: $*"; adb exec-out screencap -p > "shots/notfound_$(date +%s).png"; return 1
}
type_into() { tap desc "$1" || return 1; adb shell input text "$2"; sleep 0.5; hide_ime; }
crashed() { adb logcat -d | grep -q "FATAL EXCEPTION"; }

adb shell wm size 720x1640; adb shell wm density 320; sleep 2
adb install -r ../smoke.apk || exit 1
adb logcat -c
adb shell am start -n $PKG/.MainActivity; sleep 6
shot 00_language
tap text "English" || exit 1
shot 01_intro
tap text "Skip" || exit 1
type_into "Full name" "Mannu%sKumar"
type_into "Mobile number" "9876828610"
type_into "Password" "rang2026"
type_into "Confirm password" "rang2026"
type_into "4-digit app PIN" "4826"
type_into "Confirm PIN" "4826"
type_into "Your answer" "Bank%sSchool"
tap text "Create account" last || exit 1
sleep 2; shot 02_home
tap desc "Recharge" || exit 1
type_into "Mobile number" "9876828610"
sleep 1; shot 03_mobile_recharge
tap desc "₹349" || exit 1
sleep 1; shot 04_confirm_payment
B=$(UI desc "Slide to proceed" bounds)
set -- $B; Y=$(( ($2+$4)/2 ))
adb shell input swipe $(( $1+45 )) $Y $(( $3-10 )) $Y 900
sleep 2; shot 05_demo_upi_chooser
P=$(UI desc "PhonePe"); [ -n "$P" ] || exit 1
adb shell input tap $P; sleep 0.6; adb exec-out screencap -p > shots/06_processing.png
sleep 5; shot 07_recharge_success
tap text "Reports" last || exit 1
sleep 1; shot 08_reports
adb shell input keyevent 4; sleep 1
tap desc "Services" || exit 1
shot 09_services
tap desc "More" || exit 1
tap desc "Help & Support" || exit 1
shot 10_support
adb shell input keyevent 4; sleep 1
tap desc "Language" || exit 1
tap text "हिन्दी (Hindi)" || exit 1
tap desc "होम" || exit 1
sleep 1; shot 11_home_hindi
# relaunch: PIN lock, 5 wrong tries -> 30 s wait, then correct PIN
adb shell am force-stop $PKG; adb shell am start -n $PKG/.MainActivity; sleep 4
shot 12_lock
for t in 1 2 3 4 5; do for k in 1 3 5 7; do P=$(UI text $k); adb shell input tap $P; sleep 0.3; done; sleep 1; done
shot 13_lockout
sleep 31
for k in 4 8 2 6; do P=$(UI text $k); adb shell input tap $P; sleep 0.4; done
sleep 2; shot 14_unlocked_home
adb logcat -d > shots/logcat.txt
grep -E "FATAL EXCEPTION|AndroidRuntime: " shots/logcat.txt | head -40
PID=$(adb shell pidof $PKG)
if crashed; then echo "CRASH"; exit 1; fi
if [ -z "$PID" ]; then echo "APP DIED"; exit 1; fi
echo "SMOKE OK pid=$PID"
