#!/usr/bin/env bash
# Drives the keyboard on an emulator: prints any crash, and small screenshots as base64.
# Run after layout, key, corner, card or panel changes; check the screenshots and crash sections. Delta 1.
P=hu.keyboard.proof.delta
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
open_pad; shot portrait; crashes start
# Type "hello", finishing with a tap in the gap between two keys, then drive the space-bar trackpad.
tap() { adb shell input tap $1 $2; sleep 0.4; }
tap 760 1368; tap 288 1220; tap 960 1368; tap 960 1368; tap 916 1220; tap 120 1220; shot typed; crashes typed
adb shell input motionevent DOWN 540 1664; sleep 1; shot trackpad
adb shell input motionevent MOVE 470 1664; adb shell input motionevent MOVE 400 1664
adb shell input motionevent UP 400 1664; shot after-trackpad; crashes trackpad
# Emoji key, bottom left of the board.
adb shell input tap ${EMOJI_X:-124} ${EMOJI_Y:-1804}; shot emoji-tap; crashes emoji-tap
open_pad; adb shell input swipe ${EMOJI_X:-124} ${EMOJI_Y:-1804} ${EMOJI_X:-124} ${EMOJI_Y:-1804} 1000; shot emoji-hold; crashes emoji-hold
# Split keyboard in landscape.
adb shell am force-stop $P
uid=$(adb shell stat -c %u /data/data/$P | tr -d '\r')
adb shell mkdir -p /data/data/$P/shared_prefs
echo '<?xml version="1.0" encoding="utf-8"?><map><boolean name="split" value="true" /></map>' > /tmp/p.xml
adb push /tmp/p.xml /data/data/$P/shared_prefs/keyboard_settings_v1.xml
adb shell chown -R $uid:$uid /data/data/$P/shared_prefs; adb shell restorecon -R /data/data/$P
shot_split() { open_pad; shot $1; crashes $1; }
shot_split portrait-split
adb shell wm size 1920x1080
FIELD_Y=500 shot_split landscape-split
# The settings Test screen with the keyboard switched on and selected.
adb shell wm size 1080x1920; open_pad; adb shell input keyevent 4; adb shell am start -W -n $P/hu.keyboard.proof.SettingsActivity; shot settings-test; crashes settings-test
