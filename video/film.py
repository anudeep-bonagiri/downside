#!/usr/bin/env python3
"""Film a take: play the real game in the emulator with its own gaze and pinch input.
film.py ROOM NAME LEVELS [--tin] [--xray]   ->  video/takes/NAME.mp4 and NAME.log (every event and sound, with its time)"""
import os, re, subprocess, sys, time
os.chdir(os.path.dirname(os.path.abspath(__file__)))
A = [os.path.expanduser('~/Library/Android/sdk/platform-tools/adb'), '-s', 'emulator-5554']; APP = 'com.downside.game'
adb = lambda *a: subprocess.run(A + list(a), capture_output=True, text=True).stdout
pico = lambda *a: subprocess.run(['pico-cli', *a], capture_output=True, text=True).stdout
log = lambda: [l.split('DOWNSIDE: ', 1)[1] for l in adb('logcat', '-d', '-s', 'DOWNSIDE').splitlines() if 'DOWNSIDE: ' in l]
def until(word, sec):
    t = time.time()
    while time.time() - t < sec:
        hit = [l for l in log() if l.startswith(word)]
        if hit: return hit[-1]
        time.sleep(.12)
def tap(p): pico('emulator', 'input', 'tap', '--source', 'eye_hand', '--x', f'{p[0]:.3f}', '--y', f'{p[1]:.3f}')
def pinch(p): tap(p); time.sleep(.15); tap(p)      # the first only moves the gaze
V = lambda s: [tuple(map(float, m.split(','))) for m in re.findall(r'\(([^)]*)\)', s)]
dot = lambda a, b: sum(x * y for x, y in zip(a, b))
HERO, EYE, FLOOR = .09, (0, 1.65, 0), (.5, .96)
def aim(to, down):
    """The point of the view nearest the landing that is on the same surface."""
    deep = dot(to, down) + HERO - dot(EYE, down); best = None
    for i in range(2, 199, 2):
        for j in range(2, 199, 2):
            d = ((i / 200 - .5) * 1.6, (.5 - j / 200) * 1.6, -1); f = dot(d, down)
            if f <= .02: continue
            q = [e + v * deep / f for e, v in zip(EYE, d)]; m = sum((a - b) ** 2 for a, b in zip(q, to))
            if best is None or m < best[0]: best = (m, (i / 200, j / 200))
    return best and best[1]
room, name, levels = sys.argv[1], sys.argv[2], int(sys.argv[3]); tin = '--tin' in sys.argv
adb('shell', 'am', 'force-stop', APP); pico('emulator', 'config', 'set', 'background', room); time.sleep(2.5); adb('logcat', '-c'); pico('app', 'launch', APP)
assert until('READY', 25), 'no room'
tap(FLOOR); secs = 14 * levels + (26 if tin else 0) + (27 if '--xray' in sys.argv else 0)
rec = subprocess.Popen(['pico-cli', 'capture', 'record', '--out', f'takes/{name}.mp4', '-t', str(secs), '--replace'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
for n in range(1, levels + 1):
    l = until(f'LEVEL {n} ', 20)
    if not l: rec.kill(); sys.exit(f'no level {n}')
    time.sleep(3.2 if n < 3 else 2.4)
    if '--xray' in sys.argv and n == 2: adb('shell', 'am', 'broadcast', '-a', 'com.downside.PINCH', '--es', 'reveal', 'rays'); time.sleep(12); adb('shell', 'am', 'broadcast', '-a', 'com.downside.PINCH', '--es', 'reveal', 'falls'); time.sleep(13.6)
    ways, stops = V(l.split('answer', 1)[1].split('via')[0]), V(l.split('via', 1)[1])
    for k, (d, to) in enumerate(zip(ways, stops)):
        pinch(aim(to, d)); print(n, k + 1, until(f'TURN {k + 1} ', 3), flush=True); time.sleep(2.3 if k + 1 < len(ways) else .5)
    print(until(f'HOME level {n} ', 9), flush=True)
    if n < levels or tin: tap(FLOOR)
    adb('logcat', '-d')
if tin:
    print(until('POURED', 15)); time.sleep(3)
    for p in ((.5, .06), (.5, .42), (.5, .93)): pinch(p); time.sleep(3.6)
rec.wait(); open(f'takes/{name}.log', 'w').write(adb('logcat', '-d', '-v', 'epoch', '-s', 'DOWNSIDE'))
