# Script

Read it straight through in one recording. Leave about a second between lines.
Mess up? Pause, then say that whole line again. The last good one gets used.
Change the words if they do not sound like you.

## The problem

This is a flat window, hanging in a living room.

Now it's a bedroom.

Now it's a museum. The window didn't even notice.

That's how a lot of headset apps treat your room. It's just wallpaper.

But your room is the one thing a headset has that a phone doesn't.

## The game

So I made the room the game.

Look at the ceiling, and pinch.

Now the ceiling is the floor.

## The ring

Next one, the cup is dark. The ring lights it.

So the order matters. Ceiling first, then the wall.

## A new room

Change the room now, and you get a different puzzle.

The game tests where the marble would land off each wall it scanned. Red ones miss, so they're out. And it keeps one path it knows works.

## Fifty marbles

Solve three, and you get fifty marbles.

No goal here. Just tip the room over.

## How I built it

I built this with Claude Code and PICO's command line tool. It writes the code, opens the emulator, plays the game, and checks where the marble lands.

When we made the marble bigger, the rings disappeared from the bedroom. It noticed, wrote a test for it, failed its own test, and then fixed it.

## Where I got stuck

But it can't tell when something's confusing. I played it, and missed that the ring came first. The cup was already glowing.

So now the cup stays dark, and if you skip the ring, it tells you why.

## End

Downside. Your room is the game.
