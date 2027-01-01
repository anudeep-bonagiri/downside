# Downside

Pinch any wall and it becomes the floor. A gravity puzzle played in the room you are sitting in, for PICO OS 6.

![A living room where the ceiling has become the floor: the marble falls up, trailing light, toward a brass cup](docs/img/turn.jpg)

The lights go down. A glass marble is resting somewhere, and a small brass cup is stuck to a wall or the ceiling. Look at a surface and pinch. A thread of light runs to it, and that way becomes down.

Your first pinch also draws the room as a height map. Walls wear lines, one every twenty centimetres. Whatever is down wears rings, spreading from the spot you pinched. Turn it again and the lines let go, sweep across, and settle the new way like plucked strings. The marble falls across the room, and fine dust drifts the same way, so you can always see which way is down.

The cup is dark until the marble has gone through the ring, so you plan: this wall first, then that one. Get it into the cup before you run out of turns. Every third puzzle, fifty marbles pour in and you can turn the room over as often as you like.

![Fifty glowing marbles resting on a bedroom wall, their colours falling on the curtains and shelves](docs/img/light.jpg)

## Every puzzle is made from your room

There are no levels in the app. The game reads the room mesh, finds its big flat faces, and pushes a marble-sized ball along each possible fall to see where it would stop. It searches those falls for a place that takes exactly the wanted number of turns, and puts the cup there. So each puzzle has an answer before you see it.

`python3 game/prove.py` checks that. It lets the game play its own answers in two different emulator rooms, then solves the first puzzle with a real gaze and pinch. The recorded runs, including the ones that failed, are in [docs/PROOF.md](docs/PROOF.md).

## Does the ring rule matter?

In 3 scanned homes the game was never tuned on, the obvious move, one pinch straight at the cup, won 30 of 54 puzzles under the first rule and 9 of 54 under the rule now. The 9 are the first puzzle of each set, which takes one turn on purpose.

`python3 game/measure.py` makes that number, with the emulator up, and writes [docs/numbers.json](docs/numbers.json). It loads real homes from [ARKitScenes](https://github.com/apple/ARKitScenes), scanned with an iPad, in place of the emulator's room. They were picked by their order in the set's list, before anyone looked. There were five. In two the game found no puzzle: each has about 40 cm of clear floor around the player. In the other three it played 15 of its own answers and all 15 went in the cup, at most 9.4 cm off plan. The obvious move was worked out with the game's own fall search, not played by people.

## Where PICO's SDK does the work

| What | Where |
|---|---|
| Room mesh, live, with collision | [Room.kt](game/app/src/main/java/com/downside/game/Room.kt) `MeshTrackingManager` |
| Planning falls against the real room | [Puzzle.kt](game/app/src/main/java/com/downside/game/Puzzle.kt) `rayCast`, `convexCast` |
| Turning gravity while the game runs | [Gravity.kt](game/app/src/main/java/com/downside/game/Gravity.kt) `PhysicsWorldComponent` |
| Gaze and pinch on the room itself | [Stage.kt](game/app/src/main/java/com/downside/game/Stage.kt) `detectSpatialTapGesture` |
| The height lines, glass and light | [materials.py](game/tools/materials.py) writes the shader graphs, packed by PICO Spatial Editor |
| Sound from the place that made it | [Sound.kt](game/app/src/main/java/com/downside/game/Sound.kt) `ObjectAudioComponent` |

Every sound is made by [sounds.py](game/tools/sounds.py) from sine waves and noise. Nothing is recorded or borrowed.

## Run it

You need the PICO Spatial SDK 6.3, PICO Spatial Editor and a running PICO emulator (`pico-cli emulator start`), plus Android Studio for its Java.

```
bash game/run.sh            # debug build: build, install, launch
bash game/run-release.sh    # the build people should play
python3 game/prove.py       # needs the debug build, takes about two minutes
python3 game/leave.py       # a wrong start, the home key, and coming back
python3 game/measure.py     # the numbers above, about four minutes, needs uv
```

In the emulator, the first pinch after moving the pointer can use the old gaze. Pinch again if the wrong wall answers.

## Limits

- It has only been run in the PICO emulator, not on a headset.
- In a very large space, like the emulator's museum courtyard, some puzzles are shorter than planned.
- In a cramped room with little clear floor it may find no puzzle, and asks you to face more of the room.
- The room reader in `Room.kt` started from PICO's SpatialMesh sample (Apache 2.0). The notice is in the file.
