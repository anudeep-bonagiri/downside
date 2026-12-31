#!/usr/bin/env python3
"""numbers: every number the entry claims is in docs/numbers.json, written by one command, and holds up live.
Live part (needs the debug build, like game/prove.py): the game plays its own answers at triple speed in the museum,
a room that was never used for tuning. Then docs/numbers.json must agree with what was just seen.

docs/numbers.json, written by `python3 game/measure.py`:
{"commit": "<last commit that touched game/app>", "command": "python3 game/measure.py", "sample": "how small the test is, in words",
 "rooms": {"museum_day": {"tuned": false, "puzzles": 5, "solved": 5, "max_off_cm": 1.2, "min_fps": 50}, ...},
 "impact": {"line": "the sentence README.md carries, word for word", "before": {"what": "...", "solved": 0, "of": 0}, "after": {"what": "...", "solved": 0, "of": 0}}}
Impact: how many puzzles the obvious move solves (one pinch straight at the cup's own surface), under the rule as first written
(cup only) and under the rule now (rings and furniture). Both measured by game/measure.py."""
import sys, os, json, subprocess; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from emu import *

need_emulator()
want = 'docs/numbers.json from game/measure.py at this commit, 2 or more rooms not used for tuning, a before and after, the same line in README.md, and a live museum run that agrees'
if not debuggable() and not install(os.path.join(ROOT, 'game/app/build/outputs/apk/debug/app-debug.apk')):
    done(False, 'no debug build to play with. Run: bash game/run.sh', want)
if not start('museum_day'): done(False, 'museum_day: the game never read the room', want)
until('LEVEL 1 ', 10)
adb('shell', 'am', 'broadcast', '-a', 'com.downside.PINCH', '--ez', 'auto', 'true', '--ef', 'tempo', '3')
until('HOME level 3 ', 40)
L = log(); homes = len([l for l in L if l.startswith('HOME')]); again = len([l for l in L if l.startswith('AGAIN')])
off = [float(re.search(r'off (-?[\d.]+)', l)[1]) * 100 for l in L if l.startswith('REST')]
best = [re.search(r'best (\d+)', l)[1] for l in L if l.startswith('LEVEL')]
f = fps()
live = f'museum_day live: {homes} solved, {again} failed, turns needed {",".join(best) or "none"}, landings at most {max(off or [0]):.1f} cm off plan, frame rate {min(f or [0])} to {max(f or [0])}'
bad = []
if homes < 3 or again: bad.append('the museum run did not solve 3 in a row')
p = os.path.join(ROOT, 'docs/numbers.json')
if not os.path.exists(p): done(False, 'no docs/numbers.json and no game/measure.py; ' + live, want)
n = json.load(open(p))
head = subprocess.run(['git', '-C', ROOT, 'log', '-1', '--format=%h', '--', 'game/app'], capture_output=True, text=True).stdout.strip()
if not str(n.get('commit', '')).startswith(head[:7]): bad.append(f'numbers are from commit {n.get("commit")}, the game is at {head}')
if not os.path.exists(os.path.join(ROOT, 'game/measure.py')): bad.append('no game/measure.py')
fresh = {k: v for k, v in n.get('rooms', {}).items() if not v.get('tuned') and v.get('puzzles', 0) >= 5}
if len(fresh) < 2: bad.append(f'{len(fresh)} rooms not used for tuning with 5 or more puzzles')
if not n.get('sample'): bad.append('does not say how small the test is')
m = n.get('rooms', {}).get('museum_day')
if not m: bad.append('museum_day is not in the numbers')
else:
    if (m['solved'] == m['puzzles']) != (homes >= 3 and not again): bad.append(f'file says {m["solved"]} of {m["puzzles"]} solved in the museum, live disagrees')
    if max(off or [0]) > m['max_off_cm'] + 5: bad.append(f'file says at most {m["max_off_cm"]} cm off plan, live saw {max(off):.1f}')
    if f and min(f) < m['min_fps'] - 10: bad.append(f'file says {m["min_fps"]} frames a second at worst, live saw {min(f)}')
i = n.get('impact', {})
if not all(isinstance(i.get(k, {}).get(x), int) for k in ('before', 'after') for x in ('solved', 'of')) or not i.get('before', {}).get('of'): bad.append('no measured before and after')
elif not i.get('line') or i['line'] not in open(os.path.join(ROOT, 'README.md')).read(): bad.append('README.md does not carry the impact line word for word')
done(not bad, '; '.join(bad + [live]) if bad else live + '; ' + i['line'], want)
