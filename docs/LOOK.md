# How Downside looks and sounds

Status: a plan. Nothing here has run yet. Each item names the SDK feature it needs, and the spike or the first visual pass says yes or no.

## The one big image
The whole room is drawn in fine height lines, like a map of hills. The lines measure height above whatever is "down" right now.
Pinch a wall and the lines let go, sweep across the room from the spot you touched, and settle facing the new way. The wall now reads as ground.
This is the look and also the instructions: a player can always see which way is down without reading anything.
- Needs: a ShaderGraphMaterial on the room mesh, with the pinch point, the old and new down direction and a time value set from code.
- If the material cannot sit on the live room mesh: draw the sweep as an expanding ring of short markers placed with scene.rayCast.

## The marbles
Real glass marbles, the kind kept in a tin: clear glass, one twisted ribbon of colour inside. Cobalt, amber, oxblood, jade, milk white.
The hero marble is amber and a little larger (about 6 cm). It has a soft contact shadow and a short light trail while it falls.
- Needs: PhysicallyBasedMaterial (clearcoat, transmission if it runs fast enough), GroundingShadowComponent.
- If real transparency is slow or sorts badly with many marbles: opaque glass look with a baked ribbon and a bright rim.

## The goal
A small turned brass cup with warm light inside. The light brightens as each ring is collected, and spills out when the marble lands.

## Motion
- The flip: a held breath (about a third of a second, almost still), then the sweep and the fall together.
- Moon-slow falls, so the eye can follow. Nothing else in the room moves while the marble falls.
- The pour: marbles in all five colours come down as a stream and pile up on the wall. Start at 50 and raise it only while the frame rate holds.

## Sound
Glass on wood, glass on glass, a low roll that follows the marble around your head. Louder with harder hits. One deep note when down changes. No music under play.

## Text
Almost none. First launch teaches by doing: one marble, one lit wall, one hand pinching. Then rings left and flips left, small, beside the cup.

## Not this look
No neon grid, no purple and blue glow, no floating glass panels, no menu before the first marble falls.
