#!/usr/bin/env python3
"""Every number this project claims, in one command. Writes docs/numbers.json. Needs the emulator up and the debug build made (game/run.sh).

1. Ten homes the game had never been run in (game/rooms.py says which and why), and the emulator's museum, which was used on
   Dec 23 to make the game work in big spaces and is marked as tuned.
   In each room the game plays its own planned answers for six puzzles at triple speed. A puzzle counts as solved only if
   the marble went in the cup without the puzzle having to start again. One that did not finish in time is not solved.
2. The obvious move: one pinch straight at the surface the cup is on. How many puzzles does it win?
   Before: the rule as first written, only a cup, on the farthest surface the marble can reach in one or two turns.
   After: the puzzles a player gets now, with rings, a wanted number of turns and furniture in the way. The first puzzle
   takes one turn on purpose, to teach the pinch, and it is counted. So is every one-turn puzzle the game falls back to.
   The first six puzzles, twice over, in each home that gives any. Worked out with the game's own fall search, not played.
   How many homes gave no puzzle, or only one-turn ones, goes in the same sentence or the next.
3. The player with no plan. From the third puzzle on, the first try at each puzzle is made by a player who works nothing out
   (`guess` in Game.kt), with the same turns as anybody. At each rest it pinches the light if one is lit; if not, the face that
   carries the marble through a ring it still needs; if none does, the face the cup is on; and if the marble is on that one
   already, any other face in view. After a lost first try the game plays its own answer to the same puzzle.
The rules above were committed before the first run.

PASS MARK for number 3, written on 2026-12-31 before the change it judges. The reason a fresh judge gave for this entry
losing: the game lights the spot to pinch before every turn, so nobody ever has to work anything out. It is gone only if, in
homes 21 to 30, in one run, all three hold:
  a. the player with no plan wins at most 1 in 3 of the puzzles from the third on that need two turns or more;
  b. the game's own answer wins at least 95% of the puzzles it is played on;
  c. at least 6 of the 10 homes still give puzzles that need more than one turn.
The change is tried out on homes 1 to 20 only. If one of the three fails, the old game stays and this file says so.

THE FIRST RUN FAILED (docs/no_plan_first_try.json): a. 1 of 25, held. c. 6 of 10, held. b. 38 of 42, which is 90%, missed.
All four misses were in two homes where the game ran at 22 and 32 frames a second, because other programs on the same computer
had pushed its load over 100. At triple speed that makes each step of the physics seven times as long as on a headset. In the
other homes it ran at 46 or more and won 33 of 33. That may be the reason or an excuse, so there is one more run, and only one:
  - the same change, and the same three marks;
  - homes 41 to 50, in which no version of the game has ever been run (a tester has been in 31 to 40);
  - written before that run: a home where the frame rate fell under 40 is played again, at most three times, once the load of the
    computer is under 25. How often that happened goes in the file. Whether puzzles were won has no say in it.
If one of the three marks fails again, the old game stays for good.

THE LAST RUN FAILED TOO (docs/no_plan_second_try.json): a. 1 of 20, held. b. 35 of 35, held. c. 5 of 10 homes, and the mark was 6.
So the game still lights the spot for every turn. The change is on the branch no-light and is not in the game.
Number 3 is only measured with `--guess`. Without it the game plays its own answer from the first try, as in 1.

THE RUN OF JANUARY 1, 2027, written before it was made. A second fresh judge found that the game asked for the same answer again and
again, and that it never asked for the room scan on a plain install. Both were changed (Puzzle.kt, Game.kt, Stage.kt). The change
was made on the emulator's own bedroom and living room and tried on homes 1 to 20. Homes 41 to 50 are played again: earlier games have been
in them, nothing was changed because of them. One run, and it is published whatever it gives. Two things are counted that were not before:
  - the obvious move, apart for puzzles of one turn and longer ones. A puzzle with a ring on the way cannot be won in one pinch, so
    what this number really counts is how many of the puzzles are of one turn. The README has to say so;
  - how many puzzles of two turns or more have the same walls in the same order as the one before (`same_answer`).

About ten minutes: one emulator can only play one room at a time. `--tuned` and `--spent` play homes 1 to 10 and 11 to 30, which
have been looked at, and only print; scan numbers after it play just those. `--old FILE` writes a run of an earlier game
to FILE. `--words` writes the sentences again."""
import json, os, re, subprocess, sys, tempfile, time
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE); APP = 'com.downside.game'
SERIAL = os.environ.get('DOWNSIDE_SERIAL', 'emulator-5554'); A = [os.path.expanduser('~/Library/Android/sdk/platform-tools/adb'), '-s', SERIAL]
PUZZLES, ROUNDS = 6, 2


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
    """Six puzzles in the room the game is in now. Returns the row for the file and the counts of the obvious move."""
    if not until('LEVEL 1 ', 20): return {'tuned': tuned, 'puzzles': 0, 'solved': 0, 'max_off_cm': 0, 'min_fps': 0, 'note': 'no puzzle found: ' + (lines('NO PUZZLE') or ['nothing in the log'])[0][:160]}, None
    tell('--ei', 'compare', str(ROUNDS)); until('OBVIOUS', 90)
    m = re.search(r'first (\d+) of (\d+) now (\d+) of (\d+)', (lines('OBVIOUS') or [''])[0]); counts = [int(x) for x in m.groups()] if m else None
    # The same count again, apart for puzzles of one turn and longer ones: [won, of].
    split = {k: {n: [0, 0] for n in ('one_turn', 'longer')} for k in ('first', 'now')}
    for l in lines('TRY'):
        k, n, won = re.search(r'TRY (\w+) .* turns (\d+) .* obvious (\w+)', l).groups(); s = split[k]['one_turn' if n == '1' else 'longer']; s[0] += won == 'true'; s[1] += 1
    frames = len(lines('FPS')); tell('--ez', 'auto', 'true', '--ez', 'plain', str('--guess' in sys.argv).lower(), '--ef', 'tempo', '3'); until(f'HOME level {PUZZLES} ', 100)
    L = log(); tell('--ez', 'auto', 'false', '--ef', 'tempo', '1'); all_ = tries(L)
    off = [o for z in all_ for o in z['off']]; fps = [int(l.split()[1]) for l in L if l.startswith('FPS')][frames + 1:]
    best = [z['best'] for z in all_]; own = [z['own'] for z in all_ if z['own'] is not None]; free = [z for z in all_ if z['guess'] is not None and z['best'] > 1]
    return {'tuned': tuned, 'puzzles': len(own), 'only_one_turn': max(best or [0]) < 2, 'solved': sum(own), 'max_off_cm': round(max(off or [0]), 1), 'min_fps': min(fps or [0]), 'turns_needed': best, 'obvious': split, 'without_a_ring': sum(l.startswith('LEVEL') and ' rings 0' in l and ' best 1 ' not in l for l in L),
            # Of the puzzles that need two turns or more and follow another such puzzle: how many have the same walls in the same order.
            'same_answer': [sum(a['answer'] == b['answer'] for a, b in zip(all_, all_[1:]) if a['best'] > 1 and b['best'] > 1), sum(a['best'] > 1 and b['best'] > 1 for a, b in zip(all_, all_[1:]))],
            'swapped_as_unfair': sum(l.startswith('UNFAIR') for l in L), 'planned_again_before_the_first_turn': sum(l.startswith('SKIP') for l in L),
            'no_plan': {'won': sum(z['guess'] for z in free), 'of': len(free), 'one_turn_puzzles_left_out': sum(z['guess'] is not None and z['best'] == 1 for z in all_), 'by_the_light': sum(z['light'] for z in free), 'same_answer_as_the_one_before': sum(a['answer'] == b['answer'] for a, b in zip(all_, all_[1:]) if b in free)}}, counts


