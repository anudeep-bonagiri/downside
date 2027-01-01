#!/usr/bin/env python3
"""Play the real game on the running emulator and check it.
Two rooms solved by autoplay, then level 1 solved with a real gaze and pinch, then the cup reached without its ring. Takes about two minutes."""
import os, re, subprocess, sys, time
A = [os.path.expanduser('~/Library/Android/sdk/platform-tools/adb'), '-s', 'emulator-5554']; APP = 'com.downside.game'
adb = lambda *a: subprocess.run(A + list(a), capture_output=True, text=True).stdout
pico = lambda *a: subprocess.run(['pico-cli', *a], capture_output=True, text=True).stdout
log = lambda: [l.split('DOWNSIDE: ', 1)[1] for l in adb('logcat', '-d', '-s', 'DOWNSIDE').splitlines() if 'DOWNSIDE: ' in l]
def until(word, sec):
    t = time.time()
    while time.time() - t < sec:
        if any(l.startswith(word) for l in log()): return True
        time.sleep(.25)
    return False
def tap(x, y): pico('emulator', 'input', 'tap', '--source', 'eye_hand', '--x', f'{x:.3f}', '--y', f'{y:.3f}')
def start(room):
    adb('shell', 'am', 'force-stop', APP); pico('emulator', 'config', 'set', 'background', room); time.sleep(3)
    adb('logcat', '-c'); pico('app', 'launch', APP); return until('READY', 25)
bad = 0
def check(name, ok, note=''):
    global bad; bad += not ok; print(('PASS ' if ok else 'FAIL ') + name + (': ' + note if note else ''), flush=True)

WANT = 5
for room in ('livingroom_day', 'bedroom_day'):
    ok = start(room); until('LEVEL 1', 10)
    adb('shell', 'am', 'broadcast', '-a', 'com.downside.PINCH', '--ez', 'auto', 'true', '--ef', 'tempo', '3'); t0 = time.time(); until(f'HOME level {WANT} ', 60); took = time.time() - t0
    L = log(); homes = [l for l in L if l.startswith('HOME')]; best = [l for l in homes if (m := re.search(r'used (\d+) best (\d+)', l)) and m[1] == m[2]]
    off, air = ([float(re.search(w + r' (-?[\d.]+)', l)[1]) for l in L if l.startswith('REST')] for w in ('off', 'gap')); fps = [int(l.split()[1]) for l in L if l.startswith('FPS')]
    again = sum(l.startswith('AGAIN') for l in L); crash = 'FATAL' in adb('logcat', '-d', '-b', 'crash') and APP in adb('logcat', '-d', '-b', 'crash')
    ringless = [l.split()[1] for l in L if l.startswith('LEVEL') and ' rings 0' in l and not l.startswith('LEVEL 1 ')]
    # A puzzle without its ring is the game's own last resort when a start gives no fair ring (search in Game.kt). It is allowed, and it is printed.
    check(room, ok and len(ringless) <= 1 and len(homes) >= WANT and len(best) == len(homes) and not again and not crash and off and max(air) < .02,
          f'{len(homes)} puzzles in a row solved in {took:.0f} s at triple speed with the planned answer, {again} failed, landings at most {max(off or [0])*100:.1f} cm off plan and {max(air or [0])*100:.1f} cm off the surface, '
          f'{sum("POURED" in l for l in L)} pours of 50, frame rate {min(fps)} to {max(fps)}, '
          f'{len({re.search("rests (.*) answer", l)[1] for l in L if l.startswith("LEVEL")})} different of {sum(l.startswith("LEVEL") for l in L)}, without a ring after the first: {len(ringless)}' + (f' (note: puzzle {", ".join(ringless)} fell back to a cup with no ring, which the game allows)' if ringless else ''))

start('bedroom_day'); tap(.5, .97)           # before the puzzle starts, only to park the gaze on the floor
until('LEVEL 1', 10); time.sleep(1.5)
c = [float(v) for v in re.search(r'cup \(([^)]*)\)', next(l for l in log() if l.startswith('LEVEL 1')))[1].split(',')]
x, y = .5 + c[0] / -c[2] / 1.6, .5 - (c[1] - 1.65) / -c[2] / 1.6
tap(x, y); time.sleep(.6); tap(x, y)         # the emulator uses the old gaze for the first pinch
won = until('HOME level 1', 8); turns = [l for l in log() if l.startswith('TURN')]
check('real gaze and pinch solves level 1', won, (turns[-1] if turns else 'no turn seen')[:70])
# The dark cup needs a puzzle with a ring. When the room gave one without, finish it through the hook and take the next.
dark, n, skipped = False, 2, []
while n <= 4:
    if not until(f'LEVEL {n} ', 40): break
    time.sleep(2); ring = ' rings 0' not in next(l for l in log() if l.startswith(f'LEVEL {n} '))
    adb('shell', 'am', 'broadcast', '-a', 'com.downside.PINCH', '--ez', 'cheat', 'true')
    if ring: dark = until('DARK', 9) and not any(l.startswith(f'HOME level {n} ') for l in log()); break
    skipped.append(str(n)); until(f'HOME level {n} ', 12); n += 1
check('a marble in the cup without the ring is told why', dark, f'puzzle {n}' + (f' (note: puzzle {", ".join(skipped)} had no ring, so its cup was lit and the marble counted)' if skipped else '')); pico('capture', 'screenshot', '--out', 'shots/dark.png', '--replace')
sys.exit(bad > 0)
