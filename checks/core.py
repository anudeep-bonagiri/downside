#!/usr/bin/env python3
"""core: pinches alone solve the ring puzzle. No autoplay, no debug hook.
In two emulator rooms, a cold start, then puzzles 1 and 2 solved with `pico-cli emulator input tap --source eye_hand` only.
The game should name, for each planned turn, a spot in view that turns the room the right way (` look (x,y,z), ...` at the end of its LEVEL line).
When it does not, this check aims by itself at the face under the planned landing."""
import sys, os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from emu import *

need_emulator()
seen, ok = [], True
for room in ('bedroom_day', 'livingroom_day'):
    if not start(room):
        seen.append(f'{room}: the game never read the room'); ok = False; continue
    tap(.5, .97)  # park the gaze on the floor before the puzzle starts
    for n in (1, 2):
        good, saw = solve(n)
        seen.append(f'{room}: {saw}'); ok = ok and good
        if not good: break
    if crashed(): seen.append(f'{room}: crashed'); ok = False
done(ok, '; '.join(seen), 'puzzles 1 and 2 solved by real pinches alone in both rooms')
