#!/bin/bash
# Read the whole script in one go. The mic is on only while it says RECORDING. Nothing leaves this Mac.
cd "$(dirname "$0")"; mkdir -p voice; printf '\033[8;52;150t'; sleep .5; clear
grep -v '^$' SCRIPT.md | sed -n '5,$p' | sed -E $'s/^## (.*)/\\\n\033[33m\\1\033[0m/; s/^([A-Z])/  \\1/'
echo; echo "  Leave a second between lines. Mess up? Pause, then say that whole line again."
read -r -p "  Press Enter to start recording. " _
for n in 3 2 1; do printf "  $n"; sleep 1; done; echo; echo "  RECORDING. Press q when you finish."
[ -f voice/read.wav ] && mv voice/read.wav "voice/read-$(date +%H%M%S).wav"
ffmpeg -v error -y -f avfoundation -i ":${MIC:-MacBook Pro Microphone}" -t 420 -ac 1 -ar 48000 voice/read.wav || { echo "  The mic did not open. Tell Claude."; exit 1; }
loud=$(ffmpeg -hide_banner -i voice/read.wav -af volumedetect -f null - 2>&1 | sed -n 's/.*max_volume: \(.*\) dB/\1/p')
if [ "${loud%.*}" -lt -45 ] 2>/dev/null || [ "$loud" = "-inf" ]; then echo "  That came out silent. Allow the mic for Terminal in System Settings, Privacy, Microphone, then run this again."; exit 1; fi
echo "  Saved. Checking it against the script..."; python3 split.py voice/read.wav
echo; echo "  Done. Tell Claude: voice is recorded."
