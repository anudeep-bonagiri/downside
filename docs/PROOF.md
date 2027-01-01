# Proof it runs live

Newest last. Each entry is a real run of the sponsor's tech in this project.
- `hack prove -- <command>` runs the command with .env.local loaded and records what it printed.
- `hack prove --saw "what you saw"` records a run only a person can do: a camera on your face, a phone, a device.

## 2026-12-23 16:10 PASS command: `bash spike/prove.sh`
Commit: 23b5e44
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

## 2026-12-23 16:56 FAIL command: `python3 game/prove.py`
Commit: ad9d324
Exit 1 in 117 s
```
FAIL livingroom_day: 3 puzzles solved with the planned answer, 0 failed, landings at most 0.7 cm off plan, 1 pours of 50, frame rate 52 to 60
PASS bedroom_day: 6 puzzles solved with the planned answer, 0 failed, landings at most 4.6 cm off plan, 2 pours of 50, frame rate 52 to 59
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (-1.42,0.62,-4.55) marble (-1.39,0.63,
```

## 2026-12-23 16:59 FAIL command: `python3 game/prove.py`
Commit: ad9d324
Exit 1 in 132 s
```
FAIL livingroom_day: 3 puzzles in a row solved in 60 s at triple speed with the planned answer, 4 failed, landings at most 59.6 cm off plan, 1 pours of 50, frame rate 54 to 60, 4 different of 4
PASS bedroom_day: 5 puzzles in a row solved in 32 s at triple speed with the planned answer, 0 failed, landings at most 6.2 cm off plan, 1 pours of 50, frame rate 53 to 58, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.28,0.46,-4.54) marble (1.32,0.45,-3
```

## 2026-12-23 17:04 PASS command: `python3 game/prove.py`
Commit: ad9d324
Exit 0 in 104 s
```
PASS livingroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 7.0 cm off plan, 1 pours of 50, frame rate 53 to 59, 5 different of 5
PASS bedroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 6.2 cm off plan, 1 pours of 50, frame rate 53 to 59, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (-2.07,0.45,-4.54) marble (-2.04,0.45,
```

## 2026-12-23 17:15 FAIL command: `python3 game/prove.py`
Commit: 711ddc3
Exit 1 in 124 s
```
FAIL livingroom_day: 3 puzzles in a row solved in 60 s at triple speed with the planned answer, 3 failed, landings at most 87.5 cm off plan, 1 pours of 50, frame rate 51 to 59, 4 different of 4
PASS bedroom_day: 5 puzzles in a row solved in 24 s at triple speed with the planned answer, 0 failed, landings at most 0.0 cm off plan, 1 pours of 50, frame rate 51 to 59, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.46,0.47,-4.54) marble (1.48,0.47,-3
```

## 2026-12-23 17:21 PASS command: `python3 game/prove.py`
Commit: 711ddc3
Exit 0 in 99 s
```
PASS livingroom_day: 5 puzzles in a row solved in 28 s at triple speed with the planned answer, 0 failed, landings at most 11.5 cm off plan, 1 pours of 50, frame rate 50 to 59, 5 different of 5
PASS bedroom_day: 5 puzzles in a row solved in 29 s at triple speed with the planned answer, 0 failed, landings at most 12.7 cm off plan, 1 pours of 50, frame rate 50 to 58, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.46,0.46,-4.54) marble (1.48,0.46,-3
```

## 2026-12-23 17:28 PASS command: `python3 game/prove.py`
Commit: c91b749
Exit 0 in 102 s
```
PASS livingroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 7.2 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 51 to 59, 4 different of 5
PASS bedroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 1.1 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 50 to 59, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (-0.00,1.00,-0.00) at (-0.03,3.69,-3.91) marble (-0.00,0.94,
```

## 2026-12-23 17:37 PASS command: `python3 game/prove.py`
Commit: 7d2dffe
Exit 0 in 106 s
```
PASS livingroom_day: 5 puzzles in a row solved in 34 s at triple speed with the planned answer, 0 failed, landings at most 7.2 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 48 to 58, 4 different of 5
PASS bedroom_day: 5 puzzles in a row solved in 32 s at triple speed with the planned answer, 0 failed, landings at most 1.1 cm off plan and 0.1 cm off the surface, 1 pours of 50, frame rate 48 to 59, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.29,0.47,-4.54) marble (1.32,0.46,-3
```

## 2026-12-23 17:58 PASS command: `python3 game/prove.py`
Commit: d1f8d68
Exit 0 in 102 s
```
PASS livingroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 7.1 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 47 to 59, 5 different of 5
PASS bedroom_day: 5 puzzles in a row solved in 32 s at triple speed with the planned answer, 0 failed, landings at most 5.5 cm off plan and 0.1 cm off the surface, 1 pours of 50, frame rate 51 to 59, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (-0.00,1.00,-0.00) at (-0.41,3.69,-3.91) marble (-0.37,0.93,
```

