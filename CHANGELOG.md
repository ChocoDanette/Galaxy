# Changelog

All four mods (Core, Gravity, Galaxy Generation, Ship) share one version number and are
released together. Install all jars of the same version on both the server and the client.

## 0.3.0

### Added
- Farming on every face of a planet: a hoe tills any open side of grass or dirt, and wheat,
  carrots, potatoes and beetroot planted there grow out of that side with the usual drops.
- Planet grass block: grass whose top faces any side. New planets use it on their sides and
  underside, so they look grassy all around.

### Changed
- Sheep eat grass and regrow their wool on every face of a planet.

### Known issues
- Crops in the galaxy need a torch or glowstone nearby to grow (there is no sun).
- Saplings, sugar cane, bamboo, cactus, pumpkins and melons still grow toward the world's up.

## 0.2.0

### Added
- Water and lava follow planet gravity: they fall toward the planet, spread across every face
  and pour over cube edges onto the next face.
- Ocean planets (islands in a shallow sea), lava planets and deep water planets you can swim
  through. Find them with `/galaxy find ocean`, `/galaxy find lava` and `/galaxy find water`.
- Swimming, rising, diving, breath and the underwater view work on every face of a planet.

### Changed
- Gravity is much weaker in water and lava, so you can float and swim.
- Hollow planets use the round or cube planet camera on their surface, and the faster camera
  turn only near their entrances.
- Knockback, Levitation and Slow Falling follow the planet's up instead of the world's.

### Fixed
- Buckets and items now aim where you look on every planet face, not only the top.
- Water no longer freezes in the galaxy.

### Known issues
- Water spreading on side and bottom faces still needs rework.
- Slime and bed bounce, ladders, vines, scaffolding, bubble columns and honey still use the
  world's up.

## 0.1.0

First release: own planet gravity (round, cube, rounded cube, hollow, plate and donut planets),
procedurally generated galaxies with themed planets, caves, ores and gateways, planet travel
jumps, the space station with Launch Bloom gateways, and player-owned stations.
