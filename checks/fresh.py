#!/usr/bin/env python3
"""fresh: what a judge does. The release APK put on an emulator that has never had the game, with no permission granted for it.
The game has to ask for the room scan itself. This check presses Allow in PICO's own box, like a person, and then wins puzzle 1 by pinches.
The other checks install with every permission granted, so they cannot see this. DOWNSIDE_APK plays a downloaded file."""
import os, re, sys, time; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from emu import *
NEED = 'com.picovr.permission.SPATIAL_DATA'
want = 'the game asks for the room scan, and after Allow puzzle 1 is won by pinches'


def granted(): return f'{NEED}: granted=true' in adb('shell', 'dumpsys', 'package', APP)


def allow():
    """Press the button that says Allow. Found by its words in the screen's own description, not by a fixed place."""
    adb('shell', 'uiautomator', 'dump', '/sdcard/ask.xml'); x = adb('shell', 'cat', '/sdcard/ask.xml'); adb('shell', 'rm', '-f', '/sdcard/ask.xml')
    for m in re.finditer(r'<node [^>]*>', x):
        t = re.search(r'text="([^"]*)"', m[0]); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m[0])
        if t and b and re.match(r'(allow|while using|only this time)', t[1].strip(), re.I): l, u, r, d = map(int, b.groups()); adb('shell', 'input', 'tap', str((l + r) // 2), str((u + d) // 2)); return t[1]


need_emulator()
apk = os.environ.get('DOWNSIDE_APK') or os.path.join(ROOT, 'game/app/build/outputs/apk/release/app-release.apk')
adb('uninstall', APP)
if 'Success' not in adb('install', apk, timeout=60): done(False, 'the APK did not install', want)
if granted(): done(False, 'the permission was there before anybody asked', want)
pico('emulator', 'config', 'set', 'background', 'bedroom_day'); time.sleep(3); adb('logcat', '-c'); pico('app', 'launch', APP)
asked = None; t = time.time()
while time.time() - t < 25 and not granted():
    asked = allow() or asked; time.sleep(1)
if not granted(): done(False, 'no box came up in 25 s' if not asked else f'pressed "{asked}" and the permission is still missing', want)
if not until('READY', 25): done(False, f'pressed "{asked}", but the game never read the room', want)
tap(.5, .97); good, saw = solve(1)
done(good and not crashed(), f'asked, pressed "{asked}"; {saw}' + ('; crashed' if crashed() else ''), want)
