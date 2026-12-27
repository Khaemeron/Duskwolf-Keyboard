#!/usr/bin/env bash
# Drives the keyboard on an emulator: prints any crash, and small screenshots as base64.
P=hu.keyboard.proof.fenrir
IME=$P/hu.keyboard.proof.KeyboardService
command -v convert >/dev/null || sudo apt-get install -y -qq imagemagick >/dev/null
shot() {
  sleep 3
  adb exec-out screencap -p > /tmp/s.png
  convert /tmp/s.png -resize 25% -quality 55 /tmp/s.jpg
  echo "SHOT-BEGIN $1"; base64 -w 200 /tmp/s.jpg; echo "SHOT-END $1"
}
crashes() {
  echo "CRASH-BEGIN $1"; adb logcat -b crash -d | tail -60; echo "CRASH-END $1"; adb logcat -b all -c
}
open_pad() { adb shell am force-stop $P; adb shell ime set $IME; adb shell am start -W -n $P/hu.keyboard.proof.TypingActivity; sleep 4; adb shell input tap 540 500; sleep 2; }

adb root; sleep 3
adb shell wm size 1080x2340; adb shell wm density 420
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
adb shell settings put system accelerometer_rotation 0
adb install -r ui-demo/app/build/outputs/apk/release/app-release.apk
# The system takes a moment to notice a newly installed keyboard.
for i in $(seq 1 20); do sleep 3; adb shell ime enable $IME | grep -q "cannot" || break; done
adb shell ime list -a -s; adb shell ime set $IME
adb logcat -b all -c
open_pad; shot portrait; crashes start
# Emoji key, bottom left of the board.
adb shell input tap ${EMOJI_X:-117} ${EMOJI_Y:-2140}; shot emoji-tap; crashes emoji-tap
open_pad; adb shell input swipe ${EMOJI_X:-117} ${EMOJI_Y:-2140} ${EMOJI_X:-117} ${EMOJI_Y:-2140} 1000; shot emoji-hold; crashes emoji-hold
# Split keyboard in landscape.
adb shell am force-stop $P
uid=$(adb shell stat -c %u /data/data/$P | tr -d '\r')
adb shell mkdir -p /data/data/$P/shared_prefs
echo '<?xml version="1.0" encoding="utf-8"?><map><boolean name="split" value="true" /></map>' > /tmp/p.xml
adb push /tmp/p.xml /data/data/$P/shared_prefs/keyboard_settings_v1.xml
adb shell chown -R $uid:$uid /data/data/$P/shared_prefs; adb shell restorecon -R /data/data/$P
adb shell settings put system user_rotation 1
open_pad; shot landscape-split; crashes landscape
