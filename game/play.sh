#!/bin/bash
# Let the game solve its own puzzles while filming. Usage: play.sh out.mp4 seconds [tempo]. Prints the log and a contact sheet.
A="$HOME/Library/Android/sdk/platform-tools/adb -s emulator-5554"; OUT=$1; T=${2:-55}
rm -f "$OUT"; $A logcat -c; pico-cli capture record --out "$OUT" -t $T --replace >/dev/null 2>&1 & R=$!
sleep 1.5; $A shell am broadcast -a com.downside.PINCH --ez auto true --ef tempo ${3:-1} >/dev/null
wait $R
$A logcat -d | grep -E "DOWNSIDE|FATAL" | sed 's/^.*DOWNSIDE *: //'
ffmpeg -v error -y -i "$OUT" -vf "fps=24/$T,scale=640:-1,tile=6x4" -frames:v 1 "${OUT%.mp4}.png"
