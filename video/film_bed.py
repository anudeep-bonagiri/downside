#!/usr/bin/env python3
"""Film the bed in the way: the obvious pinch runs into it, then the way around.   -> takes/bed.mp4 and bed.log"""
import os
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'film.py')).read(); exec(src[:src.index('room, name, levels =')])
def auto(on): adb('shell', 'am', 'broadcast', '-a', 'com.downside.PINCH', '--ez', 'auto', on, '--ef', 'tempo', '3' if on == 'true' else '1')
for attempt in range(6):
    adb('shell', 'am', 'force-stop', APP); pico('emulator', 'config', 'set', 'background', 'bedroom_day'); time.sleep(2.5); adb('logcat', '-c'); pico('app', 'launch', APP)
    assert until('READY', 25); pinch(FLOOR); until('LEVEL 1', 15); auto('true'); assert until('HOME level 3', 60); l = until('LEVEL 4', 20); found = None
    for n in (4, 5):
        l = until(f'LEVEL {n} ', 20); rests = V(l.split('rests', 1)[1])[0]
        if rests[0] < -1.2: auto('false'); found = n; break
        assert until(f'HOME level {n} ', 30)
    if found: break
assert found, 'the bed was never in the way'
print('puzzle', found, l[:200], flush=True)
def after(word, sec):
    """Like until, but only counts what happened since this puzzle began."""
    t = time.time()
    while time.time() - t < sec:
        rows = log(); hit = [r for r in rows[max(i for i, r in enumerate(rows) if r.startswith(f'LEVEL {found} ')):] if r.startswith(word)]
        if hit: return hit[-1]
        time.sleep(.12)
rec = subprocess.Popen(['pico-cli', 'capture', 'record', '--out', 'takes/bed.mp4', '-t', '30', '--replace'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL); time.sleep(4.5)
ways, stops = V(l.split('answer', 1)[1].split('via')[0]), V(l.split('via', 1)[1])
pinch(aim(stops[-1], ways[-1])); print(after('TURN 1 ', 3), flush=True); print(after('BLOCKED', 8), flush=True); time.sleep(1.4)
for k, (d, to) in enumerate(zip(ways, stops)): pinch(aim(to, d)); print(after(f'TURN {k + 2} ', 3), flush=True); time.sleep(2.6 if k + 1 < len(ways) else .5)
done = after(f'HOME level {found} ', 9); print(done, flush=True); rec.wait(); open('takes/bed.log', 'w').write(adb('logcat', '-d', '-v', 'epoch', '-s', 'DOWNSIDE'))

sys.exit(0 if done and f'used {len(ways) + 1} ' in done else 'a pinch went astray, film it again')
