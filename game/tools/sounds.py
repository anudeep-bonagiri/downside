#!/usr/bin/env python3
"""Make every sound in the game from sine waves and noise. Nothing recorded, nothing borrowed."""
import os, wave
import numpy as np
SR = 48000; OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/assets/audio'); rng = np.random.default_rng(7)
def t(s): return np.arange(int(SR * s)) / SR
def modes(sec, f0, parts, attack=0.001):
    x = t(sec); y = sum(a * np.sin(2 * np.pi * f0 * r * x + p) * np.exp(-x / d) for r, a, d, p in parts)
    return y * np.minimum(1, x / attack)
def low(x, hz):
    f = np.fft.rfft(x); w = np.fft.rfftfreq(len(x), 1 / SR); return np.fft.irfft(f / (1 + (w / hz) ** 4), len(x))
def band(x, lo, hi): return low(x, hi) - low(x, lo)
def save(name, y, peak=0.8):
    y = y / np.max(np.abs(y)) * peak; n = min(len(y), 400); 
    if name != 'roll': y[-n:] *= np.linspace(1, 0, n)
    with wave.open(f'{OUT}/{name}.wav', 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((y * 32767).astype('<i2').tobytes())
os.makedirs(OUT, exist_ok=True)
for i, f in enumerate((2350, 2620, 2090)):          # glass on wood
    x = t(.35); knock = modes(.35, 190 + 15 * i, [(1, 1, .03, 0), (2.3, .5, .016, 1)]) + band(rng.normal(size=len(x)), 300, 2500) * np.exp(-x / .006) * 1.2
    save(f'tap{i+1}', knock * .8 + modes(.35, f, [(1, .5, .05, 0), (2.71, .25, .025, 1), (5.2, .1, .012, 2)]))
for i in range(3):                                   # glass on glass
    save(f'clink{i+1}', modes(.5, 3300 * (1 + .13 * i), [(1, 1, .09, 0), (2.76, .5, .05, 1), (5.4, .25, .02, 2)]), .6)
for i, f in enumerate((587.33, 698.46, 880.0)):      # rings: D, F, A
    save(f'ring{i+1}', modes(1.8, f, [(1, 1, .55, 0), (2.0, .35, .4, 0), (2.76, .3, .22, 1), (5.4, .14, .09, 2)], .003), .7)
x = t(1.9)                                           # down lets go: a held breath, then a deep fall
f = 74 * np.exp(-np.maximum(0, x - .33) * .55) + 6 * np.exp(-((x - .33) / .1) ** 2)
body = np.sin(2 * np.pi * np.cumsum(f) / SR); env = np.where(x < .33, (x / .33) ** 2 * .35, np.exp(-(x - .33) / .55))
air = band(rng.normal(size=len(x)), 180, 900) * np.exp(-((x - .75) / .35) ** 2) * .9
save('flip', (body + .35 * np.sin(4 * np.pi * np.cumsum(f) / SR)) * env + air, .85)
y = np.zeros(int(SR * 3.4))                          # home: the three ring notes, then the octave
for k, f in enumerate((293.66, 440, 587.33, 698.46, 880, 1174.66)):
    n = modes(2.6, f, [(1, 1, .9, 0), (2, .3, .6, 0), (2.76, .2, .3, 1)], .004); s = int(SR * .075 * k); y[s:s + len(n)] += n * (.9 - .08 * k)
save('home', y, .8)
n = SR * 2; r = rng.normal(size=n)                   # rolling: loops cleanly because it is built in a circle
W = np.fft.rfftfreq(n, 1 / SR); S = np.fft.rfft(r) * (np.exp(-((np.log(W + 1) - np.log(260)) / .55) ** 2) + .16 * np.exp(-((np.log(W + 1) - np.log(1500)) / .4) ** 2))
save('roll', np.fft.irfft(S, n) * (1 + .3 * np.sin(2 * np.pi * 9 * np.arange(n) / n * 2)), .6)
print('wrote', len(os.listdir(OUT)), 'sounds')
