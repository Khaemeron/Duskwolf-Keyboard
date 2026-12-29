#!/usr/bin/env bash
# Recompresses the built APK with zopfli and signs it again. The only key used is the
# throwaway one Gradle made for this build; nothing is stored.
set -euo pipefail
apk=$1
tools="$ANDROID_HOME/build-tools/36.0.0"
"$tools/zipalign" -P 16 -f -z 4 "$apk" "$apk.small"
"$tools/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android "$apk.small"
"$tools/apksigner" verify "$apk.small"
"$tools/zipalign" -c -P 16 4 "$apk.small"
echo "APK bytes: $(stat -c %s "$apk") before, $(stat -c %s "$apk.small") after"
mv "$apk.small" "$apk"
rm -f "$apk.small.idsig"
