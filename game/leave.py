#!/usr/bin/env python3
"""What a player can do that a test forgets: a wrong start, the home key, and coming back. Real gaze and pinch taps on whatever build is installed.
PICO OS answers the home key with its own box, "Back to Home". Until it is answered it takes every pinch, so this test answers it.
The emulator uses the gaze of the tap before for each pinch, so every aim is set once and then pinched."""
import os, sys, time
sys.path.insert(0, os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'checks'))
from emu import *
CANCEL, CONFIRM, FLOOR = (.517, .589), (.517, .547), (.5, .97)
want = 'puzzle 1 won after the home key, Cancel, three wrong turns and a restart; puzzle 2 won after leaving and coming back'


def aim(p): tap(*p); time.sleep(.7)
def win(n, sec=14):
    """Pinch the spots the game marks for puzzle n. True when the marble goes in the cup."""
    z = level(n); homes = len(lines('HOME'))
    for i, p in enumerate(z['look']):
        rests = len(lines('REST')); aim(screen(p)); tap(*screen(p))
        if i < len(z['look']) - 1: until('REST', 8, rests)
    return until('HOME', sec, homes)


need_emulator(); seen = []
if not start('bedroom_day'): done(False, 'the game never read the room', want)
aim(FLOOR); until('LEVEL 1 ', 12); time.sleep(1.5)
adb('shell', 'input', 'keyevent', 'KEYCODE_HOME'); time.sleep(2)
n = len(lines('PINCH')); tap(*FLOOR); time.sleep(1)
if len(lines('PINCH')) > n: done(False, 'the home key opened nothing', want)
aim(CANCEL); tap(*CANCEL); time.sleep(1.5)                         # the next pinch lands behind the box: the first wrong turn
WRONG = (.5, .12) if level(1)['answer'][0][1] < .7 else (.6, .3)        # the ceiling, unless that is where the cup is: then the wall ahead
for p in (WRONG, FLOOR, WRONG, FLOOR, WRONG):
    if lines('AGAIN'): break
    k = len(lines('TURN')); aim(p); tap(*p); until('TURN', 2, k); until('AGAIN', 3)
if len(lines('PINCH')) == n: done(False, 'no pinch reaches the game after Cancel', want)
if not until('AGAIN', 12): done(False, 'out of turns, and the puzzle did not start again', want)
aim(FLOOR)                                                         # while the room resets and no pinch counts: this one still carries the gaze of the last wrong turn
time.sleep(4); aim(FLOOR)                                          # the floor is down again, so this changes nothing
if not win(1): done(False, 'the restarted puzzle was not won by its marked spot: ' + lines('TURN')[-1][:80], want)
seen.append('home key and Cancel, wrong turns, a restart, and puzzle 1 won')
until('LEVEL 2 ', 14); time.sleep(1.5); adb('shell', 'input', 'keyevent', 'KEYCODE_HOME'); time.sleep(2)
aim(CONFIRM); tap(*CONFIRM); time.sleep(3); n = len(lines('PINCH')); aim(FLOOR); tap(*FLOOR); time.sleep(1)
if len(lines('PINCH')) > n: done(False, 'Confirm did not leave the game', want)
pico('app', 'launch', APP); time.sleep(4); aim(FLOOR); tap(*FLOOR); time.sleep(1)
if len(lines('PINCH')) == n: done(False, 'no pinch reaches the game after coming back', want)
if not win(2): done(False, 'puzzle 2 was not won after leaving and coming back: ' + lines('TURN')[-1][:80], want)
seen.append('home key and Confirm, back in, and puzzle 2 won')
done(not crashed(), '; '.join(seen) + ('; crashed' if crashed() else ''), want)
