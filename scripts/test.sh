#!/bin/bash
set -euo pipefail
# Only use this script on an isolated, unlocked Android emulator.
export PATH="${ANDROID_HOME:?}/platform-tools:$PATH"
[[ "${ANDROID_SERIAL:?Select an emulator first}" = emulator-* ]]
[[ "$(adb shell getprop ro.kernel.qemu)" = 1 ]]
./gradlew assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
mkdir -p release screenshots
adb shell am instrument -w cn.youshu.local.dev.test/cn.youshu.IsolatedRunner | tee release/tests.txt
grep -Eq 'OK \(19 tests\)' release/tests.txt
for f in $(adb shell run-as cn.youshu.local.dev ls files | grep -E '^[0-9][0-9]-[a-z-]+\.png$'); do
  adb exec-out run-as cn.youshu.local.dev cat "files/$f" > "screenshots/$f"
done
