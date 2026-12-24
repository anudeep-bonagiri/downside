#!/usr/bin/env python3
"""Find how a take's picture lines up with its log: the words on screen change at logged moments."""
import json, os, re, subprocess, sys
import numpy as np
os.chdir(os.path.dirname(os.path.abspath(__file__)))
def events(name):
    out = []
    for l in open(f'takes/{name}.log'):
        m = re.match(r'\s*(\d+\.\d+)\s.*DOWNSIDE: (\w+) ?(.*)', l)
        if m: out.append((float(m[1]), m[2], m[3]))
    return out
def start(name):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', f'takes/{name}.mp4', '-vf', 'fps=30,crop=iw*0.7:ih*0.07:iw*0.15:ih*0.715,scale=160:16,format=gray', '-f', 'rawvideo', '-'], capture_output=True).stdout
    f = np.frombuffer(raw, np.uint8).reshape(-1, 16, 160).astype(float); d = np.r_[0, np.abs(np.diff(f, axis=0)).mean((1, 2))]
    d = np.minimum(d / (np.percentile(d, 97) + 1e-6), 1.5); ev = [t for t, k, r in events(name) if k in ('TURN', 'HOME', 'RING', 'SLOSH', 'POURED', 'DARK') or k == 'LEVEL']
    end = subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration:format_tags=creation_time', '-of', 'json', f'takes/{name}.mp4'], capture_output=True, text=True).stdout
    F = json.loads(end)['format']; from datetime import datetime
    guess = datetime.fromisoformat(F['tags']['creation_time'].replace('Z', '+00:00')).timestamp() - float(F['duration']); best = []
    for lag in np.arange(-3, 3, 1 / 60):
        i = [int(round((t - guess - lag) * 30)) for t in ev]; i = [k for k in i if 0 <= k < len(d) - 3]
        best.append((sum(d[k:k + 3].max() for k in i) / max(len(i), 1), len(i), lag))
    top = max(best); return guess + top[2], top
if __name__ == '__main__':
    for n in sys.argv[1:]: s, top = start(n); print(n, round(s, 3), 'match %.2f over %d events, shift %.2f' % top)
