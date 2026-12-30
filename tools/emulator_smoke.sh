#!/usr/bin/env bash
# Drives the Kiba keyboard on an emulator: prints any crash, and small screenshots as base64.
# Run after layout, key, corner, card or panel changes; check the screenshots and crash sections.
P=hu.keyboard.proof.kiba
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
# Dragging the trackpad below a one-line field turns Return into Select; pressing it must not crash.
open_pad; adb shell input motionevent DOWN 540 1667; sleep 1
adb shell input motionevent MOVE 540 1760; adb shell input motionevent UP 540 1760; sleep 1
shot select-key; adb shell input swipe 950 1667 950 1667 900; sleep 1; shot select-held; crashes select
# Upwards from the first field there is no text to move through, so Return should read Select.
open_pad; adb shell input motionevent DOWN 540 1667; sleep 1
adb shell input motionevent MOVE 540 1570; adb shell input motionevent UP 540 1570; sleep 1
shot select-up; adb shell input swipe 950 1667 950 1667 900; sleep 1; shot select-up-held; crashes select-up
# The strip is down on an empty field, up while a word is typed, down again once it is deleted.
open_pad; sleep 2; shot strip-down
tap 487 1222; tap 646 1370; shot strip-up
adb shell input swipe 1020 1519 1020 1519 900; sleep 3; shot strip-again; crashes strip
# Holding E offers nothing extra and types one e.
open_pad; adb shell input swipe 275 1222 275 1222 1500; shot held-e; crashes held-e
# Swipe t, h, e; then the symbol page and emoji.
open_pad; adb shell input motionevent DOWN 487 1222
for p in "527 1259" "567 1296" "607 1333" "646 1370" "553 1333" "460 1296" "367 1259" "275 1222"; do adb shell input motionevent MOVE $p; done
adb shell input motionevent UP 275 1222; shot swiped; crashes swipe
tap 100 1667; shot symbols; crashes symbols
tap 90 1810; shot emoji; crashes emoji
# Follow system, in light and dark, then with K.U.X.S.
adb shell cmd uimode night no; open_pad; shot light; crashes light
adb shell cmd uimode night yes; open_pad; shot dark; crashes dark
FIELD_Y=800 open_pad; shot dark-search; crashes dark-search
prefs '<boolean name="kuxs" value="true" />'; adb shell cmd uimode night yes; open_pad; shot kuxs-dark; crashes kuxs-dark
# Press keys with the effects on: letters, space, held Backspace.
adb shell input tap 646 1370; adb shell input tap 540 1667; adb shell input tap 431 1370; shot kuxs-bloom
tap 487 1222; adb shell input swipe 1020 1519 1020 1519 900; shot kuxs-typed; crashes kuxs-typed
adb shell cmd uimode night no; open_pad; shot kuxs-light; crashes kuxs-light
adb shell cmd uimode night yes
# Settings pages.
press() {
  adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb pull /sdcard/u.xml /tmp/u.xml > /dev/null
  at=$(python3 -c '
import re,sys
m=re.search(r"(?:text|content-desc)=\""+re.escape(sys.argv[1])+r"\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"",open("/tmp/u.xml").read())
if m: a,b,c,d=map(int,m.groups()); print((a+c)//2,(b+d)//2)' "$1")
  if [ -n "$at" ]; then adb shell input tap $at; sleep 2; else echo "MISSING $1"; fi
}
prefs ''; adb shell am force-stop $P; adb shell am start -W -n $P/hu.keyboard.proof.SettingsActivity; shot whats-new; crashes whats-new
press "Got it"; press "Look"; shot look; crashes look; press "Typing"; press "Correction and suggestions"; shot correction
press "System"; press "Enable keyboard"; shot setup; crashes settings
