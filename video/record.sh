#!/bin/bash
# Read the whole script in one go, or only some lines:  record.sh f1 f2 The mic is on only while it says RECORDING. Nothing leaves this Mac.
cd "$(dirname "$0")"; mkdir -p voice; printf '\033[8;52;160t'; sleep .5; clear
if [ $# -gt 0 ]; then python3 -c "import json,sys; L=json.load(open('lines.json')); print('\n\n'.join('  '+L[k].replace('. ','.\n  ') for k in sys.argv[1:]))" "$@"
else grep -v '^$' SCRIPT.md | sed -n '5,$p' | sed -E $'s/^## (.*)/\\\n\033[33m\\1\033[0m/; s/^([A-Z])/  \\1/'
fi
echo; echo "  Leave a second between lines. Mess up? Pause, then say that whole line again."
read -r -p "  Press Enter to start recording. " _
for n in 3 2 1; do printf "  $n"; sleep 1; done; echo; echo "  RECORDING. Press q when you finish."
out="voice/read-$(date +%m%d-%H%M%S).wav"
ffmpeg -v error -y -f avfoundation -i ":${MIC:-MacBook Pro Microphone}" -t 420 -ac 1 -ar 48000 "$out" || { echo "  The mic did not open. Check Privacy, Microphone in System Settings."; exit 1; }
loud=$(ffmpeg -hide_banner -i "$out" -af volumedetect -f null - 2>&1 | sed -n 's/.*max_volume: \(.*\) dB/\1/p')
if [ "${loud%.*}" -lt -45 ] 2>/dev/null || [ "$loud" = "-inf" ]; then echo "  That came out silent. Allow the mic for Terminal in System Settings, Privacy, Microphone, then run this again."; exit 1; fi
echo "  Saved. Checking it against the script..."; python3 split.py "$out" "$@"
echo; echo "  Done. The voice is recorded."
