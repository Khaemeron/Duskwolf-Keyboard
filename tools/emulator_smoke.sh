#!/usr/bin/env bash
# Walks the Throne Room on an emulator: prints any crash, and small screenshots as base64.
P=io.github.khaemeron.moonring
shot() {
  sleep 3
  adb exec-out screencap -p > /tmp/s.png
  convert /tmp/s.png -resize 25% -quality 55 /tmp/s.jpg
  echo "SHOT-BEGIN $1"; base64 -w 200 /tmp/s.jpg; echo "SHOT-END $1"
}
crashes() {
  echo "CRASH-BEGIN $1"; adb logcat -b crash -d | tail -60; echo "CRASH-END $1"; adb logcat -b all -c
}
start() { adb shell am force-stop $P; adb shell am start -W -n $P/.LauncherActivity; }
# Taps the middle of the first control showing this text, scrolling down to find it.
press() {
  for i in 1 2 3 4; do
    adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb pull /sdcard/u.xml /tmp/u.xml > /dev/null
    at=$(python3 -c '
import re,sys
m=re.search(r"text=\""+re.escape(sys.argv[1])+r"\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"",open("/tmp/u.xml").read(),re.I)
if m: a,b,c,d=map(int,m.groups()); print((a+c)//2,(b+d)//2)' "$1")
    if [ -n "$at" ]; then adb shell input tap $at; sleep 2; return; fi
    adb shell input swipe 540 1750 540 1350 300; sleep 1
  done
  echo "MISSING $1"
}
adb shell wm size 1080x1920; adb shell wm density 420
adb install -r app/build/outputs/apk/release/app-release.apk
adb logcat -b all -c
start; shot whats-new
press "Got it"; shot throne; crashes throne
# The front moon of the ring.
adb shell input tap 540 850; sleep 2; shot card; crashes card
press "Confirm Pack"; shot sworn; crashes sworn
start; shot relaunch; crashes relaunch
press "Purge &amp; Re-Oath"; shot app-info; crashes app-info
adb shell input keyevent 4; start; shot reopened
press "Reset pack only"; shot reset; crashes reset
