#!/bin/bash
# The live proof: marbles land on the emulator's room six ways, then six aimed pinches turn gravity.
cd "$(dirname "$0")" && ./run.sh && python3 taps.py twice
