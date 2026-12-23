#!/bin/sh
# Installs the optimized release build and checks that it starts and stays open.
set -eu
app=io.github.andrics.chinesewriting
mkdir -p app/build/screenshots
adb uninstall "$app" || true
adb install app/build/outputs/apk/release/app-release.apk
adb logcat -c
adb shell am start -W -n "$app/.MainActivity"
sleep 8
adb exec-out screencap -p > app/build/screenshots/device-release.png
if ! adb shell pidof "$app"; then
    adb logcat -d -s AndroidRuntime:E
    echo "The release build crashed" >&2
    exit 1
fi
