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

_None reported yet._

## Known limits (not bugs yet, planned)

- Water spreads like vanilla on the top of a planet only; spreading on other sides needs rework.
- Some vanilla things still follow world up on a planet's side: slime and bed bounces,
  ladders, vines, scaffolding, bubble columns, honey.
- With a mod that replaces world drawing (Sodium...), hidden faces next to a turned block
  can show a small gap or extra face: each renderer has its own hidden-face check.
- A new nether portal is built on the top of the highest planet in its column, which can be a
  different planet from the one you'd expect.

## Other mods

Tested together with Gravity Isles 0.7.7 on NeoForge 26.3.0.115:

| Mod | Result |
| --- | --- |
| Sodium 0.9.4 | Works from 0.7.7 (turning moved where every renderer sees it). Hidden faces next to turned blocks can show small gaps (see Known limits) |
| Lithium 0.26.2 | Works: gravity, mobs, items and water behave the same |
| Farmer's Delight (NeoForged) 1.3.4 | Loads fine; crops on planet sides not checked in game yet |
| JEI 31.0.0.11 | Fails to load on NeoForge 26.3.0.115 and .119 by itself (a JEI vs NeoForge clash, not Gravity Isles); try a newer JEI |


| Bug | Fixed in |
| --- | --- |
| Torch flames (and other block particles) out of place on a planet's side | 0.7.7 |
| With another renderer (Sodium...), blocks and water on a planet's side faced world up | 0.7.7 |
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
