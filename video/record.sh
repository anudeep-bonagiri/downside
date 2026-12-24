#!/bin/bash
# Read the whole script in one go. The mic is on only while it says RECORDING. Nothing leaves this Mac.
cd "$(dirname "$0")"; mkdir -p voice; clear; sed -n '3,$p' SCRIPT.md
echo; read -r -p "  Scroll up to the top. Press Enter to start recording. " _
for n in 3 2 1; do echo "  $n"; sleep 1; done; echo "  RECORDING. Press q when you finish."
ffmpeg -v error -y -f avfoundation -i ":${MIC:-MacBook Pro Microphone}" -t 420 -ac 1 -ar 48000 voice/read.wav && echo "  Saved. Checking it against the script..." && python3 split.py voice/read.wav
echo; echo "  Done. Tell Claude: voice is recorded."
