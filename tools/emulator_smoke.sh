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
# Stopping the app lets the preferences be written before the next look.
prefs() {
  adb shell am force-stop $P
  uid=$(adb shell stat -c %u /data/data/$P | tr -d '\r')
  adb shell mkdir -p /data/data/$P/shared_prefs
  echo "<?xml version=\"1.0\" encoding=\"utf-8\"?><map>$1</map>" > /tmp/p.xml
  adb push /tmp/p.xml /data/data/$P/shared_prefs/keyboard_settings_v1.xml
  adb shell chown -R $uid:$uid /data/data/$P/shared_prefs; adb shell restorecon -R /data/data/$P
}
open_pad; shot portrait; crashes portrait
# Trackpad: type "The", hold space, drag two steps left and type R, which gives "Trhe".
tap() { adb shell input tap $1 $2; sleep 1; }
open_pad; tap 487 1222; tap 646 1370; tap 275 1222
adb shell input motionevent DOWN 540 1667; sleep 1
adb shell input motionevent MOVE 505 1667; adb shell input motionevent MOVE 470 1667
shot trackpad-held
adb shell input motionevent UP 470 1667; sleep 1; tap 381 1222; shot trackpad-after; crashes trackpad
# The settings screen with the What's new note.
prefs ''; adb shell am force-stop $P; adb shell am start -W -n $P/hu.keyboard.proof.SettingsActivity; shot whats-new; crashes whats-new
# Lycan 3 run.
