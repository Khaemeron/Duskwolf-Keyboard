#!/usr/bin/env bash
# Recompresses the built APK with zopfli and signs it again with a throwaway key that is
# made here and deleted right after; nothing is stored.
set -euo pipefail
apk=$1
tools="$ANDROID_HOME/build-tools/36.0.0"
keys=$(mktemp -d)
trap 'rm -rf "$keys"' EXIT
keytool -genkeypair -keystore "$keys/once.p12" -storepass throwaway -alias once \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Duskwolf throwaway" >/dev/null 2>&1
"$tools/zipalign" -P 16 -f -z 4 "$apk" "$apk.small"
"$tools/apksigner" sign --ks "$keys/once.p12" --ks-key-alias once \
  --ks-pass pass:throwaway "$apk.small"
"$tools/apksigner" verify "$apk.small"
"$tools/zipalign" -c -P 16 4 "$apk.small"
echo "APK bytes: $(stat -c %s "$apk") before, $(stat -c %s "$apk.small") after"
mv "$apk.small" "$apk"
rm -f "$apk.small.idsig"
