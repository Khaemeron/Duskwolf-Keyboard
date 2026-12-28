#!/usr/bin/env bash
# Screenshots of the split and full keyboard on a tall phone with a camera cutout.
P=hu.keyboard.proof
PREFS=keyboard_settings_v1
IME=$P/.KeyboardService
shot() {
  sleep 4
  adb exec-out screencap -p > /tmp/s.png
  convert /tmp/s.png -resize 35% -quality 55 /tmp/s.jpg
  echo "SHOT-BEGIN $1"; base64 -w 200 /tmp/s.jpg; echo "SHOT-END $1"
  echo "CRASH-BEGIN $1"; adb logcat -b crash -d | tail -60; echo "CRASH-END $1"; adb logcat -b all -c
}
open_pad() { adb shell am force-stop $P; sleep 2; adb shell ime enable $IME; adb shell ime set $IME; adb shell am start -W -n $P/.TypingActivity; sleep 4; adb shell input tap $1 $2; sleep 2; }
split() {
  adb shell am force-stop $P
  uid=$(adb shell stat -c %u /data/data/$P | tr -d '\r')
  adb shell mkdir -p /data/data/$P/shared_prefs
  echo "<?xml version=\"1.0\" encoding=\"utf-8\"?><map><boolean name=\"split\" value=\"$1\" /></map>" > /tmp/p.xml
  adb push /tmp/p.xml /data/data/$P/shared_prefs/$PREFS.xml
  adb shell chown -R $uid:$uid /data/data/$P/shared_prefs; adb shell restorecon -R /data/data/$P
}
adb root; sleep 3
adb shell wm size 1080x2340; adb shell wm density 420
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
adb shell cmd overlay enable com.android.internal.display.cutout.emulation.tall
adb shell settings put system accelerometer_rotation 0
adb shell cmd window fixed-to-user-rotation enabled
adb install -r ui-demo/app/build/outputs/apk/release/app-release.apk
for i in $(seq 1 20); do sleep 3; adb shell ime enable $IME | grep -q "cannot" || break; done
adb shell ime list -a -s; adb shell ime set $IME
adb logcat -b all -c
split true; open_pad 540 500; shot portrait-split
adb shell cmd window user-rotation lock 1; sleep 5; adb shell dumpsys window displays | grep -E "cur=|rotation" | head -3
open_pad 900 400; shot landscape-split
split false; open_pad 900 400; shot landscape-full
adb shell cmd window user-rotation lock 3; sleep 5; adb shell dumpsys window displays | grep -E "cur=|rotation" | head -3
split true; open_pad 900 400; shot landscape-split-flipped
