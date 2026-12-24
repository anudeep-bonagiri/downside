#!/usr/bin/env python3
"""Cut one long reading into the lines of lines.json.   split.py RECORDING [KEY ...]
A line said twice: the last good one is used. Runs on this Mac, nothing is uploaded."""
import json, os, re, subprocess, sys
from difflib import SequenceMatcher
src = os.path.abspath(sys.argv[1]); os.chdir(os.path.dirname(os.path.abspath(__file__))); os.makedirs('voice', exist_ok=True); os.makedirs('build', exist_ok=True)
import numpy as np
from concurrent.futures import ThreadPoolExecutor
raw = np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', src, '-ac', '1', '-ar', '16000', '-f', 'f32le', '-'], capture_output=True, check=True).stdout, np.float32)
clean = lambda s: re.findall(r"[a-z0-9']+", s.lower().replace('fifty', '50').replace('three', '3').replace('marvel', 'marble'))      # the speech model's usual slip
# Pieces of 8 to 25 seconds, each cut in the middle of a pause, so no word falls on a seam.
env = np.array([np.sqrt((raw[i:i + 800] ** 2).mean()) for i in range(0, len(raw) - 800, 800)]); quiet = env < max(np.percentile(env, 92) * .08, 1e-4)      # 20 a second
seams, last = [0], 0
for m in re.finditer('1{7,}', ''.join('01'[int(q)] for q in quiet)):
    mid = (m.start() + m.end()) // 2
    if mid - last >= 160: seams.append(mid); last = mid
seams.append(len(raw) // 800 + 1)
def hear(j):
    p = f'build/read{j}.f32'; raw[seams[j] * 800:seams[j + 1] * 800].tofile(p)
    out = subprocess.run(['node', os.path.expanduser('~/dev/hackathon-pipeline/tools/demo/face-to-talk/words.mjs'), p], capture_output=True, text=True, check=True).stdout.strip().splitlines()[-1]
    return [(float(m[1]) + seams[j] / 20, w) for m in (re.match(r'([\d.]+) (.*)', w) for w in out.split(' | ')) if m for w in clean(m[2])]
with ThreadPoolExecutor(3) as ex: words = sum(ex.map(hear, range(len(seams) - 1)), [])
def pause(t):
    """The nearest pause just before a word, so its first sound is kept."""
    i = min(int(t * 20) + 2, len(quiet) - 1); low = i - 18
    # A real pause is 200 ms or more. Shorter gaps sit inside words, like the t in "but".
    while i > max(4, low) and not quiet[i - 3:i + 1].all(): i -= 1
    if quiet[i - 3:i + 1].all(): return (i + 1) / 20
    # Said without a pause: cut at the quietest instant near the word, and leave no lead-in.
    a = max(0, int((t - .45) * 16000)); f = [np.sqrt((raw[a + j:a + j + 480] ** 2).mean()) for j in range(0, 8800, 160)]
    return (a + int(np.argmin(f)) * 160 + 240) / 16000 + .08
full = float(subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', src], capture_output=True, text=True).stdout)
lines = {k: v for k, v in json.load(open('lines.json')).items() if len(sys.argv) < 3 or k in sys.argv[2:]}; limit = len(words); cuts, spot = {}, {}
for k in reversed(lines):
    want = clean(lines[k]); found = []
    for i in range(limit):
        for n in range(max(1, int(len(want) * .7)), int(len(want) * 1.35) + 2):
            if i + n <= limit: found.append((SequenceMatcher(None, want, [w for _, w in words[i:i + n]], autojunk=False).ratio(), i, n))
    top = max(found, default=(0, 0, 0)); later = [f for f in found if f[1] >= top[1] + top[2] and f[0] > .8]      # said again, and well: use that one
    r, i, n = max(later) if later else top
    if r < .55: print(f'{k}  NOT FOUND   {lines[k]}'); continue
    limit = i; spot[k] = [i, i + n, r]
def still(t):
    """How long the silence just before a word is."""
    i = int(pause(t) * 20) - 1; n = 0
    while i - n >= 0 and quiet[i - n]: n += 1
    return n
order = [k for k in lines if k in spot]
for one, two in zip(order, order[1:]):      # a few words nobody claimed: split them at the longest pause
    a, b = spot[one][1], spot[two][0]
    if 0 < b - a <= 4: spot[one][1] = spot[two][0] = max(range(a, b + 1), key=lambda w: still(words[w][0]))
for k in order:
    i, j, r = spot[k]; b = pause(words[j][0]) - .08 if j < len(words) else full; cuts[k] = (max(0, pause(words[i][0]) - .08), b, r, ' '.join(w for _, w in words[i:j]))
for k in lines:
    if k in cuts:
        a, b, r, said = cuts[k]; subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', f'{a:.3f}', '-to', f'{b:.3f}', '-i', src, '-ac', '1', '-ar', '48000', f'voice/{k}.wav'], check=True); print(f'{k}  {r:.2f}  {b - a:4.1f}s  {said}')
