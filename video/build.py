#!/usr/bin/env python3
"""Cut the video. Picture: real emulator recordings from takes/. Sound: the game's own files, placed where the log says
the game played them, because the emulator's recorder saves no sound. Voice: voice/*.wav from record.sh. A missing line stops
the cut. DRAFT=1 uses a computer voice and writes build/draft.mp4 only. The cut stretches to fit the voice.   build.py -> video/downside.mp4 + .srt"""
import json, os, subprocess, sys, wave
from concurrent.futures import ThreadPoolExecutor
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from sync import events, start
os.chdir(os.path.dirname(os.path.abspath(__file__))); os.makedirs('build', exist_ok=True)
SR, FPS, W, H = 48000, 30, 1920, 1080; BONE, EMBER, NIGHT, DIM = (245, 230, 199), (255, 154, 74), (14, 11, 9), (150, 138, 120)
run = lambda c: subprocess.run(c, check=True); L = json.load(open('lines.json')); GAP = .28; DRAFT = bool(os.environ.get('DRAFT')); OUT = 'build/draft.mp4' if DRAFT else 'downside.mp4'
def pcm(path, extra=()): return np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', path, *extra, '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-'], capture_output=True, check=True).stdout, np.float32).copy()
def voice(k):
    own = f'voice/{k}.wav'
    if not os.path.exists(own):
        if not DRAFT: sys.exit(f'No recorded voice for line {k}: voice/{k}.wav is missing. Record it with record.sh. DRAFT=1 cuts a draft with a computer voice to build/draft.mp4, never to downside.mp4.')
        os.makedirs('build/say', exist_ok=True); own = f'build/say/{k}.aiff'; run(['say', '-v', os.environ.get('VOICE', 'Samantha'), '-r', '178', '-o', own, L[k]])
    a = pcm(own, ['-af', 'highpass=f=70,loudnorm=I=-17:TP=-2']); n = SR // 100
    e = np.array([np.sqrt((a[i:i + n] ** 2).mean()) for i in range(0, len(a) - n, n)]); talk = e > np.percentile(e, 95) * .07
    # Keep 80 ms before a word and 140 ms after it. A longer pause is cut to a natural breath; no word is touched.
    keep = np.array([talk[max(0, i - 14):i + 9].any() for i in range(len(e))]); on = np.where(keep)[0]; out, i = [], on[0]
    while i <= on[-1]:
        j = i
        while j <= on[-1] and keep[j] == keep[i]: j += 1
        bit = a[i * n:j * n].copy()
        if keep[i]: f = min(240, len(bit) // 2); bit[:f] *= np.linspace(0, 1, f); bit[-f:] *= np.linspace(1, 0, f)
        else: bit = np.zeros(min(len(bit), int(.10 * SR)), np.float32)
        out.append(bit); i = j
    return np.concatenate(out)
VO = {k: voice(k) for k in L}; dur = lambda k: len(VO[k]) / SR; mine = sum(os.path.exists(f'voice/{k}.wav') for k in L)
F = lambda size, heavy=False: ImageFont.truetype('/System/Library/Fonts/Avenir Next.ttc', size, index=2 if heavy else 5)
MONO = lambda s: ImageFont.truetype('/System/Library/Fonts/Menlo.ttc', s)
T0 = {n: start(n)[0] for n in ('bedroom', 'living', 'dark')}; EV = {n: [(t - T0[n], k, r) for t, k, r in events(n)] for n in T0}
def at(take, kind, n=0): return [t for t, k, r in EV[take] if k == kind][n]

# ---- pictures drawn for the edit -------------------------------------------------------------
def sheet(name, draw, base=None):
    im = Image.new('RGBA', (W, H), base or (0, 0, 0, 0)); draw(ImageDraw.Draw(im), im); im.save(f'build/{name}.png'); return f'build/{name}.png'
def soft(im, box, a=150):
    from PIL import ImageFilter
    s = Image.new('RGBA', (W, H), (0, 0, 0, 0)); ImageDraw.Draw(s).rounded_rectangle(box, 60, fill=(8, 6, 5, a)); im.alpha_composite(s.filter(ImageFilter.GaussianBlur(40)))
def big(name, text, y=945, size=66, colour=BONE):
    def d(p, im):
        w = p.textlength(text, F(size, True)); soft(im, (W / 2 - w / 2 - 70, y - 40, W / 2 + w / 2 + 70, y + size + 50)); ImageDraw.Draw(im).text((W / 2, y), text, font=F(size, True), fill=colour, anchor='ma')
    return sheet(name, d)
def title(name, sub=True):
    def d(p, im):
        soft(im, (360, 330, 1560, 760), 190); p = ImageDraw.Draw(im); p.text((W / 2, 400), 'Downside', font=F(190, True), fill=BONE, anchor='ma')
        if sub: p.text((W / 2, 640), 'Your room is the game.', font=F(58), fill=EMBER, anchor='ma')
    return sheet(name, d)
def credits():
    def d(p, im):
        soft(im, (60, 850, 1860, 1050), 200); p = ImageDraw.Draw(im)
        p.text((W / 2, 890), 'Kotlin and PICO Spatial SDK 6.3.4.  Agent: Claude Code with pico-cli and PICO Spatial Editor.', font=F(34), fill=BONE, anchor='ma')
        p.text((W / 2, 946), 'All play captured in PICO Emulator 6.3.1. Game sounds laid in from its log. Terminal text shortened from real runs.', font=F(30), fill=DIM, anchor='ma')
    return sheet('credits', d)
def pinch():
    def d(p, im):
        soft(im, (60, 60, 420, 170), 170); p = ImageDraw.Draw(im); p.ellipse((92, 88, 142, 138), outline=EMBER, width=5); p.ellipse((110, 106, 124, 120), fill=EMBER); p.text((166, 90), 'look + pinch', font=F(40, True), fill=BONE)
    return sheet('pinch', d)
def code(name, *lines, right=False):
    """The exact call behind what is on screen, top left."""
    def d(p, im):
        w = max(p.textlength(l, MONO(34)) for l in lines); x = W - 80 - w if right else 80; soft(im, (x - 30, 44, x + w + 30, 84 + 50 * len(lines)), 215); p = ImageDraw.Draw(im)
        for i, l in enumerate(lines): p.text((x, 62 + 50 * i), l, font=MONO(34), fill=EMBER if i == 0 else BONE)
    return sheet(name, d)
SIDE = 860          # the square of play beside the terminal
def terminal(name, lines, foot, under=None):
    """One still for each state of the screen."""
    out = []
    for n in range(len(lines) + 1):
        def d(p, im):
            p.text((80, 96), foot, font=F(50, True), fill=BONE); y = 250
            if under: p.text((W - 80 - SIDE / 2, 992), under(n), font=F(38, True), fill=EMBER, anchor='ma')
            for t, s, c in lines[:n]:
                for part in s.split('\n'): p.text((80, y), part, font=MONO(29), fill=c); y += 44
                y += 26
        out.append(sheet(f'{name}{n}', d, NIGHT + (255,)))
    return out
GREEN, RED = (140, 210, 130), (255, 110, 90)

# ---- the cut: each shot is a stretch of a take, with the lines said over it --------------------
shots, clock = [], 0.0
def shot(take, begin, lines=(), least=0, y=.215, y2=None, over=(), lead=.15, tail=.25, pt=None, speed=1.0, stills=None, game=1.0, src=None, fade=0, only=None):
    """lines: keys, or (key, seconds from the start of the shot at the earliest)."""
    global clock; t, said = lead, []
    for l in lines:
        k, early = l if isinstance(l, tuple) else (l, 0); t = max(t, early); said.append((k, t)); t += dur(k) + GAP
    long = only or max(least, (t - GAP + tail) if said else 0); long = round(long * FPS) / FPS
    shots.append(dict(i=len(shots), take=take, begin=begin, long=long, at=clock, said=said, y=y, y2=y if y2 is None else y2, over=over, pt=pt, speed=speed, stills=stills, game=game, src=src, fade=fade)); clock += long
A2, A3 = 10.7, 18.1
shot('windows', 5.0, ['a1'], y=.27, tail=.15, over=[(big('w1', 'A flat window.'), .2, 99)], game=0)
shot('windows', A2, ['a2'], y=.27, tail=.15, over=[(big('w2', 'Same window.'), .05, 99)], game=0)
shot('windows', A3, ['a3'], y=.27, tail=.15, over=[(big('w3', 'Same window.'), .05, 99)], game=0)
shot('windows', .4, ['a5'], y=.27, tail=.15, over=[(big('w5', 'The room is the best part.'), .6, 99)], game=0)
b = at('living', 'TURN'); pre = max(3.4, dur('b1') + dur('b2') + 1.7)
shot('living', b - pre, ['b1', ('b2', pre - dur('b2') - .35), ('b3', pre + .5)], least=pre + 5.0, y=.222, over=[(title('title', False), .1, dur('b1') + .5), (pinch(), pre - .3, 1.6)])
c1 = at('living', 'TURN', 1); c2 = at('living', 'TURN', 2); pre = dur('c1') + .5
shot('living', c1 - min(pre, 5.0), ['c1', 'c2'], least=min(pre, 5.0) + (c2 - c1) + 3.4, y=.222, over=[(pinch(), min(pre, 5.0) - .3, 1.4), (pinch(), min(pre, 5.0) + c2 - c1 - .3, 1.4)])
shot('bedroom', at('bedroom', 'LEVEL', 1) + .3, ['d1'], y=.222)
# How it works: each step filmed in the game, with the call that does it named on screen.
v = dur('m1')
m = at('bedroom', 'MESH'); size = next(r for t, k, r in EV['bedroom'] if k == 'MESH').split(); cut1 = v * .26       # "... into a mesh." | "I cast 168 rays ..."
shot('bedroom', m - .5, ['m1'], only=cut1, y=.30, speed=min(1, 6.6 / cut1), over=[(code('k1', 'MeshTrackingManager', f'{size[0]} pieces, {int(size[2]):,} triangles'), .3, 99)], game=0)
shot('bedroom', at('bedroom', 'RAYS') + .1, [], only=v + .15 + .25 - cut1, y=.222, speed=min(1, 11.6 / (v - cut1 + .5)), over=[(code('k2', 'Scene.rayCast()  x 168, all around you', 'one colour = one surface normal'), .1, 99)], game=0)
v = dur('m2')
shot('bedroom', at('bedroom', 'XRAY') - .3, ['m2'], y=.222, speed=max(.55, min(1.2, 7.3 / (v * .72))), over=[(code('k3', 'Scene.convexCast(sphere)', 'red: clips something, or no flat landing'), .3, v * .66), (code('k4', 'breadth-first search', 'shortest path = exactly 2 turns'), v * .72, 99)], game=0)
v = dur('m3'); t2 = at('bedroom', 'TURN', 1)
shot('bedroom', t2 - 1.2, ['m3'], least=5, y=.222, speed=min(1, (at('bedroom', 'HOME', 1) + 1.4 - t2 + 1.2) / (v + .4)), over=[(code('k5', 'PhysicsWorldComponent.gravity', 'turned to face the wall you pinched'), .3, v * .34), (code('k6', 'CollisionDetectionMode.CONTINUOUS', 'test: 130 hard throws at a corner, 0 got out'), v * .37, 99)])
v = dur('m4'); t3 = at('bedroom', 'TURN', 3)
shot('bedroom', t3 - .5, ['m4'], least=5, y=.222, speed=min(1, (at('bedroom', 'HOME', 2) + 1.2 - t3 + .5) / (v + .4)), over=[(code('k7', 'ShaderGraphMaterial', 'height = -dot(position, down) - floor', right=True), .3, v * .64), (code('k8', 'ShaderGraphMaterial', 'a line every 0.2 m of height', right=True), v * .68, 99)])
e1 = at('bedroom', 'POURED') - 1.9
shot('bedroom', e1, ['e1', ('e2', 5.4)], least=at('bedroom', 'SLOSH', 1) - e1 + 4.2, y=.215, y2=.05, pt=at('bedroom', 'SLOSH') - e1 + .3)
v = dur('f1') + GAP + dur('f1b')
q = dur('f1') + GAP
# Real speed: the agent's own pinches in the picture land on the commands and the log beside it.
t1, t2 = at('living', 'TURN', 1), at('living', 'TURN', 2); hit = q + 1.5
term = [(0, 'Puzzle.kt\n+ val ball = room.sweep(p, d) ?: return null', GREEN), (dur('f1') * .42, '$ pico-cli app launch com.downside.game', BONE), (q + .1, '$ pico-cli capture screenshot', BONE), (hit - .5, '$ pico-cli emulator input tap\n    --source eye_hand --x .252 --y .219', BONE), (hit + .3, '$ adb logcat -s DOWNSIDE\nTURN 1 at (-1.36,3.19,-3.43)', EMBER),
        (hit + t2 - t1 + .1, 'marble (-1.32,3.10,-3.32)\nplan   (-1.32,3.10,-3.31)   1 cm off', EMBER)]
shot('', 0, ['f1', 'f1b'], stills=(terminal('ta', term, 'The agent plays its own game', lambda n: 'The agent playing'), [t for t, *_ in term], 'living', t1 - hit, 1.0), game=0)
# The bug hunt: the marble's path as the game logged it, seen from the side, before and after the fix.
def path(log):
    """(seconds, distance to the far wall, height) after the second turn, from a saved log."""
    import re
    rows = open(log).read().split('TURN 2 ')[1].splitlines()[1:]; out = []
    for r in rows:
        if m := re.match(r'AT ([\d.]+) \(([-\d.]+),([-\d.]+),([-\d.]+)\)', r): out.append((float(m[1]), float(m[4]), float(m[3])))
    return [(t - out[0][0], z, y) for t, z, y in out if t - out[0][0] <= 1.6]
def replay(name, runs, long):
    """runs: (log, second it starts, colour, words at the end, how fast). A later run takes over the picture."""
    runs = [(path(l), *rest) for l, *rest in runs]; S = SIDE; X = lambda z: int(90 + (z + 4.22) / 1.75 * 660); Y = lambda y: int(120 + (3.19 - y) / 2.35 * 660)
    p = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{S}x{S}', '-r', str(FPS), '-i', '-', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '14', '-pix_fmt', 'yuv420p', f'takes/{name}.mp4'], stdin=subprocess.PIPE)
    for n in range(int((long + 1) * FPS)):
        pts, hold, colour, note, fast = [x for x in runs if x[1] <= n / FPS or x is runs[0]][-1]; t = max(0, n / FPS - hold) * fast; im = Image.new('RGB', (S, S), (24, 20, 17)); d = ImageDraw.Draw(im)
        d.line((X(-4.22), Y(3.19), X(-2.5), Y(3.19)), fill=BONE, width=6); d.line((X(-4.22), Y(3.19), X(-4.22), Y(.95)), fill=BONE, width=6)
        d.text((X(-3.0), Y(3.19) - 46), 'ceiling', font=F(28), fill=DIM); d.text((X(-4.22) + 16, Y(.95) - 30), 'wall', font=F(28), fill=DIM)
        for j in range(0, 20, 2): a, b = (-3.32 - .81 * j / 20, -3.32 - .81 * (j + 1) / 20); d.line((X(a), Y(3.10), X(b), Y(3.10)), fill=DIM, width=4)
        d.ellipse((X(-4.13) - 94, Y(3.10) - 70, X(-4.13) + 94, Y(3.10) + 70), outline=EMBER, width=5); d.text((X(-4.13) + 108, Y(3.10) + 26), 'the cup catches within 25 cm', font=F(28), fill=EMBER)
        seen = [(z, y) for s, z, y in pts if s <= t]; nxt = next(((s, z, y) for s, z, y in pts if s > t), None)
        if nxt and seen:
            s0 = max(s for s, *_ in pts if s <= t); u = (t - s0) / (nxt[0] - s0); z, y = seen[-1]; seen.append((z + (nxt[1] - z) * u, y + (nxt[2] - y) * u))
        q = [(X(z), Y(y)) for z, y in seen] or [(X(pts[0][1]), Y(pts[0][2]))]
        if len(q) > 1: d.line(q, fill=colour, width=7, joint='curve')
        d.ellipse((q[-1][0] - 24, q[-1][1] - 24, q[-1][0] + 24, q[-1][1] + 24), fill=colour)
        if not nxt: d.text((S / 2 + 60, 640), note, font=F(44, True), fill=colour, anchor='ma')
        p.stdin.write(im.tobytes())
    p.stdin.close(); p.wait()
side = lambda n: "Side view, drawn from the game's log, slowed"
v = dur('f3'); hunt = [(0, '$ python3 game/prove.py', BONE), (v * .08, 'FAIL  livingroom_day\n      4 solved, 1 failed\n      frame rate dipped to 26', RED), (v * .34, 'replay, nothing else running\n      3 runs, 0 failed', BONE), (v * .50, 'replay, machine under load\n      bug is back', RED), (v * .64, 'log position, speed, frame time\n      a slow stretch: marble leaves its path\n      rests 1.854 m from plan', EMBER)]
replay('_thrown', [('trace-before.txt', v * .64, RED, '1.85 m off', .5)], v + 1)
shot('', 0, ['f3'], stills=(terminal('tc', hunt, 'It retraced its steps', side), [t for t, *_ in hunt], '_thrown', 0, 1.0), game=0)
v = dur('f4'); cure = [(0, 'cup pull:  a = 14 x - 7.5 v', BONE), (v * .20, 'tests play at 3x speed, players at 1x\nat 3x the damping was scaled by 9, not 3\nunstable when 67.5 dt > 2: frames over 30 ms', RED), (v * .58, 'Game.kt\n- pull = flat * 14 - side * 7.5\n+ damp = min(7.5 * t, 0.5 / dt)\n+ pull = ease * min(1, most / |ease|)', BONE), (v * .76, 'replay, down to 16 frames a second: 0 failed', GREEN), (v * .87, '$ python3 game/prove.py\nPASS  living room, 5 in a row, within 7.6 cm\nPASS  bedroom, 5 in a row, within 7.6 cm', GREEN)]
replay('_landed', [('trace-before.txt', v * .30, RED, '1.85 m off', .45), ('trace-after.txt', v * .62, GREEN, 'in the cup', .45)], v + 1)
shot('', 0, ['f4'], stills=(terminal('td', cure, 'Then it fixed the cause', side), [t for t, *_ in cure], '_landed', 0, 1.0), game=0)
k = at('dark', 'DARK')
shot('old', 12.0, ['g0', 'g1'], y=0, speed=.5, over=[(big('g', 'Old version: the cup already glows', y=330, size=46), .3, dur('g0') + .2), (big('gq', 'My note: "you first don\'t know to hit the rings"', y=330, size=46), dur('g0') + .5, 99)], game=0)
shot('dark', k - 2.3, ['g2'], least=5.6, y=.222, over=[(big('g2', 'Now: dark until the ring', y=330, size=46), .2, 2.0)])
s = at('bedroom', 'SLOSH', 1) + 3.6
shot('bedroom', s, ['h1'], least=3.0, lead=.5, y=.05, over=[(title('title2'), .2, 99), (credits(), .8, 99)], tail=2.6, speed=.55, fade=1.0)
total = clock

# ---- picture ------------------------------------------------------------------------------------
def cut(s):
    out = f"build/s{s['i']:02d}.mp4"; n = s['long']; enc = ['-an', '-r', str(FPS), '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '16', '-pix_fmt', 'yuv420p', out]
    if s['stills']:
        pics, when, take, frm, fast = s['stills']; txt = f"build/s{s['i']:02d}.txt"; when = when + [n]
        with open(txt, 'w') as f:
            for j in range(len(when) - 1): f.write(f"file '{os.path.basename(pics[j + 1])}'\nduration {when[j + 1] - when[j]:.3f}\n")
            f.write(f"file '{os.path.basename(pics[-1])}'\n")
        run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-i', txt, '-ss', str(frm), '-t', f'{n * fast + .5:.3f}', '-i', f'takes/{take}.mp4', '-filter_complex',
             f"[0:v]fps={FPS}[a];[1:v]setpts=(PTS-STARTPTS)/{fast},fps={FPS},scale={SIDE}:{SIDE},eq=gamma={1.0 if take in ('_thrown', '_landed') else 1.1}[b];[a][b]overlay={W - SIDE - 80}:{(H - SIDE) // 2}:eof_action=repeat[v]", '-map', '[v]', '-t', f'{n:.3f}', *enc]); return out
    pan = f"(ih-iw*9/16)*0+ih*({s['y']}+({s['y2']}-{s['y']})*min(1\\,max(0\\,(t-{n * .45 if s['pt'] is None else s['pt']:.2f})/1.4)))"
    if s['take'] == 'three':
        ins = sum((['-ss', str(t), '-t', f'{n + .2:.3f}', '-i', 'takes/windows.mp4'] for t in (5.6, A2 + .3, A3 + .3)), [])
        g = ''.join(f"[{j}:v]fps={FPS},crop=iw:iw*9/16:0:ih*{s['y']},scale={W}:{H},crop={W // 3}:{H}:{W // 3 * j}:0,setpts=PTS-STARTPTS[p{j}];" for j in range(3)) + '[p0][p1][p2]hstack=3,drawbox=x=639:w=3:h=ih:color=black@0.6:t=fill,drawbox=x=1279:w=3:h=ih:color=black@0.6:t=fill[v0]'; m = 3
    else:
        ins = ['-ss', f"{max(0, s['begin']):.3f}", '-t', f"{n * s['speed'] + .3:.3f}", '-i', f"takes/{s['take']}.mp4"]; m = 1
        g = f"[0:v]setpts=(PTS-STARTPTS)/{s['speed']},fps={FPS},crop=iw:iw*9/16:0:'{pan}',scale={W}:{H},eq=gamma={1.0 if s['take'] == 'windows' else 1.1}:saturation=1.08,tpad=stop_mode=clone:stop_duration=6[v0]"
    for j, (png, a, d) in enumerate(s['over']):
        b = min(a + d, n); ins += ['-loop', '1', '-t', f'{n:.3f}', '-i', png]; last = b >= n
        g += f";[{m + j}:v]format=rgba,fade=in:st={a:.2f}:d=0.25:alpha=1" + ('' if last else f",fade=out:st={b - .3:.2f}:d=0.3:alpha=1") + f"[o{j}];[v{j}][o{j}]overlay=format=auto[v{j + 1}]"
    z = len(s['over']); g += f";[v{z}]" + (f"fade=out:st={n - s['fade']:.2f}:d={s['fade']}" if s['fade'] else 'null') + '[v]'
    run(['ffmpeg', '-v', 'error', '-y', *ins, '-filter_complex', g, '-map', '[v]', '-t', f'{n:.3f}', *enc]); return out
