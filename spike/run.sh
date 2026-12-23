#!/bin/bash
# Build, install, launch the spike on the running emulator and print its self test.
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home" ANDROID_HOME="$HOME/Library/Android/sdk" PICO_HOME="$HOME/Library/PICO/sdk"
A="$ANDROID_HOME/platform-tools/adb -s ${1:-emulator-5554}"; P=com.pico.spatial.sample.spatialmesh
$HOME/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle :app:assembleDebug --console=plain > build.log 2>&1 || { grep -E "^e: |went wrong" -A3 build.log; exit 1; }
$A install -r -g app/build/outputs/apk/debug/app-debug.apk | tail -1
$A shell am force-stop $P; $A logcat -c
pico-cli app launch $P >/dev/null
for i in $(seq 1 50); do $A logcat -d -s DOWNSIDE | grep -q SELFTEST && break; sleep 1.5; done
$A logcat -d -s DOWNSIDE | sed 's/^.*DOWNSIDE: //' | grep -v beginning
$A logcat -d -s DOWNSIDE | grep -q "SELFTEST 6 of 6"
