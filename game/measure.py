#!/usr/bin/env python3
"""Every number this project claims, in one command. Writes docs/numbers.json. Needs the emulator up and the debug build made (game/run.sh).

1. Ten homes the game had never been run in (game/rooms.py says which and why), and the emulator's museum, which was used on
   Dec 23 to make the game work in big spaces and is marked as tuned.
   In each room the game plays its own planned answers for five puzzles at triple speed. A puzzle counts as solved only if
   the marble went in the cup without the puzzle having to start again. One that did not finish in time is not solved.
2. The obvious move: one pinch straight at the surface the cup is on. How many puzzles does it win?
   Before: the rule as first written, only a cup, on the farthest surface the marble can reach in one or two turns.
   After: the puzzles a player gets now, with rings, a wanted number of turns and furniture in the way. The first puzzle
   takes one turn on purpose, to teach the pinch, and it is counted. So is every one-turn puzzle the game falls back to.
   The first six puzzles, twice over, in each home that gives any. Worked out with the game's own fall search, not played.
   How many homes gave no puzzle, or only one-turn ones, goes in the same sentence or the next.
The rules above were committed before the first run. About seven minutes: one emulator can only play one room at a time.
`--tuned` plays the ten homes the search was changed on, and only prints. `--words` writes the sentences again."""
import json, os, re, subprocess, sys, tempfile, time
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE); APP = 'com.downside.game'
SERIAL = os.environ.get('DOWNSIDE_SERIAL', 'emulator-5554'); A = [os.path.expanduser('~/Library/Android/sdk/platform-tools/adb'), '-s', SERIAL]
PUZZLES, ROUNDS = 5, 2


def adb(*a, **k): return subprocess.run(A + list(a), capture_output=True, text=True, **k).stdout
def log(): return [l.split('DOWNSIDE: ', 1)[1] for l in adb('logcat', '-d', '-s', 'DOWNSIDE').splitlines() if 'DOWNSIDE: ' in l]
def lines(w): return [l for l in log() if l.startswith(w)]
def until(w, sec, more=0):
    t = time.time()
    while time.time() - t < sec:
        if len(lines(w)) > more: return True
        time.sleep(.2)
    return False
def tell(*a): adb('shell', 'am', 'broadcast', '-a', 'com.downside.PINCH', *a)
def launch(room):
    adb('shell', 'am', 'force-stop', APP); subprocess.run(['pico-cli', 'emulator', 'config', 'set', 'background', room], capture_output=True); time.sleep(3)
    adb('logcat', '-c'); subprocess.run(['pico-cli', 'app', 'launch', APP], capture_output=True)
    if not until('READY', 25): sys.exit(f'{room}: the game never read the room')


def play(name, tuned):
    """Five puzzles in the room the game is in now. Returns the row for the file and the counts of the obvious move."""
    if not until('LEVEL 1 ', 20): return {'tuned': tuned, 'puzzles': 0, 'solved': 0, 'max_off_cm': 0, 'min_fps': 0, 'note': 'no puzzle found: ' + (lines('NO PUZZLE') or ['nothing in the log'])[0][:160]}, None
    tell('--ei', 'compare', str(ROUNDS)); until('OBVIOUS', 90)
    m = re.search(r'first (\d+) of (\d+) now (\d+) of (\d+)', (lines('OBVIOUS') or [''])[0]); counts = [int(x) for x in m.groups()] if m else None
    frames = len(lines('FPS')); tell('--ez', 'auto', 'true', '--ef', 'tempo', '3'); until(f'HOME level {PUZZLES} ', 75)
    L = log(); tell('--ez', 'auto', 'false', '--ef', 'tempo', '1'); done, bad, going = [], False, False
    for l in L:
        if l.startswith('LEVEL'):
            if going: done.append(False)
            bad, going = False, True
        elif l.startswith('SKIP'): going = False      # the marble did not settle, so another puzzle was made before the first turn. Counted below
        elif l.startswith('AGAIN'): bad = True
        elif l.startswith('UNFAIR'): done.append(False); going = False    # the plan was followed and failed, and the game gave another
        elif l.startswith('HOME'): done.append(not bad); going = False
    if going and len(done) < PUZZLES: done.append(False)
    done = done[:PUZZLES]
    off = [float(re.search(r'off (-?[\d.]+)', l)[1]) * 100 for l in L if l.startswith('REST')]; fps = [int(l.split()[1]) for l in L if l.startswith('FPS')][frames + 1:]
    best = [int(re.search(r'best (\d+)', l)[1]) for l in L if l.startswith('LEVEL')]
    return {'tuned': tuned, 'puzzles': len(done), 'only_one_turn': max(best) == 1, 'solved': sum(done), 'max_off_cm': round(max(off or [0]), 1), 'min_fps': min(fps or [0]), 'turns_needed': best, 'swapped_as_unfair': sum(l.startswith('UNFAIR') for l in L), 'planned_again_before_the_first_turn': sum(l.startswith('SKIP') for l in L)}, counts


