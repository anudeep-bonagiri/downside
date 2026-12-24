#!/bin/bash
# Record the narration one line at a time. Each line can be redone until it sounds right. Say it your way.
cd "$(dirname "$0")"; mkdir -p voice; MIC="${MIC:-MacBook Pro Microphone}"
for k in ${@:-$(python3 -c "import json;print(*json.load(open('lines.json')))")}; do
  while true; do
    clear; echo; echo "  Line $k"; echo; python3 -c "import json,sys,textwrap;print(textwrap.fill(json.load(open('lines.json'))[sys.argv[1]],60,initial_indent='    ',subsequent_indent='    '))" "$k"; echo
    read -r -p "  Enter to record, s to skip: " a </dev/tty; [ "$a" = s ] && break
    echo "  RECORDING. Press q when done."; ffmpeg -v error -y -f avfoundation -i ":$MIC" -t 30 -ac 1 -ar 48000 "voice/$k.wav" </dev/tty; afplay "voice/$k.wav"
    read -r -p "  Enter to keep, r to redo: " a </dev/tty; [ "$a" = r ] || break
  done
done; echo "  Done. Now run: python3 video/build.py"
