# Bugs

Bugs found while playing Gravity Isles. Newest first. When a bug is fixed, move it to
**Fixed** with the version that fixed it (details go in [CHANGELOG.md](CHANGELOG.md)).

Players and testers can't edit this file: only people with write access to the repository
can. Anyone with a GitHub account can report a bug as an
[issue](https://github.com/ChocoDanette/Galaxy/issues/new), and it gets copied here.

When you report a bug, say:
- the Gravity Isles version (the jar name, for example `gravity_isles-0.7.5.jar`),
- single player or server, and which dimension (overworld, Nether, End),
- what you did, what happened, and what you expected,
- the planet's side if it matters (top, bottom, a side), and coordinates (F3) if you can,
- a screenshot or the log (`logs/latest.log`) if you have one.

## Open

- None reported right now.

## Known limits (not bugs yet, planned)

- Water spreads like vanilla on the top of a planet only; spreading on other sides needs rework.
- Some vanilla things still follow world up on a planet's side: slime and bed bounces,
  ladders, vines, scaffolding, bubble columns, honey.
- Blaze and ghast fireballs, and a few other mob attacks that place their shot themselves,
  still start at world-up heights on a planet's side (arrows and thrown items are fixed).
- Modded blocks that look at a neighbor with `relative(Direction.DOWN)` instead of `below()`
  still look along world down on a planet's side.
- With a mod that replaces world drawing (Sodium...), hidden faces next to a turned block
  can show a small gap or extra face: each renderer has its own hidden-face check.
- A new nether portal is built on the top of the highest planet in its column, which can be a
  different planet from the one you'd expect.

## Other mods

First tested together with Gravity Isles 0.7.7 on NeoForge 26.3.0.115:

| Mod | Result |
| --- | --- |
| Sodium 0.9.4 | From 0.11.2 turned blocks and liquids are drawn where every renderer sees them. Hidden faces next to turned blocks can show small gaps (see Known limits) |
| Lithium 0.26.2 | Works: gravity, mobs, items and water behave the same |
| Farmer's Delight (NeoForged) 1.3.4 | Loads fine; crops on planet sides not checked in game yet |
| JEI 31.0.0.11 | Fails to load on NeoForge 26.3.0.115 and .119 by itself (a JEI vs NeoForge clash, not Gravity Isles); try a newer JEI |

## Fixed

| Bug | Fixed in |
| --- | --- |
| Mobs (and other players) sometimes walked backward or sideways on a planet's side or underside | 0.11.3 |
| Animals stuck inside the ground on a planet's underside or side | 0.11.3 |
| Torch flames (and other block particles) out of place on a planet's side | 0.11.2 |
| With another renderer (Sodium...), blocks and water on a planet's side faced world up | 0.11.2 |
| Small hop when walking off a block on a planet's side or underside | 0.11.1 (1.21.1: 0.10.2) |
| Dark patches on grass on a planet's sides (1.21.1 only, smooth lighting) | 0.11.1 |
| Dry holes with water walls in planet lakes | 0.9.4 |
| Single-player crash (StackOverflowError) when bamboo was first drawn | 0.9.3 |
| Cooking pot screen showed no flame on a planet's side (pot did heat) | 0.9.2 |
| Bamboo and tall flowers came apart on a planet's side | 0.9.1 |
| Breaking cracks pointed the wrong way on turned blocks (stairs) | 0.9.1 |
| Skeleton arrows and crit stars came from beside the mob on a planet's side | 0.9.1 |
| Farmer's Delight cooking pot not heated by a stove on a planet's side | 0.9.1 |
| No vanilla flowers, sugar cane or other mods' plants (Farmer's Delight wild crops) on planets | 0.8.0 |
| Gravity stuck halfway between two sides when digging out of a planet | 0.7.5 |
| Mob loot fell through the planet to the far side | 0.7.5 |
| Dropped items crept toward world up on a planet's side | 0.7.5 |
| Planets got darker and brighter (weather in space) | 0.7.5 |
| Items couldn't be picked up on some sides / by some players | 0.7.3 |
| Endermen on a side got angry when you looked at their feet | 0.7.3 |
| Chorus only grew on top of End planets | 0.7.3 |
| Nether portals built new portals instead of linking | 0.7.2 |
| Flicker when sneaking on a block edge | 0.7.2 |
| Could slip into 1x1 holes in walls while sneaking | 0.7.2 |
| Strange light on some faces in the End | 0.7.2 |
