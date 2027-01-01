# Downside

Pinch any wall and it becomes the floor. A gravity puzzle played in the room you are sitting in, for PICO OS 6.

![A living room where the ceiling has become the floor: the marble falls up, trailing light, toward a brass cup](docs/img/turn.jpg)

## Run it

Live page: https://anudeepb.tech/hackathon/pico. It shows the idea and a clip of the real game. The game itself runs on PICO OS 6.

The page needs only Node. Tested on Node 22.13 on a Mac. No key and no account:

```
git clone https://github.com/anudeep-bonagiri/downside.git && cd downside
cd site
npm install
npx vite build
npx vite
```

The last line starts the page and prints its address.

The game needs a Mac with the PICO Spatial SDK 6.3, PICO Spatial Editor, a running PICO emulator (`pico-cli emulator start`), the Android SDK, Gradle 8.13, and Android Studio for its Java. The scripts look for these in the usual folders under your home folder, and for Android Studio in `~/Applications`. If yours are elsewhere, change the first lines of `game/run.sh`. From the top folder:

```
bash game/run.sh            # debug build: build, install, launch
bash game/run-release.sh    # the build people should play
python3 checks/fresh.py     # installs it like a stranger: it has to ask to see the room
python3 game/prove.py       # needs the debug build, takes about two minutes
python3 game/leave.py       # a wrong start, the home key, and coming back
python3 game/measure.py     # the numbers below, about eight minutes, needs uv
```

In the emulator, the first pinch after moving the pointer can use the old gaze. Pinch again if the wrong wall answers.

## Play it

No build needed. Get [downside.apk](https://github.com/anudeep-bonagiri/downside/releases/download/v1.0/downside.apk) and, with a PICO emulator running:

```
pico-cli emulator config set background bedroom_day
pico-cli app install downside.apk --replace
pico-cli app launch com.downside.game
```

Press Allow when it asks to see your room: the room is the level. Look at the small light and pinch. In the emulator, point at it and click. After three puzzles fifty marbles pour in. Then set the room to `livingroom_day` and open the game again: the puzzles are different, because the room is.

## How it plays

The lights go down. A glass marble is resting somewhere, and a small brass cup is stuck to a wall or the ceiling. Look at a surface and pinch. A thread of light runs to it, and that way becomes down.

Your first pinch also draws the room as a height map. Walls wear lines, one every twenty centimeters. Whatever is down wears rings, spreading from the spot you pinched. Turn it again and the lines let go, sweep across, and settle the new way like plucked strings. The marble falls across the room, and fine dust drifts the same way, so you can always see which way is down.

The cup is dark until the marble has gone through the ring, so you plan: this wall first, then that one. Get it into the cup before you run out of turns. Every third puzzle, fifty marbles pour in and you can turn the room over as often as you like.

![Fifty glowing marbles resting on a bedroom wall, their colours falling on the curtains and shelves](docs/img/light.jpg)

## Every puzzle is made from your room

There are no levels in the app. The game reads the room mesh, finds its big flat faces, and pushes a marble-sized ball along each possible fall to see where it would stop. It searches those falls for a place that takes exactly the wanted number of turns, and puts the cup there. So each puzzle has an answer before you see it.

`python3 game/prove.py` checks that. It lets the game play its own answers in two different emulator rooms, then solves the first puzzle with a real gaze and pinch. The recorded runs, including the ones that failed, are in [docs/PROOF.md](docs/PROOF.md).

## Does it work in a real home?

In 10 scanned homes the game was never tuned on, the obvious move, one pinch straight at the cup, won 68 of 88 puzzles under the first rule and 43 of 93 under the rule now. The first rule was only a cup, on the farthest surface the marble can reach. Now there is a ring to go through first, and a wanted number of turns.

What that number really counts: every puzzle the obvious move still wins takes one turn. Of the 50 that need two turns or more, it wins none, because one pinch cannot go through a ring and then into a cup. So with only a cup, 20 of 88 puzzles needed more than the obvious pinch, and now 50 of 93 do. The one-turn puzzles are the first of every set, on purpose, and the three homes that allow nothing longer.

The homes are real. They come from [ARKitScenes](https://github.com/apple/ARKitScenes) (Baruch and others, 2021), a research set for non-commercial use, scanned with an iPad. They are used for testing only, and none is in the app or this repo. A debug hook loads each one in place of the emulator's room. They were picked by their order in the set's list, before the game was run in them. Of the ten, 2 gave nothing to play, 3 gave only one-turn puzzles and 5 gave longer ones. The game played 48 of its own answers there and all 48 went in the cup, at most 11 cm off plan.

The same ten homes have been played before, by earlier versions of the game. The starts are random, so the numbers move from run to run: the first rule gave 57 of 86 in the run before this one and 68 of 88 now, and it had not changed. That run put 45 of 47 in the cup.

One room can still repeat itself. In these homes 9 of 20 longer puzzles had the same walls in the same order as the one before, and two homes had only one such answer to give.

It did not start that way. In the first ten homes, half gave nothing: the game took the direction of a wall from a single ray, and on a rough scan one triangle can lean ten degrees. Those homes, and ten more after them, were used to fix it, so they are not in the numbers.

`python3 game/measure.py` makes these numbers and writes [docs/numbers.json](docs/numbers.json). The obvious move was worked out with the game's own fall search, not played by people.

## Where PICO's SDK does the work

| What | Where |
|---|---|
| Room mesh, live, with collision | [Room.kt](game/app/src/main/java/com/downside/game/Room.kt) `MeshTrackingManager` |
| Planning falls against the real room | [Room.kt](game/app/src/main/java/com/downside/game/Room.kt) `rayCast`, `convexCast`. [Puzzle.kt](game/app/src/main/java/com/downside/game/Puzzle.kt) plans with them |
| Turning gravity while the game runs | [Gravity.kt](game/app/src/main/java/com/downside/game/Gravity.kt) `PhysicsWorldComponent` |
| Gaze and pinch on the room itself | [Stage.kt](game/app/src/main/java/com/downside/game/Stage.kt) `detectSpatialTapGesture` |
| The height lines, glass and light | [materials.py](game/tools/materials.py) writes the shader graphs, packed by PICO Spatial Editor |
| Sound from the place that made it | [Sound.kt](game/app/src/main/java/com/downside/game/Sound.kt) `ObjectAudioComponent` |

Every sound is made by [sounds.py](game/tools/sounds.py) from sine waves and noise. Nothing is recorded or borrowed.

## Limits

- It has only been run in the PICO emulator, not on a headset.
- A small light marks the spot to pinch for each turn, so the game shows its own answer as you go.
- In a cramped room, or one that is only half scanned, it may find only one-turn puzzles or none, and then asks you to face more of the room.
- When a room gives no fair place for a ring, a puzzle can come with only a cup. `game/prove.py` allows one of these per room and prints it.
- The room reader in `Room.kt` started from PICO's SpatialMesh sample (Apache 2.0). The notice is in the file.

## Licence

Apache 2.0, see [LICENSE](LICENSE).
