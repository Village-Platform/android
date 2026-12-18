#!/usr/bin/env bash
# Builds the release (R8) APK against production, signs it with the debug key if the upload key isn't set
# up, and installs it on a device (default: the emulator). Then open every main screen by hand and run
#   adb logcat -d | grep -A3 "FATAL EXCEPTION"
# A debug-signed release can't be updated from Play: uninstall it afterwards.
# Usage: scripts/release-smoke.sh [adb serial]
set -euo pipefail
cd "$(dirname "$0")/.."
SERIAL=${1:-${ANDROID_SERIAL:-emulator-5554}}
./gradlew -q assembleRelease -PAGHOUR_API_URL_DEBUG=https://aghour-staging.dorfsys.com/api/v1/ \
  -PAGHOUR_API_URL_RELEASE=https://aghour.dorfsys.com/api/v1/
OUT=app/build/outputs/apk/release
APK=$OUT/app-release.apk
if [ ! -f "$APK" ]; then
  BT=$(ls -d "${ANDROID_HOME:-$HOME/Android/Sdk}"/build-tools/* | sort -V | tail -1)
  "$BT/zipalign" -f -p 4 "$OUT/app-release-unsigned.apk" "$OUT/app-release-aligned.apk"
  "$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias androiddebugkey --out "$OUT/app-release-debugsigned.apk" "$OUT/app-release-aligned.apk"
  APK=$OUT/app-release-debugsigned.apk
  echo "Signed with the debug key (no upload key set up): $APK"
fi
adb -s "$SERIAL" logcat -c
adb -s "$SERIAL" install -r "$APK"
adb -s "$SERIAL" shell monkey -p com.aghourservices -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
echo "Installed and launched on $SERIAL. Now open every main screen, then:"
echo "  adb -s $SERIAL logcat -d | grep -A3 'FATAL EXCEPTION' | grep -A3 'Process: com.aghourservices,'"