def tries(L):
    """What became of each puzzle. own: the game's own answer won (None: never played). guess: the player with no plan won (None: a lesson, it did not play)."""
    out = []; z = None
    for l in L:
        if l.startswith('LEVEL'): z = {'n': int(l.split()[1]), 'best': int(re.search(r'best (\d+)', l)[1]), 'answer': re.search(r'answer (.*?) via', l)[1], 'own': False, 'guess': None, 'light': False, 'over': False, 'off': []}; out.append(z)
        elif z is None or z['over']: continue
        elif l.startswith('GUESS'): z['guess'] = False; z['light'] |= ' light ' in l
        elif l.startswith('REST') and (z['guess'] is None or z.get('lost')): z['off'].append(float(re.search(r'off (-?[\d.]+)', l)[1]) * 100)    # only falls the game planned
        elif l.startswith('SKIP'): out.remove(z); z = None      # the marble did not settle, so another puzzle was made before the first turn. Counted apart
        elif l.startswith('AGAIN'): z['lost'] = z.get('lost', 0) + 1; z['over'] = z['lost'] > (z['guess'] is not None)
        elif l.startswith('UNFAIR'): z['over'] = True           # the plan was followed and failed, and the game gave another
        elif l.startswith('HOME'):
            z['over'] = True
            if z['guess'] is not None and not z.get('lost'): z['guess'], z['own'] = True, None
            else: z['own'] = True
    return [q for q in out if q['n'] <= PUZZLES and (q['over'] or q is not out[-1] or q.get('lost') is not None or q['n'] < 3)]


