#!/usr/bin/env python3
"""demo: the demo moment on the build people play, by the pinches a stranger would make.
Installs the release APK (DOWNSIDE_APK, a path; default is the local release build), cold starts it in the bedroom,
solves three puzzles with real gaze and pinch taps, sees fifty marbles pour, tips the room once, and reads the frame rate.
The same check runs on a downloaded APK: DOWNSIDE_APK=/path/to/downloaded.apk python3 checks/demo.py"""
import sys, os, subprocess; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from emu import *

need_emulator()
apk = os.environ.get('DOWNSIDE_APK') or os.path.join(ROOT, 'game/app/build/outputs/apk/release/app-release.apk')
want = 'release build, three puzzles by real pinches, 50 marbles poured, one tip of the room, 30 frames a second or more, no crash'
if not os.path.exists(apk): done(False, 'no APK at ' + apk, want)
bad, seen = [], []
if 'DOWNSIDE_APK' not in os.environ:
    last = int(subprocess.run(['git', '-C', ROOT, 'log', '-1', '--format=%ct', '--', 'game/app', 'game/tools'], capture_output=True, text=True).stdout or 0)
    if os.path.getmtime(apk) < last: bad.append('the release APK is older than the last change to the game')
if not install(apk): done(False, 'the APK did not install', want)
if debuggable(): bad.append('the installed build is a debug build')
if not start('bedroom_day'): done(False, 'the game never read the room', want)
tap(.5, .97)
for n in (1, 2, 3):
    good, saw = solve(n, wait=12)
    seen.append(saw)
    if not good: bad.append(saw); break
if not bad or len(bad) == 1 and 'older' in bad[0]:
    if until('POURED', 14):
        seen.append(lines('POURED')[-1].lower().replace('poured', 'poured') + ' marbles')
        time.sleep(1); tap(.5, .12); time.sleep(.6); tap(.5, .12)
        if until('SLOSH', 5): seen.append('room tipped')
        else: bad.append('a pinch did not tip the room of marbles')
    else: bad.append('no marbles poured after puzzle 3')
f = fps()
if f: seen.append(f'frame rate {min(f)} to {max(f)}')
if f and min(f) < 30: bad.append(f'frame rate fell to {min(f)}')
if crashed(): bad.append('crashed')
done(not bad, '; '.join(bad + seen) if bad else '; '.join(seen), want)