with ThreadPoolExecutor(int(os.environ.get("JOBS", 4))) as ex: parts = list(ex.map(cut, shots))

# ---- sound --------------------------------------------------------------------------------------
N = int((total + 1) * SR); talk, play = np.zeros(N), np.zeros(N); SND = {f[:-4]: pcm(f'../game/app/src/main/assets/audio/{f}') for f in os.listdir('../game/app/src/main/assets/audio')}
def put(bus, a, t, g=1.0):
    i = int(t * SR); a = a[:max(0, len(bus) - i)]; bus[i:i + len(a)] += a * g
srt = []
for s in shots:
    for k, t in s['said']: put(talk, VO[k], s['at'] + t); srt.append((s['at'] + t, s['at'] + t + dur(k), L[k]))
    if s['game'] and s['take'] in EV:
        for t, kind, r in EV[s['take']]:
            if kind == 'SOUND' and s['begin'] <= t < s['begin'] + s['long'] * s['speed']: name, vol = r.split()[:2]; put(play, SND[name], s['at'] + (t - s['begin']) / s['speed'], float(vol) * .55)
# A quiet chord under it all, made here from sine waves: D, A, D, F#, warmer once the game begins.
x = np.arange(N) / SR; pad = sum(np.sin(2 * np.pi * f * x + p) * a * (1 + .35 * np.sin(2 * np.pi * r * x + p)) for f, a, r, p in ((73.42, 1, .05, 0), (110, .7, .07, 1), (146.83, .5, .06, 2), (185, .28, .09, 3), (220, .2, .11, 4)))
game_on = next(s['at'] for s in shots if s['take'] == 'living'); pad *= np.interp(x, [0, 2, game_on - .3, game_on + .8, total - 2, total], [0, .35, .35, 1, 1, 0]) * .018
env = np.convolve(np.abs(talk), np.ones(9600) / 9600, 'same'); duck = 1 - .55 * np.clip(env / .03, 0, 1)
mix = talk + (play + pad) * duck; mix = np.tanh(mix / max(1e-6, np.abs(mix).max()) * 1.15) * .85
with wave.open('build/mix.wav', 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((mix * 32767).astype('<i2').tobytes())
stamp = lambda t: '%02d:%02d:%02d,%03d' % (t // 3600, t // 60 % 60, t % 60, t % 1 * 1000)
open('build/draft.srt' if DRAFT else 'downside.srt', 'w').write('\n'.join(f'{i}\n{stamp(a)} --> {stamp(b)}\n{t}\n' for i, (a, b, t) in enumerate(srt, 1)))
open('build/list.txt', 'w').write(''.join(f"file '{os.path.basename(p)}'\n" for p in parts))
run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-i', 'build/list.txt', '-i', 'build/mix.wav', '-c:v', 'copy', '-af', 'loudnorm=I=-15:TP=-1.5', '-c:a', 'aac', '-b:a', '192k', '-ar', '48000', '-ac', '2', '-t', f'{total:.3f}', '-movflags', '+faststart', OUT])
for s in shots: print(f"{s['at']:6.1f}  {s['long']:5.1f}  {s['take'] or 'screen':8} {' '.join(k for k, _ in s['said'])}")
print(f'{total:.1f} s, game starts at {game_on:.1f} s, {mine} of {len(L)} lines in your voice')