def calm():
    """Wait, ten minutes at most, until nothing else is keeping this computer busy."""
    for _ in range(60):
        if os.getloadavg()[0] < 25: return
        time.sleep(10)


def mark(rooms):
    """The pass mark for the player with no plan, counted."""
    won, of = (sum(v.get('no_plan', {}).get(k, 0) for v in rooms.values()) for k in ('won', 'of')); own, n = sum(v['solved'] for v in rooms.values()), sum(v['puzzles'] for v in rooms.values())
    longer = sum(v['puzzles'] > 0 and not v.get('only_one_turn') for v in rooms.values())
    return {'won': won, 'of': of, 'own_answer_won': own, 'own_answer_played': n, 'homes_with_longer_puzzles': longer, 'homes': len(rooms),
            'passed': bool(of) and won * 3 <= of and own >= .95 * n and longer >= 6}


def main():
    if adb('get-state').strip() != 'device': sys.exit('no emulator. Start it: pico-cli emulator start --avd downside')
    apk = os.path.join(HERE, 'app/build/outputs/apk/debug/app-debug.apk')
    if 'Success' not in adb('install', '-r', '-g', apk): adb('uninstall', APP); assert 'Success' in adb('install', '-g', apk), 'the debug build did not install'
    which = 'tuned' if '--tuned' in sys.argv else 'spent' if '--spent' in sys.argv else 'test'; folder = os.path.join(tempfile.gettempdir(), 'downside-rooms', which)
    subprocess.run(['uv', 'run', '-q', '--no-project', '--with', 'numpy', '--with', 'scipy', '--with', 'fast-simplification', os.path.join(HERE, 'rooms.py'), folder, which], check=True)
    rooms, total = {}, [0, 0, 0, 0]; only = [a for a in sys.argv[1:] if a.isdigit()]
    if which == 'test': launch('museum_day'); rooms['museum_day'], _ = play('museum_day', True); print('museum_day', rooms['museum_day'], flush=True)
    launch('bedroom_day')
    for f in sorted(x for x in os.listdir(folder) if x.endswith('.room') and (which == 'test' or not only or x[:-5] in only)):
        name = 'home_' + f[:-5]; adb('push', os.path.join(folder, f), '/data/local/tmp/' + f); adb('shell', f'run-as {APP} sh -c "mkdir -p files; cat /data/local/tmp/{f} > files/{f}"; rm /data/local/tmp/{f}')
        for again in range(4):
            calm(); adb('logcat', '-c'); tell('--es', 'room', f)
            if not until('READY', 25): rooms[name], c = {'tuned': which != 'test', 'puzzles': 0, 'solved': 0, 'max_off_cm': 0, 'min_fps': 0, 'note': 'the game never read the room'}, None
            else: rooms[name], c = play(name, which != 'test')
            rooms[name]['played_again_because_slow'] = again
            if not rooms[name]['puzzles'] or rooms[name]['min_fps'] >= 40: break
            print('  too slow, not counted:', name, rooms[name], flush=True)
        total = [x + y for x, y in zip(total, c or [0] * 4)]; print(name, rooms[name], 'obvious', c, flush=True)
    adb('shell', f'run-as {APP} sh -c "rm -f files/*.room"')
    if which != 'test': return print('obvious: first rule', total[:2], 'now', total[2:], '|', mark(rooms))
    commit = subprocess.run(['git', '-C', ROOT, 'log', '-1', '--format=%h', '--', 'game/app'], capture_output=True, text=True).stdout.strip()
    if '--old' in sys.argv:
        new = {k: v for k, v in rooms.items() if not v['tuned']}; json.dump({'commit': commit, 'rooms': rooms, 'no_plan': mark(new)}, open(sys.argv[sys.argv.index('--old') + 1], 'w'), indent=1); return print(mark(new))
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
