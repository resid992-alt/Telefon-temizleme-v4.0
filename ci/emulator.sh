#!/usr/bin/env bash
set -euo pipefail
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
image="system-images;android-$1;google_apis;x86_64"
sudo chmod 666 /dev/kvm
sdkmanager --install "$image" "emulator" >/dev/null
echo no | avdmanager create avd --name guardian --package "$image" --device pixel_4
emulator -avd guardian -no-window -gpu swiftshader_indirect -noaudio -no-snapshot -no-boot-anim -camera-back none -camera-front none -memory 3072 >boot.txt 2>&1 &
trap 'adb logcat -d -s AndroidRuntime:E chromium:E TestRunner:E >errors.txt || true; adb emu kill || true' EXIT
timeout 180 adb wait-for-device
timeout 420 bash -c 'until adb shell getprop sys.boot_completed | grep -q 1; do sleep 3; done'
adb shell input keyevent 82
adb shell svc wifi disable
adb shell svc data disable
adb install -t debug.apk
adb install -t tests.apk
adb shell am instrument -w -r az.temiz.cleaner.test/androidx.test.runner.AndroidJUnitRunner | tee device.txt
adb shell am start -W -n az.temiz.cleaner/az.temiz.MainActivity
sleep 5
adb exec-out screencap -p >panel.png
grep -Eq 'OK \([1-9][0-9]* tests?\)' device.txt