## 2026-12-23 18:02 PASS command: `python3 game/prove.py`
Commit: 227a6ec
Exit 0 in 102 s
```
PASS livingroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 8.0 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 52 to 58, 5 different of 5
PASS bedroom_day: 5 puzzles in a row solved in 32 s at triple speed with the planned answer, 0 failed, landings at most 5.5 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 50 to 59, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (-0.00,1.00,-0.00) at (-0.41,3.69,-3.91) marble (-0.37,0.93,
```

## 2026-12-23 18:32 PASS command: `python3 game/prove.py`
Commit: 0e52d41
Exit 0 in 100 s
```
PASS livingroom_day: 5 puzzles in a row solved in 28 s at triple speed with the planned answer, 0 failed, landings at most 0.9 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 50 to 58, 5 different of 5
PASS bedroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 0.4 cm off plan and -0.0 cm off the surface, 1 pours of 50, frame rate 44 to 59, 5 different of 5
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (-1.41,0.63,-4.55) marble (-1.38,0.64,
```

## 2026-12-23 22:58 PASS command: `python3 game/prove.py`
Commit: c54eb86
Exit 0 in 127 s
```
PASS livingroom_day: 5 puzzles in a row solved in 34 s at triple speed with the planned answer, 0 failed, landings at most 7.3 cm off plan and 0.0 cm off the surface, 1 pours of 50, frame rate 36 to 58, 4 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 36 s at triple speed with the planned answer, 0 failed, landings at most 38.0 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 40 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.46,0.48,-4.54) marble (1.48,0.48,-3
PASS a marble in the cup without the ring is told why
```

## 2026-12-23 23:13 FAIL command: `python3 game/prove.py`
Commit: ba27a23
Exit 1 in 146 s
```
FAIL livingroom_day: 4 puzzles in a row solved in 60 s at triple speed with the planned answer, 1 failed, landings at most 7.2 cm off plan and 0.0 cm off the surface, 1 pours of 50, frame rate 26 to 60, 4 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 32 s at triple speed with the planned answer, 0 failed, landings at most 1.1 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.46,0.48,-4.54) marble (1.48,0.48,-3
PASS a marble in the cup without the ring is told why
```

## 2026-12-23 23:30 PASS command: `python3 game/prove.py`
Commit: ba27a23
Exit 0 in 125 s
```
PASS livingroom_day: 5 puzzles in a row solved in 33 s at triple speed with the planned answer, 0 failed, landings at most 7.2 cm off plan and 0.0 cm off the surface, 1 pours of 50, frame rate 41 to 58, 4 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 32 s at triple speed with the planned answer, 0 failed, landings at most 1.1 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 49 to 59, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.46,0.48,-4.54) marble (1.48,0.48,-3
PASS a marble in the cup without the ring is told why
```

## 2026-12-24 01:29 PASS command: `python3 game/prove.py`
Commit: f472e35
Exit 0 in 118 s
```
PASS livingroom_day: 5 puzzles in a row solved in 33 s at triple speed with the planned answer, 0 failed, landings at most 7.2 cm off plan and 0.0 cm off the surface, 1 pours of 50, frame rate 46 to 58, 4 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 32 s at triple speed with the planned answer, 0 failed, landings at most 38.0 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 49 to 59, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.46,0.48,-4.54) marble (1.48,0.48,-3
PASS a marble in the cup without the ring is told why
```

## 2026-12-24 02:10 PASS command: `python3 game/prove.py`
Commit: 43c038d
Exit 0 in 116 s
```
PASS livingroom_day: 5 puzzles in a row solved in 33 s at triple speed with the planned answer, 0 failed, landings at most 7.6 cm off plan and 0.0 cm off the surface, 1 pours of 50, frame rate 50 to 59, 4 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 7.6 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 50 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,-0.00,-1.00) at (1.46,0.48,-4.54) marble (1.48,0.48,-3
PASS a marble in the cup without the ring is told why
```

## 2026-12-31 20:01 FAIL command: `python3 game/prove.py`
Commit: ad576c4
Exit 1 in 122 s
```
PASS livingroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 0.5 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 47 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 3.6 cm off plan and 1.2 cm off the surface, 1 pours of 50, frame rate 50 to 57, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,1.00,0.00) at (1.39,3.69,-3.97) marble (1.35,0.48,-3.7
FAIL a marble in the cup without the ring is told why
```

## 2026-12-31 20:03 PASS command: `python3 game/prove.py`
Commit: 1c4bbc3
Exit 0 in 115 s
```
PASS livingroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 1.0 cm off plan and 1.0 cm off the surface, 1 pours of 50, frame rate 50 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 4.6 cm off plan and 1.0 cm off the surface, 1 pours of 50, frame rate 51 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (-0.03,0.00,-1.00) at (-1.42,0.66,-4.55) marble (-1.35,0.66,
PASS a marble in the cup without the ring is told why
```

