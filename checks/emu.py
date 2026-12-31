"""Shared by the checks: talk to the running PICO emulator and play Downside with real gaze and pinch taps.
Nothing here uses the game's debug hook. A pinch is `pico-cli emulator input tap --source eye_hand`."""
import os, re, subprocess, sys, time

SERIAL = os.environ.get('DOWNSIDE_SERIAL', 'emulator-5554')
ADB = os.environ.get('ADB') or os.path.expanduser('~/Library/Android/sdk/platform-tools/adb')
APP = 'com.downside.game'
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
T0 = time.time()


def adb(*a, timeout=30):
    try:
        return subprocess.run([ADB, '-s', SERIAL, *a], capture_output=True, text=True, timeout=timeout).stdout
    except (subprocess.TimeoutExpired, FileNotFoundError):
        return ''


def pico(*a, timeout=30):
    try:
        return subprocess.run(['pico-cli', *a], capture_output=True, text=True, timeout=timeout).stdout
    except (subprocess.TimeoutExpired, FileNotFoundError):
        return ''


def done(ok, saw, expected=''):
    """Print one line and leave. A failure says what was expected and what was seen."""
    print(('PASS ' if ok else f'FAIL expected {expected}; saw ') + saw + f' ({time.time() - T0:.0f} s)', flush=True)
    sys.exit(0 if ok else 1)


def need_emulator():
    if adb('get-state').strip() != 'device':
        done(False, 'no emulator on ' + SERIAL + '. Start it: pico-cli emulator start --avd downside', 'a running PICO emulator')


def log():
    return [l.split('DOWNSIDE: ', 1)[1] for l in adb('logcat', '-d', '-s', 'DOWNSIDE').splitlines() if 'DOWNSIDE: ' in l]


def lines(word):
    return [l for l in log() if l.startswith(word)]


def until(word, sec, more=0):
    """Wait until more than [more] log lines start with [word]."""
    t = time.time()
    while time.time() - t < sec:
        if len(lines(word)) > more:
            return True
        time.sleep(.2)
    return False


def crashed():
    c = adb('logcat', '-d', '-b', 'crash')
    return 'FATAL' in c and APP in c


def debuggable():
    return 'DEBUGGABLE' in adb('shell', 'dumpsys', 'package', APP)


def start(room=None, wait=25):
    """Cold start: stop the game, pick the room, clear the log, launch. True when the game has read the room."""
    adb('shell', 'am', 'force-stop', APP)
    if room:
        pico('emulator', 'config', 'set', 'background', room)
        time.sleep(3)
    adb('logcat', '-c')
    adb('logcat', '-b', 'crash', '-c')
    pico('app', 'launch', APP)
    return until('READY', wait)


def tap(x, y):
    pico('emulator', 'input', 'tap', '--source', 'eye_hand', '--x', f'{x:.3f}', '--y', f'{y:.3f}')


def vec(s):
    return [float(v) for v in s.split(',')]


def screen(p):
    """Where a point of the room is in the view of a head at 1.65 m looking along -z. None when it is not in view."""
    if p[2] > -0.3:
        return None
    x, y = .5 + p[0] / -p[2] / 1.6, .5 - (p[1] - 1.65) / -p[2] / 1.6
    return (x, y) if .03 < x < .97 and .03 < y < .97 else None


def level(n):
    """The game's own line about puzzle n: turns needed, rings, the cup, and the planned landings."""
    l = next((l for l in lines(f'LEVEL {n} ')), None)
    if not l:
        return None
    pts = lambda s: [vec(m) for m in re.findall(r'\(([^)]*)\)', s)]
    return {'best': int(re.search(r'best (\d+)', l)[1]), 'rings': int(re.search(r'rings (\d+)', l)[1]),
            'cup': pts(l.split(' cup ')[1].split(' answer ')[0])[0],
            'answer': pts(l.split(' answer ')[1].split(' via ')[0]), 'via': pts(l.split(' via ')[1].split(' look ')[0]),
            'look': pts(l.split(' look ')[1]) if ' look ' in l else []}


def spot(land, down, back=0.5):
    """The surface under a planned landing, moved [back] metres toward the head so the gaze meets that face and not the one beside it."""
    s = [land[i] + down[i] * 0.045 for i in range(3)]
    eye = [0, 1.65, 0]
    flat = [0 if abs(down[i]) > .7 else eye[i] - s[i] for i in range(3)]
    size = sum(v * v for v in flat) ** .5 or 1
    return [s[i] + flat[i] / size * min(back, size) for i in range(3)]


def pinch(land, down):
    """Look at the face that should become the floor and pinch. The emulator can use the old gaze for the first pinch, so pinch twice."""
    s = next((q for q in (screen(spot(land, down, b)) for b in (.5, .9, .2, 0)) if q), None)
    if not s:
        return False
    tap(*s); time.sleep(.6); tap(*s)
    return True


def solve(n, wait=14):
    """Solve puzzle n with pinches only, one planned landing after another. Returns (solved, what was seen)."""
    if not until(f'LEVEL {n} ', 14):
        return False, f'puzzle {n} never started'
    time.sleep(1.5)
    z = level(n)
    for i, p in enumerate(z['via']):
        turns = len(lines('TURN'))
        named = len(z['look']) == len(z['via']) and screen(z['look'][i])
        if named:
            tap(*named); time.sleep(.6); tap(*named)
        elif not pinch(p, z['answer'][i]):
            return False, f'puzzle {n} turn {i + 1}: the surface at ({p[0]:.2f},{p[1]:.2f},{p[2]:.2f}) is not in view and the head cannot turn'
        if not until('TURN', 4, turns):
            return False, f'puzzle {n} turn {i + 1}: the pinch did not turn the room'
        went = vec(re.search(r'to \(([^)]*)\)', lines('TURN')[-1])[1])
        if sum(a * b for a, b in zip(went, z['answer'][i])) < .97:
            return False, f'puzzle {n} turn {i + 1}: the pinch turned the room to ({went[0]:.0f},{went[1]:.0f},{went[2]:.0f}), not the planned way'
        if i < len(z['via']) - 1 and not until('REST', wait, len(lines('REST'))):
            return False, f'puzzle {n} turn {i + 1}: the marble never came to rest'
    if not until(f'HOME level {n} ', wait):
        return False, f'puzzle {n}: {len(z["via"])} pinches made, marble not in the cup' + (', game said start again' if lines('AGAIN') else '')
    return True, f'puzzle {n} in {len(z["via"])} pinches with {z["rings"]} rings' + ('' if z['look'] else ' (game named no place to look)')


def install(apk):
    """Put one APK on the emulator, replacing a build signed with another key."""
    out = adb('install', '-r', '-g', apk, timeout=60)
    if 'Success' not in out:
        adb('uninstall', APP)
        out = adb('install', '-g', apk, timeout=60)
    return 'Success' in out


def fps():
    return [int(l.split()[1]) for l in lines('FPS')]
