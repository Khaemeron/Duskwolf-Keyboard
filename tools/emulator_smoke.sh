#!/usr/bin/env bash
# Drives the keyboard on an emulator: prints any crash, and small screenshots as base64.
# Run after layout, key, corner, card or panel changes; check the screenshots and crash sections.
P=hu.keyboard.proof.lycan
IME=$P/hu.keyboard.proof.KeyboardService
shot() {
  sleep 3
  adb exec-out screencap -p > /tmp/s.png
  convert /tmp/s.png -resize 25% -quality 55 /tmp/s.jpg
  echo "SHOT-BEGIN $1"; base64 -w 200 /tmp/s.jpg; echo "SHOT-END $1"
}
crashes() {
  echo "CRASH-BEGIN $1"; adb logcat -b crash -d | tail -60; echo "CRASH-END $1"; adb logcat -b all -c
}
# Stopping the app switches the keyboard off, so select it again each time.
open_pad() { adb shell am force-stop $P; sleep 2; adb shell ime enable $IME; adb shell ime set $IME; adb shell am start -W -n $P/hu.keyboard.proof.TypingActivity; sleep 4; adb shell input tap 540 ${FIELD_Y:-500}; sleep 2; echo "IME $(adb shell settings get secure default_input_method)"; }

adb root; sleep 3
adb shell wm size 1080x1920; adb shell wm density 420
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
adb shell settings put system accelerometer_rotation 0
adb install -r ui-demo/app/build/outputs/apk/release/app-release.apk
# The system takes a moment to notice a newly installed keyboard.
for i in $(seq 1 20); do sleep 3; adb shell ime enable $IME | grep -q "cannot" || break; done
adb shell ime list -a -s; adb shell ime set $IME
adb logcat -b all -c
start() { adb shell am force-stop $P; adb shell am start -W -n $P/hu.keyboard.proof.SettingsActivity; }
start; shot settings-first; crashes settings-first
# Dismiss the note, then open the Look tab (second of four at the bottom).
adb shell input keyevent 4; sleep 2; shot settings-home; crashes settings-home
adb shell input tap 405 1800; shot settings-look; crashes settings-look
# Settings-only pass.