## 2026-12-31 22:40 PASS command: `python3 game/prove.py`
Commit: f0af5cc
Exit 0 in 117 s
```
PASS livingroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 0.5 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 47 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 2.0 cm off plan and 0.6 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (-0.03,0.00,-1.00) at (1.49,0.48,-4.54) marble (1.53,0.48,-3
PASS a marble in the cup without the ring is told why
```

The next five runs were made between 23:38 and 23:50 and written down by hand at 23:50, so the time in each heading is when it was written, not when it ran. The last three ran on the change that became 4c7a50d a moment later.

## 2026-12-31 23:50 PASS command: `python3 game/prove.py`
Commit: 0087555
Exit 0. The output was not kept. All four lines said PASS, with no puzzle without a ring.

## 2026-12-31 23:50 FAIL command: `python3 game/prove.py`
Commit: 0087555
Exit 1. The output was not kept. Both rooms and the real pinch said PASS. The last line was `FAIL a marble in the cup without the ring is told why`. The game log showed why: `LEVEL 2 best 2 rings 0`, then `HOME level 2 used 1 best 2`. Puzzle 2 had fallen back to a cup with no ring, so the cup was lit and the marble counted. The test now takes the next puzzle that has a ring.

## 2026-12-31 23:50 PASS command: `python3 game/prove.py`
Commit: 4c7a50d
Exit 0 in about 115 s
```
PASS livingroom_day: 5 puzzles in a row solved in 29 s at triple speed with the planned answer, 0 failed, landings at most 1.0 cm off plan and 1.0 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 2.5 cm off plan and 0.8 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (-0.03,0.00,-1.00) at (-1.42,0.66,-4.55) marble (-1.34,0.66,
PASS a marble in the cup without the ring is told why: puzzle 2
```

## 2026-12-31 23:50 PASS command: `python3 game/prove.py`
Commit: 4c7a50d
Exit 0 in about 115 s
```
PASS livingroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 1.0 cm off plan and 1.0 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 1.9 cm off plan and 0.8 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (-0.03,0.00,-1.00) at (1.44,0.48,-4.54) marble (1.48,0.48,-3
PASS a marble in the cup without the ring is told why: puzzle 2
```

## 2026-12-31 23:50 PASS command: `python3 game/prove.py`
Commit: 4c7a50d
Exit 0 in about 115 s
```
PASS livingroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 0.5 cm off plan and 0.5 cm off the surface, 1 pours of 50, frame rate 51 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 2.0 cm off plan and 1.2 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (-0.03,0.00,-1.00) at (1.40,0.48,-4.54) marble (1.44,0.48,-3
PASS a marble in the cup without the ring is told why: puzzle 2
```

## 2026-12-31 23:57 PASS command: `python3 game/prove.py`
Commit: cd78c85
Exit 0 in 116 s
```
PASS livingroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 1.0 cm off plan and 1.0 cm off the surface, 1 pours of 50, frame rate 50 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 30 s at triple speed with the planned answer, 0 failed, landings at most 1.6 cm off plan and 1.0 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (-0.03,0.00,-1.00) at (-1.42,0.66,-4.55) marble (-1.33,0.66,
PASS a marble in the cup without the ring is told why: puzzle 2
```

## 2027-01-01 01:06 FAIL command: `python3 game/prove.py`
My mistake, not the game's: the release build was installed, and this test needs the debug build, as the README says. The release build has no hook to play by itself.
Commit: 7d1280e
Exit 1 in 181 s
```
FAIL livingroom_day: 0 puzzles in a row solved in 60 s at triple speed with the planned answer, 0 failed, landings at most 0.0 cm off plan and 0.0 cm off the surface, 0 pours of 50, frame rate 58 to 60, 1 different of 1, without a ring after the first: 0
FAIL bedroom_day: 0 puzzles in a row solved in 60 s at triple speed with the planned answer, 0 failed, landings at most 0.0 cm off plan and 0.0 cm off the surface, 0 pours of 50, frame rate 59 to 60, 1 different of 1, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (0.00,1.00,0.00) at (1.25,3.69,-3.87) marble (1.22,0.48,-3.6
FAIL a marble in the cup without the ring is told why: puzzle 2
```

## 2027-01-01 01:20 PASS command: `python3 game/prove.py`
Commit: 6f79b37
Exit 0 in 114 s
```
PASS livingroom_day: 5 puzzles in a row solved in 29 s at triple speed with the planned answer, 0 failed, landings at most 1.0 cm off plan and 1.0 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS bedroom_day: 5 puzzles in a row solved in 31 s at triple speed with the planned answer, 0 failed, landings at most 2.1 cm off plan and 0.7 cm off the surface, 1 pours of 50, frame rate 49 to 58, 5 different of 5, without a ring after the first: 0
PASS real gaze and pinch solves level 1: TURN 1 to (-0.03,0.00,-1.00) at (1.91,0.48,-4.59) marble (1.95,0.48,-3
PASS a marble in the cup without the ring is told why: puzzle 2
```
