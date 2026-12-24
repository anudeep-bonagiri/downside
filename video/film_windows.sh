#!/bin/bash
# The opening: one flat window while the room behind it changes. Files is an app that comes with the emulator.
cd "$(dirname "$0")"; A="$HOME/Library/Android/sdk/platform-tools/adb -s emulator-5554"; bg(){ pico-cli emulator config set background $1 >/dev/null; }
$A shell am force-stop com.downside.game; $A shell am force-stop com.picoxr.browser; $A shell am force-stop com.picovr.settings; $A shell am force-stop com.android.documentsui; bg livingroom_day; sleep 3
(pico-cli capture record --out takes/windows.mp4 -t 34 --replace >/dev/null 2>&1) & sleep 4
pico-cli app launch com.android.documentsui >/dev/null; sleep 5; bg bedroom_day; sleep 7; bg museum_day; sleep 8; $A shell am force-stop com.android.documentsui; wait
