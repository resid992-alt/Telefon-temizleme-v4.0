#!/usr/bin/env bash
set -euo pipefail
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
adb start-server
emulator -avd guardian -no-window -gpu swiftshader -noaudio -no-snapshot -no-boot-anim -camera-back none -camera-front none -memory 3072 -cores 2 >boot.txt 2>&1 &
pid=$!
function finish {
  timeout 8 adb logcat -d -s AndroidRuntime:E chromium:E TestRunner:E >errors.txt || true
  timeout 8 adb logcat -t 200 >system.txt || true
  timeout 8 adb emu kill || true
}
trap finish EXIT
for i in $(seq 1 90); do
  kill -0 "$pid" || { tail -60 boot.txt; exit 1; }
  if timeout 4 adb shell getprop sys.boot_completed | grep -q 1; then break; fi
  sleep 3
done
timeout 15 adb shell getprop sys.boot_completed | grep -q 1
timeout 15 adb shell input keyevent 82
timeout 15 adb shell svc wifi disable
timeout 15 adb shell svc data disable
timeout 60 adb install -t debug.apk
timeout 60 adb install -t tests.apk
timeout 180 adb shell am instrument -w -r az.temiz.cleaner.test/androidx.test.runner.AndroidJUnitRunner | tee device.txt
timeout 30 adb shell am start -W -n az.temiz.cleaner/az.temiz.MainActivity
sleep 5
timeout 15 adb exec-out screencap -p >panel.png
grep -Eq 'OK \([1-9][0-9]* tests?\)' device.txt