def main():
    if adb('get-state').strip() != 'device': sys.exit('no emulator. Start it: pico-cli emulator start --avd downside')
    apk = os.path.join(HERE, 'app/build/outputs/apk/debug/app-debug.apk')
    if 'Success' not in adb('install', '-r', '-g', apk): adb('uninstall', APP); assert 'Success' in adb('install', '-g', apk), 'the debug build did not install'
    which = 'tuned' if '--tuned' in sys.argv else 'test'; folder = os.path.join(tempfile.gettempdir(), 'downside-rooms', which)
    subprocess.run(['uv', 'run', '-q', '--no-project', '--with', 'numpy', '--with', 'scipy', '--with', 'fast-simplification', os.path.join(HERE, 'rooms.py'), folder, which], check=True)
    rooms, total = {}, [0, 0, 0, 0]; only = [a for a in sys.argv[1:] if a.isdigit()]
    if which == 'test': launch('museum_day'); rooms['museum_day'], _ = play('museum_day', True); print('museum_day', rooms['museum_day'], flush=True)
    launch('bedroom_day')
    for f in sorted(x for x in os.listdir(folder) if x.endswith('.room') and (which == 'test' or not only or x[:-5] in only)):
        name = 'home_' + f[:-5]; adb('push', os.path.join(folder, f), '/data/local/tmp/' + f); adb('shell', f'run-as {APP} sh -c "mkdir -p files; cat /data/local/tmp/{f} > files/{f}"; rm /data/local/tmp/{f}')
        adb('logcat', '-c'); tell('--es', 'room', f)
        if not until('READY', 25): rooms[name] = {'tuned': which == 'tuned', 'puzzles': 0, 'solved': 0, 'max_off_cm': 0, 'min_fps': 0, 'note': 'the game never read the room'}; continue
        rooms[name], c = play(name, which == 'tuned'); total = [x + y for x, y in zip(total, c or [0] * 4)]; print(name, rooms[name], 'obvious', c, flush=True)
    adb('shell', f'run-as {APP} sh -c "rm -f files/*.room"')
    if which == 'tuned': return print('obvious: first rule', total[:2], 'now', total[2:])
    commit = subprocess.run(['git', '-C', ROOT, 'log', '-1', '--format=%h', '--', 'game/app'], capture_output=True, text=True).stdout.strip()
    write(commit, rooms, *total)


def write(commit, rooms, a, b, c, d):
    """The file, and the sentences made from it. A home that gave no puzzle is named in both."""
    new = {k: v for k, v in rooms.items() if not v['tuned']}; n, ok = sum(v['puzzles'] for v in new.values()), sum(v['solved'] for v in new.values())
    good = sum(v['puzzles'] > 0 for v in new.values()); none = len(new) - good; one = sum(v['puzzles'] > 0 and bool(v.get('only_one_turn')) for v in new.values())
    out = {'commit': commit, 'command': 'python3 game/measure.py',
           'sample': f'Small. {len(new)} homes from ARKitScenes, scanned with an iPad, that the game was never tuned on: {none} gave nothing to play, {one} gave only one-turn puzzles, {good - one} gave longer ones. {n} puzzles played in them by the game itself, its own answer, in the PICO emulator: {ok} solved. The museum is the emulator\'s own room and was used for tuning. No headset, no player.',
           'rooms': rooms,
           'impact': {'line': f'In {len(new)} scanned homes the game was never tuned on, the obvious move, one pinch straight at the cup, won {a} of {b} puzzles under the first rule and {c} of {d} under the rule now.',
                      'before': {'what': 'only a cup, on the farthest surface the marble can reach in one or two turns', 'solved': a, 'of': b},
                      'after': {'what': 'the puzzles the game makes now: rings, a wanted number of turns, furniture in the way. The first of every six is a one-turn lesson', 'solved': c, 'of': d}}}
    json.dump(out, open(os.path.join(ROOT, 'docs/numbers.json'), 'w'), indent=1); print(out['impact']['line']); print(out['sample'])


if '--words' in sys.argv:    # only the sentences again, from the run that is in the file
    o = json.load(open(os.path.join(ROOT, 'docs/numbers.json'))); i = o['impact']; write(o['commit'], o['rooms'], i['before']['solved'], i['before']['of'], i['after']['solved'], i['after']['of'])
else: main()
