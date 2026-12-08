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

- **Mobs (and other players) sometimes walk backward or sideways on a planet's side or
  bottom** (0.7.5, server, overworld; seen once by Lucas). Cause found: each mob's "which way
  is up" turn is worked out separately by the server and by each player's game, and the two
  can end up twisted differently around the mob's up. The server picks the mob's walking
  direction in its turn; your game draws the mob in its own turn. A mob that crossed two edges
  (for example top, then the east side, then the bottom) while you weren't near it is drawn
  180 degrees off (backward); round a corner it's 90 degrees off (sideways). Fix being decided.

## Known limits (not bugs yet, planned)

- Water spreads like vanilla on the top of a planet only; spreading on other sides needs rework.
- Some vanilla things still follow world up on a planet's side: slime and bed bounces,
  ladders, vines, scaffolding, bubble columns, honey.
- A new nether portal is built on the top of the highest planet in its column, which can be a
  different planet from the one you'd expect.

## Fixed

| Bug | Fixed in |
| --- | --- |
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
