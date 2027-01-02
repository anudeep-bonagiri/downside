#!/usr/bin/env python3
"""edges: what a judge tries next, with real pinches on the installed build.
1 the wrong surface first, 2 many fast pinches during a fall, 3 the game starts the puzzle again and it can still be won,
4 leave with the home key and come back, launch a second time: the game still answers a pinch. No crash anywhere."""
import sys, os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from emu import *

need_emulator()
want = 'wrong pinch, fast pinches, a fresh start that can be won, leave and return: all handled, no crash'
if not start('bedroom_day'): done(False, 'the game never read the room', want)
tap(.5, .97)
if not until('LEVEL 1 ', 12): done(False, 'puzzle 1 never started', want)
time.sleep(1.5)
bad, seen = [], []
tap(.5, .12); time.sleep(.6); tap(.5, .12)                      # 1 the ceiling, which is not the answer here
seen.append('wrong pinch turned the room' if until('TURN', 4) else 'wrong pinch ignored')
for x, y in ((.2, .3), (.8, .3), (.5, .95), (.5, .12), (.3, .6), (.7, .6), (.5, .95), (.5, .12)):  # 2
    tap(x, y); time.sleep(.15)
seen.append(f'{len(lines("TURN"))} turns after 10 pinches')
if until('AGAIN', 25):                                            # 3 out of turns: from the top
    seen.append('game started the puzzle again')
    tap(.5, .97)                                                  # clears the old gaze: this tap still lands where the last one looked, and no pinch counts while the room resets
    time.sleep(3.5); tap(.5, .97); time.sleep(.6)
    z = level(1); homes = len(lines('HOME'))
    named = z['look'] and screen(z['look'][0])
    if named: tap(*named); time.sleep(.6); tap(*named)
    else: pinch(z['via'][0], z['answer'][0])
    if until('HOME', 14, homes): seen.append('then won it')
    else: bad.append('after the fresh start the planned pinch did not win puzzle 1')
else: bad.append('out of turns but the puzzle never started again in 25 s')
adb('shell', 'input', 'keyevent', 'KEYCODE_HOME'); time.sleep(2)  # 4 leave and come back
tap(.517, .589); time.sleep(.7); tap(.517, .589); time.sleep(1.5)  # PICO's own box, "Back to Home", takes every pinch until it is answered: Cancel
pico('app', 'launch', APP); time.sleep(5)
turns, levels = len(lines('TURN')), len(lines('LEVEL'))
tap(.5, .12); time.sleep(.6); tap(.5, .12); time.sleep(.6); tap(.5, .5); time.sleep(.6); tap(.5, .5)
if until('TURN', 6, turns) or until('LEVEL', 10, levels): seen.append('answers a pinch after leaving and coming back')
else: bad.append('after the home key and a second launch no pinch turned the room and no puzzle started')
if crashed(): bad.append('crashed')
done(not bad, '; '.join(bad + seen) if bad else '; '.join(seen), want)
