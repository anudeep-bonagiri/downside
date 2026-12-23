# Proof it runs live

Newest last. Each entry is a real run of the sponsor's tech in this project.
- `hack prove -- <command>` runs the command with .env.local loaded and records what it printed.
- `hack prove --saw "what you saw"` records a run only a person can do: a camera on your face, a phone, a device.

## 2026-12-23 16:10 PASS command: `bash spike/prove.sh`
Commit: 9d24af0
Exit 0 in 53 s
```
Success
mesh pieces 0
mesh pieces 34
mesh pieces 48
mesh pieces 48
head (0.00,1.65,0.00) forward (0.00,0.00,-1.00) start (0.00,1.45,-1.00)
TEST floor expected 1.02 moved 1.02 gap 0.000 end (-0.00,0.43,-1.00) normal (-0.00,1.00,-0.00) surface below 0.030 still true 1800ms PASS
TEST right expected 3.30 moved 6.04 gap 2.739 end (6.04,1.46,0.66) normal (-0.85,0.00,0.53) surface below 0.030 still true 5400ms PASS
TEST left expected 4.75 moved 4.75 gap 0.003 end (-4.75,1.40,-1.03) normal (1.00,0.02,-0.09) surface below 0.030 still true 4800ms PASS
TEST back expected 3.52 moved 3.52 gap 0.000 end (0.00,1.45,-4.52) normal (0.00,0.00,1.00) surface below 0.030 still true 3000ms PASS
TEST front expected 1.93 moved 1.93 gap -0.000 end (0.00,1.45,0.93) normal (0.00,0.00,-1.00) surface below 0.030 still true 2400ms PASS
TEST ceiling expected 2.21 moved 2.21 gap 0.000 end (0.00,3.66,-1.00) normal (0.00,-1.00,0.00) surface below 0.030 still true 2400ms PASS
WAKE moved 1.755 m after gravity turned at rest PASS
SELFTEST 6 of 6 landed
aim 0.2,0.3: hit (-2.19,3.09,-4.55) off by 0.2 deg, PASS, log came 0.1s after the command, 1 tap(s)
aim 0.85,0.45: hit (2.56,2.02,-4.68) off by 0.6 deg, PASS, log came 0.1s after the command, 1 tap(s)
aim 0.5,0.75: hit (-0.03,0.78,-2.33) off by 1.5 deg, PASS, log came 0.1s after the command, 1 tap(s)
aim 0.3,0.35: hit (-1.47,2.73,-4.55) off by 0.2 deg, PASS, log came 0.1s after the command, 1 tap(s)
aim 0.7,0.25: hit (1.41,3.44,-4.55) off by 0.6 deg, PASS, log came 0.1s after the command, 1 tap(s)
aim 0.5,0.5: hit (-0.03,1.65,-4.51) off by 0.4 deg, PASS, log came 0.1s after the command, 1 tap(s)
TAPS 6 of 6 landed where aimed
```
