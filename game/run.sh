#!/bin/bash
# Build the game, install it on the running emulator and launch it.
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home" ANDROID_HOME="$HOME/Library/Android/sdk" PICO_HOME="$HOME/Library/PICO/sdk"
A="$ANDROID_HOME/platform-tools/adb -s ${1:-emulator-5554}"; P=com.downside.game
[ "$($A get-state 2>/dev/null)" = device ] || { echo "No emulator running. Start it: pico-cli emulator start downside"; exit 1; }
python3 tools/materials.py || exit 1
$HOME/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle :app:assembleDebug --console=plain > build.log 2>&1 || { grep -E "^e: |went wrong|rror" -A3 build.log | cut -c1-300 | head -40; exit 1; }
$A install -r -g app/build/outputs/apk/debug/app-debug.apk | tail -1
$A shell am force-stop com.pico.spatial.sample.spatialmesh; $A shell am force-stop $P; $A logcat -c
pico-cli app launch $P >/dev/null
for i in $(seq 1 25); do $A logcat -d -s DOWNSIDE | grep -q READY && break; sleep 1; done
$A logcat -d -s DOWNSIDE | sed 's/^.*DOWNSIDE: //' | grep -v beginning
$A logcat -d -b crash | grep -E "FATAL|Exception|at com.downside" | head -8
