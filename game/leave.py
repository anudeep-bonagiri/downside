#!/usr/bin/env python3
"""What a player can do that a test forgets: a wrong start, the home key, and coming back. Real gaze and pinch taps on whatever build is installed.
PICO OS answers the home key with its own box, "Back to Home". Until it is answered it takes every pinch, so this test answers it.
The emulator uses the gaze of the tap before for each pinch, so every aim is set once and then pinched."""
import os, sys, time
sys.path.insert(0, os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'checks'))
from emu import *
CANCEL, CONFIRM, FLOOR = (.517, .589), (.517, .547), (.5, .97)
want = 'puzzle 1 won after a restart, after Cancel, and after leaving and coming back'


def aim(p): tap(*p); time.sleep(.7)
def win(n, sec=14):
    """Pinch the spot the game marks for puzzle n. True when the marble goes in the cup."""
    z = level(n); homes = len(lines('HOME'))
    for p in z['look']: aim(screen(p)); tap(*screen(p)); until('REST', 6, len(lines('REST')))
    return until('HOME', sec, homes)


need_emulator(); seen = []
if not start('bedroom_day'): done(False, 'the game never read the room', want)
aim(FLOOR); until('LEVEL 1 ', 12); time.sleep(1.5)
for p in ((.5, .12), (.5, .97), (.5, .12)):                       # three wrong turns: every turn is used up
    n = len(lines('TURN')); aim(p); tap(*p); until('TURN', 3, n); time.sleep(3)
if not until('AGAIN', 20): done(False, 'out of turns, and the puzzle did not start again', want)
aim(FLOOR); time.sleep(4)
if not win(1): done(False, 'the restarted puzzle was not won by its marked spot: ' + lines('TURN')[-1][:80], want)
seen.append('won after a restart')
until('LEVEL 2 ', 14); time.sleep(1.5); adb('shell', 'input', 'keyevent', 'KEYCODE_HOME'); time.sleep(2)
n = len(lines('PINCH')); aim(CANCEL); tap(*CANCEL); time.sleep(1.5); aim(FLOOR); tap(*FLOOR); time.sleep(1)
if len(lines('PINCH')) == n: done(False, 'no pinch reaches the game after Cancel', want)
if not win(2): done(False, 'puzzle 2 was not won after Cancel: ' + lines('TURN')[-1][:80], want)
seen.append('puzzle 2 won after the home key and Cancel')
until('LEVEL 3 ', 14); time.sleep(1.5); adb('shell', 'input', 'keyevent', 'KEYCODE_HOME'); time.sleep(2)
aim(FLOOR); aim(CONFIRM); n = len(lines('PINCH')); tap(*CONFIRM); time.sleep(3); tap(*FLOOR); time.sleep(1)
if len(lines('PINCH')) > n: done(False, 'Confirm did not leave the game', want)
pico('app', 'launch', APP); time.sleep(4); aim(FLOOR); tap(*FLOOR); time.sleep(1)
if len(lines('PINCH')) == n: done(False, 'no pinch reaches the game after coming back', want)
if not win(3): done(False, 'puzzle 3 was not won after leaving and coming back: ' + lines('TURN')[-1][:80], want)
seen.append('puzzle 3 won after leaving and coming back')
done(not crashed(), '; '.join(seen) + ('; crashed' if crashed() else ''), want)
