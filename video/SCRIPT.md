# Script

Read it straight through in one recording. Leave about a second between lines.
Mess up? Pause, then say that whole line again. The last good one gets used.
Change the words if they do not sound like you.

## The problem

This is a flat window, hanging in a living room.

Now it's in a bedroom.

And now it's in a museum. The window didn't even notice.

But your room is the one thing a headset has that a phone doesn't.

## The game

So I made the room the game.

Look at the ceiling, and pinch.

Now the ceiling is the floor.

## The ring

Next one, the cup is dark, and the ring lights it.

So the order matters. Ceiling first, and then the wall.

## How it works

Change the room now, and you get a different puzzle.

Here's how. The headset scans the room into a mesh. I cast 168 rays from your head, and group the hits by surface normal. Every big flat surface becomes a way to fall.

Then it searches. From every landing, it sweeps a ball the size of the marble through the mesh. Red falls clip something, or have no flat spot to stop on. A breadth-first search keeps a path that takes exactly two turns.

When you pinch, I change the gravity vector of the physics world. The marble uses continuous collision detection, so it doesn't slip through a wall between frames.

The lines are a shader graph. Every pixel of your wall works out its height above the new floor, and draws a line every twenty centimeters.

## Fifty marbles

Solve the third one, and you get fifty marbles.

There's no goal here. Just tip the room over.

## How the agent built it

I had an AI agent build this in a closed loop. It writes the code, then plays the game through PICO's command line.

It looks, pinches, reads the logs, and measures how far each marble lands from where the game predicted.

Then a test run failed, so it retraced its steps. It replayed the game until the bug came back, logged the marble's path, and saw it get thrown almost two meters off course.

The pull into the cup is a critically damped spring. At triple speed the damping was scaled wrong, so any frame over thirty milliseconds could throw the marble. The agent fixed the scaling, capped the force, and tested it again at sixteen frames a second.

## Where I got stuck

But it can't tell when something's confusing.

I played it, and missed that the ring came first. The cup was already glowing.

So now the cup stays dark, and if you skip the ring, it tells you why.

## End

Downside. Your room is the game.
