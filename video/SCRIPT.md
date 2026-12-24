# Script

Read it straight through in one recording. Leave about a second between lines.
Mess up? Pause, then say that whole line again. The last good one gets used.
Change the words if they do not sound like you.

## The problem

This is a flat window, hanging in a living room.

Now it's in a bedroom.

And now it's in a museum. The window didn't even notice.

That's how a lot of headset apps treat your room. It's just a wallpaper that's in the back.

But your room is the one thing a headset has that a phone doesn't.

## The game

So I made the room the game.

Look at the ceiling, and pinch.

Now the ceiling is the floor.

## The ring

Next one, the cup is dark, and the ring lights it.

So the order matters. Ceiling first, and then the wall.

## A new room

Change the room now, and you get a different puzzle.

The game tests where the marble would land off each wall it scanned. Red ones miss, so they're out. And it keeps one path it knows works.

## Fifty marbles

Solve the third one, and you get fifty marbles.

There's no goal here. Just tip the room over.

## How the agent built it

I had an AI agent build this in a closed loop. It writes the code, then plays the game through PICO's command line. It looks, pinches, reads the logs, and measures how far each marble lands from where the game predicted.

When the marble got bigger, the rings disappeared from one room. So the agent added a check, watched it fail, and fixed the puzzle search.

Then a test run failed, so it retraced its steps. It replayed the game until the bug came back, logged the marble's path, and saw it get thrown almost two meters off course.

The cause was the pull that eases the marble into the cup. It went unstable when a frame ran long. The agent fixed the math, then tested it again on even slower frames.

## Where I got stuck

But it can't tell when something's confusing.

I played it, and missed that the ring came first. The cup was already glowing.

So now the cup stays dark, and if you skip the ring, it tells you why.

## End

Downside. Your room is the game.
