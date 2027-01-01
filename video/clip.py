#!/usr/bin/env python3
"""Cut a clip from a take and lay the game's own sounds in where its log says it played them. The emulator's recorder saves no sound.
uv run --with numpy python video/clip.py TAKE FROM SECONDS CROP OUT.mp4   e.g. 2027/living 15.2 11.4 2160:1440:0:250 site/public/puzzle.mp4"""
import os, subprocess, sys, tempfile, wave
import numpy as np
here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, here)
take, at, secs, crop, out = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), sys.argv[4], os.path.abspath(sys.argv[5])
import sync; os.chdir(here); SR = 48000; zero, _ = sync.start(take); mix = np.zeros(int((secs + 2) * SR)); n = 0
pcm = lambda name: np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', f'../game/app/src/main/assets/audio/{name}.wav', '-ac', '1', '-ar', str(SR), '-f', 's16le', '-'], capture_output=True, check=True).stdout, '<i2') / 32768
for t, kind, rest in sync.events(take):
    t -= zero + at
    if kind == 'SOUND' and 0 <= t < secs: name, vol = rest.split()[:2]; a = pcm(name) * float(vol) * .55; i = int(t * SR); a = a[:len(mix) - i]; mix[i:i + len(a)] += a; n += 1
mix = np.tanh(mix[:int(secs * SR)] * 1.6); mix[-SR // 4:] *= np.linspace(1, 0, SR // 4)
with tempfile.NamedTemporaryFile(suffix='.wav') as f:
    w = wave.open(f.name, 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((mix * 32767).astype('<i2').tobytes()); w.close()
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', str(at), '-t', str(secs), '-i', f'takes/{take}.mp4', '-i', f.name, '-vf', f'crop={crop},scale=1280:-2,fps=30', '-c:v', 'libx264', '-crf', '25', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '96k', '-movflags', '+faststart', '-shortest', out], check=True)
print(f'{n} sounds laid in, loudest {np.abs(mix).max():.2f}, {os.path.getsize(out) // 1024} KB')
