#!/usr/bin/env python3
"""stranger: a fresh clone in a temporary folder, the README's own run command, on an emulator that has never had the game.
Passes when the clone's build is installed and the game reads the room. The clone and its build are deleted afterwards."""
import sys, os, shutil, subprocess, tempfile; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from emu import *

need_emulator()
want = 'README.md names `bash game/run.sh`, and that command in a fresh clone builds, installs and starts the game in under 75 s'
if 'bash game/run.sh' not in open(os.path.join(ROOT, 'README.md')).read(): done(False, 'README.md does not name bash game/run.sh', want)
tmp = tempfile.mkdtemp(prefix='downside-stranger-')
try:
    subprocess.run(['git', 'clone', '-q', ROOT, tmp + '/downside'], check=True, capture_output=True)
    adb('uninstall', APP); adb('logcat', '-c')
    try:
        r = subprocess.run(['bash', 'game/run.sh'], cwd=tmp + '/downside', capture_output=True, text=True, timeout=75)
        out = (r.stdout + r.stderr).strip().splitlines()
    except subprocess.TimeoutExpired:
        out = ['still building after 75 s']
    here = APP in adb('shell', 'pm', 'list', 'packages')
    ready = here and until('READY', 5)
    tail = ' | '.join(l.strip()[:110] for l in out[-3:]) or 'run.sh printed nothing'
    done(bool(ready), (lines('READY')[0][:60] + ' from a fresh clone') if ready else f'game installed: {"yes" if here else "no"}, read the room: no; run.sh said: {tail}', want)
finally:
    shutil.rmtree(tmp, ignore_errors=True)
