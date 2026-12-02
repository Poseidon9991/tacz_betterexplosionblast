# TaCZ Better Explosion

Explosions in Timeless and Classics Zero deserve better. This addon rewrites how they look, sound, feel and fly.

## What you get

**Explosions that feel like explosions.** A grenade going off next to you flashes the screen, shakes the camera, and rings your ears while the world around you goes quiet for a couple of seconds. You feel it.

**Sound that travels.** Close blasts crack hard and loud. Far away ones reach you as a deep rolling rumble, delayed by distance like real thunder. Blow something up inside a bunker or a cave and it echoes. Blow something up underwater and it sounds like it.

**Walls actually protect you.** Ducking behind cover in a firefight finally works the way it should. A wall between you and the blast soaks most of the damage, and shrapnel whizzing past your head tells you just how close you came.

**Every weapon feels different.** A 40mm grenade pops sharp and fast, spraying fragments. An RPG warhead hits with a heavy fireball and thick dark smoke. Mortar shells throw huge debris fountains that rain dirt back down afterward. Falling debris patters around you after big blasts.

**Rockets that fly like rockets.** The RPG-7 finally worth using. It leaves the tube slow, ignites its motor with a burst of smoke, accelerates hard downrange trailing a proper smoke column, and you hear it whoosh past with real Doppler shift. No more rockets vanishing into thin air after 80 blocks or dying mid-flight. They go the distance, over 800 blocks, and you can watch them the whole way.

**Big fights stay visible.** Explosions used to disappear past 64 blocks. Now you see distant detonations flash and bloom on the horizon up to 512 blocks out. Watch a mortar barrage land across the valley.

**Underwater explosions.** Bubbles, silt, froth plumes and muffled deep detonations instead of the vanilla puff.

## The details

- Blast effects change shape depending on what the round hits: floor, wall, ceiling or mid-air. Smoke mushrooms off the ground, jets out of walls, presses flat against ceilings.
- Dust takes its color from whatever was blown up. Sand explosions look sandy, stone explosions look grey.
- Smoke billows and dissipates over time instead of popping out of existence.
- Everything scales with the size of the blast, from small grenades to huge heavy shells.

## Performance friendly

The mod budgets its particles automatically. Far explosions cost almost nothing, and quality drops itself if your frame rate dips. Low-end machine? Set `quality = "MEDIUM"` in the config file and you're done.

## Requirements

- Minecraft 1.20.1
- Forge 47.4.0 or newer
- TaCZ 1.1.7 or newer
- Needed on both server and client

Works with TaCZ gunpacks out of the box. Compatible with TaCZ Tweaks and TACZ Attributes. No other dependencies.

## Options for players

Don't like the ear ringing? Turn it off. Flash or shake too much? Turn them off or tone them down. Sounds too loud? One slider controls everything. All in `config/tacz_betterexplosion-client.toml`, no restart needed.

## Vanilla stays untouched

This mod only changes explosions fired from TaCZ guns. TNT, creepers, beds in the Nether: exactly as they always were. Block breaking, item drops and fire spread still follow TaCZ's own rules.

All sounds and textures are original, procedurally generated for this mod. MIT licensed.
