# Changelog

From 0.7.1 the mod is called **Gravity Isles** and comes as one jar,
`gravity_isles-<version>.jar`, which holds every part (Core, Planet Gravity, Galaxy
Generation). Install that one jar on both the server and the client. Before 0.7.1 the parts
came as three separate jars of the same version.

## 0.11.4

### Faster
- **New worlds load faster.** Creating a singleplayer world took about 45% longer than
  vanilla, almost all of it building planet chunks. Planets now come out exactly the same,
  block for block, with much less work:
  - the noise that shapes hills and caves reuses its values between neighbouring blocks
    instead of working them out again for every block;
  - the biome's ground rules work out each column's values once instead of once per block;
  - grass, starblooms and glow lichen first roll their (rare) chance, and only then check
    the ground around them;
  - blocks go straight into the chunk, and its height map is worked out once at the end.

  Measured on the same new world (Minecraft 26.3, 4-core machine; Minecraft 1.21.1 gets the same changes): the chunks around spawn
  that you wait for went from about 7.5 to 4.7 seconds, and getting into a new singleplayer
  world from about 15.8 to 11.9 seconds (vanilla: 11).

## 0.11.3

### Fixed
- **Mobs (and other players) sometimes walked backward or sideways** on a planet's side or
  underside. Each mob's "which way is up" turn is worked out separately by the server and by
  each player's game, and a mob that crossed two edges (top, then a side, then the underside),
  went round a corner, or turned over in a different way on each could end up turned 180 or
  90 degrees differently on the two. The server picks where the mob walks in its turn and your
  game draws it in its own, so it was drawn facing the wrong way. Now every turn settles to one
  standard turn per side once it finishes, the same everywhere, and the mob keeps its facing.
- **Animals stuck inside the ground** on a planet's underside or side. Animals made with a new
  chunk joined the world one tick before that chunk's planets got their gravity (and a
  player's game can see a mob before it hears of its planet). They then stood upright, and to
  stand on the underside they had to turn over through another side, where their body had no
  room, so they stayed upright inside the ground. A mob that appeared before its planet was
  known is now stood on its side as soon as the planet is.
## 0.11.2

### Fixed
- **Blocks and liquids on a planet's side with another renderer.** With a mod that replaces
  how the world is drawn (Sodium, for example), blocks on a planet's side or underside
  (stairs, torches, doors, plants...) stood world-up, and water and lava there had their
  surface facing world up. The turn used to happen inside vanilla's own drawing code, which
  such mods skip. It now lives where every renderer looks:
  - blocks: the turn is part of each block model, handed out to whatever asks for the model
    at a position;
  - plants: the small random nudge of flowers, grass and bamboo is turned by the block itself;
  - water and lava (and modded liquids): drawn turned through NeoForge's custom liquid
    drawing hook, which every renderer calls.
  Nothing in Gravity Isles names another mod, and nothing changes without one.
- **Torch flames on a planet's side or underside** floated next to the torch instead of
  sitting on its tip. A block makes its own particles as if it stood upright, but a block
  facing its planet is drawn turned around its center. Now every particle a turned block
  makes by itself is placed turned the same way: torches of all kinds, candles, campfire
  smoke, furnace flames, brewing stands, levers, redstone dust, spore blossoms, fire and
  more, vanilla and modded.
- **Dark squares on grass next to a step** on a planet's side with Sodium (26.x): with smooth
  lighting, turned faces were shaded with their neighbors' corners. Turned faces now keep
  their corners in vanilla's order, as the 1.21.1 jar already did since 0.11.1.

### Known limit
- The check that skips hidden faces between neighboring blocks is done separately by each
  renderer, and there is no shared hook for it. With vanilla drawing, turned blocks are
  handled; with a replacement renderer, a small gap or an extra face can show where a turned
  block touches another block.

## 0.11.1

### Added
- **Minecraft 1.21.1**: Gravity Isles now also comes for Minecraft 1.21.1 (NeoForge 21.1.268 or
  newer), as `gravity_isles-0.11.1-mc1.21.1.jar`, with the same features as the 26.x jars.
  (1.21.1 only)
- Differences you may notice on 1.21.1: the space sky is drawn by the mod instead of by the
  dimension's settings, and in the overworld galaxy a bed shows our "can't sleep in space"
  message while still setting your respawn point. It works the same as on 26.x. (1.21.1 only)

### Fixed
- **No more hop when walking off a block** on a planet's side or underside. There, stepping
  off a block can move you up in the world, and the server took that for a jump and sent you
  a jump of its own. It now judges jumps along your own up.
- **Dark patches on grass on a planet's sides** (1.21.1 only): with smooth lighting, some cells
  next to a step were shaded with the wrong corners, so they looked like dark squares. Turned
  faces now get their corner shading in the right order. (1.21.1 only)

## 0.11.0

### Added
- **Minecraft 26.2**: Gravity Isles now also comes for Minecraft 26.2 (NeoForge 26.2.0.95 or
  newer), as `gravity_isles-0.11.0-mc26.2.jar`, with the same features as the 26.3 jar. Use
  the jar that matches your Minecraft version, on both the server and the client.
- **Minecraft 26.1**: also for Minecraft 26.1.2 (NeoForge 26.1.2.130 or newer), as
  `gravity_isles-0.11.0-mc26.1.2.jar`, with the same features as the 26.3 jar. (26.1 and 26.1.1
  are not supported: NeoForge has almost no builds for them.)
- **Minecraft 26.4**: also for Minecraft 26.4 (NeoForge 26.4.0.31-beta or newer), as
  `gravity_isles-0.11.0-mc26.4.jar`, with the same features as the 26.3 jar. NeoForge for 26.4
  is still a beta, so this jar is a beta too.

## 0.10.1

### Changed
- **Creative flight follows the planet's down**: inside a planet's range, and in its caves,
  flying uses the same down as walking there (it follows the planet and stays put
  underground), and your view stays still like when walking. No planet pulls you while
  flying. Free flight, where your body follows your view and you can loop, is now only out in
  open space, outside every range.

## 0.10.0

### Changed
- **Lava lakes come from the biomes now**: planets run their biome's lakes step, so vanilla's
  lava lakes (and any lakes other mods add to a biome) appear, mostly underground inside the
  bigger planets, as in vanilla. Small planets rarely have room for one.

### Removed
- **Our own ponds and lava lakes** on top of land planets. Water comes from the biomes' lakes
  and seas, lava from the biomes' lava lakes. Planets already generated keep theirs.
- `/galaxy find lava` only finds lava sea planets (Nether) now.

## 0.9.4

### Fixed
- **Dry holes in lakes** ("ponds" with water walls): a planet's small pond was sometimes
  placed on ground that already lay under the planet's own lakes, and the space kept open
  above the pond cut a dry shaft through the lake water. Ponds now only go on dry ground.
  Planets already generated keep their holes; new ones don't get them.

## 0.9.3

### Fixed
- **Crash when bamboo (or another nudged plant) was first drawn** (StackOverflowError on a
  worker thread, from 0.9.1): working out whether the plant turns made its outline, which
  asked for its nudge, which worked out whether it turns again, forever.

## 0.9.2

### Added
- **Planet coordinates on the F3 screen**: a "Planet: X Y Z" line under the usual
  coordinates, measured from the center of the planet whose gravity range you're in
  (0 0 0 is the bedrock block at its center, or the middle of a donut). In open space, or
  inside more than one planet's range at once, it shows "Planet: x x x".

### Fixed
- **A block's screen now works in the block's own frame** too, not just its tick: the flame
  on a Farmer's Delight cooking pot's screen lights up on every side of a planet. The screen
  of the block you right-clicked asks "above" and "below" along that block's own up.

## 0.9.1

Bug fixes from playing 0.9.0. Works on 0.9.0 worlds (no new world needed).

### Fixed
- **Bamboo and tall flowers on a planet's side** came apart: each block got its own random
  sideways nudge. Plants now pick their nudge in their own upright frame, so a stalk (or both
  halves of a tall flower) lines up again. Outlines match.
- **Breaking cracks** on a turned block (stairs, slabs, plants on a planet's side) pointed the
  wrong way: vanilla drew them on the upright model. They are turned like the block now.
- **Arrows and thrown items started beside the shooter** on a planet's side (a skeleton's
  arrows came out a body length away from it, and so did your own arrows, snowballs and
  pearls). They now start at the shooter's real eyes.
- **Critical hit stars** (and other bursts that follow a mob) appeared beside the mob on a
  planet's side; they now puff out around its real hitbox.
- **Blocks with a block entity look along planet down**: while a turned block's block entity
  ticks, "the block below/above" follows the block's own up. A Farmer's Delight cooking pot on
  a stove now heats up on every side of a planet, and other modded blocks that check under
  themselves work the same way.

## 0.9.0

Planets can only be real biomes now: every biome of the dimension, vanilla's or another
mod's, with that biome's own blocks, plants, ores and mobs. Our own planet types (verdant,
dune, frost, ember, crystal...) are gone; the planet shapes stay.

### Added
- **Every biome of a dimension can be a planet**: all biomes tagged `minecraft:is_overworld`
  (or `c:is_overworld`) in the overworld, `is_nether` in the Nether, `is_end` in the End. Biome
  mods (Biomes O' Plenty and others) get planets of their biomes without any patch. Ocean and
  river biomes become island sea planets, deep oceans deep water planets, the rest land.
  Underground and rare biomes (lush caves, deep dark, mushroom fields) are rarer.
- **Planet blocks come from the biome**, with the same rules vanilla uses to cover its
  terrain: grass over dirt in forests, sand over sandstone in deserts, terracotta stripes and
  red sand in badlands, snow on snowy peaks, sand or gravel on sea floors, nylium in
  crimson and warped forests, soul sand and soul soil in soul sand valleys, and deepslate deep
  inside. Biome mods that add their own rules get their blocks.
- **Ores come from the biome**, at vanilla depths: a planet's outside is like vanilla's
  surface and its middle like the bottom of the world, so coal and copper are near the
  outside, diamonds and redstone near the core. The granite, diorite, andesite, tuff and dirt
  blobs and amethyst geodes come too, and so do ores other mods add to a biome. Nether planets
  get quartz, nether gold and ancient debris from their biome.
- **Mobs come from the biome** (with what other mods add to it): cows and sheep on plains,
  wolves in taigas, parrots and ocelots in jungles, piglins in crimson forests...
- Snow and ice on cold planets (the biome's top layer step).
- `/galaxy find biome <name>` takes modded biomes as `mod:biome`.

### Changed
- Sectors favor a few biomes each (shown in `/galaxy info` and F3) instead of planet types.
- Obsidian hearts: mostly in rocky biomes (mountains, hills, badlands), sometimes elsewhere.
  Lava lakes on dry biomes (desert, savanna, badlands), ponds on the others. Blaze shrines on
  Nether planets, Void shrines on End planets. Lava sea planets are Nether biomes under lava.
- Chorus plants come from the End highlands biome (the End's arrival planet is one), on all
  sides.
- Our own grass, cornflowers and trees only grow inside hollow planets now.
- Sand and gravel over a cave turn to sandstone and stone, like vanilla, so nothing falls in.
- **Start a new world for 0.9.0**: planets are laid out differently, so old worlds would get
  cut planets where new chunks meet old ones.

### Removed
- Our own planet types and ore table (the ores now come from the biome).

## 0.8.0

Planets are vanilla biomes now, so they get vanilla's plants, and the plants other mods add.

### Added
- Every planet is a vanilla biome that fits its blocks: grassy planets are plains, forest,
  birch forest, flower forest, meadow, sunflower plains, **dark forest**, **jungle** (also
  sparse and bamboo jungle), **savanna**, **taiga**, old growth pine taiga, **cherry grove**,
  **swamp** or **pale garden**; dune planets are desert, canyon planets badlands, frost planets
  snowy plains, snowy taiga or grove, fungal planets mushroom fields, ocean planets warm,
  lukewarm or plain ocean or **river**, and so on. Nether planets are crimson forest, warped
  forest, soul sand valley or basalt deltas, End planets end midlands. The spawn planet is
  plains. F3 shows the biome, and grass and leaves take its colors.
- Each biome's plants grow on **all six sides** of its planets, as vanilla grows them on
  flat ground: flowers (poppies, dandelions, daisies, tulips...), grass and ferns, sugar cane,
  pumpkins, melons, sweet berries, cactus, dead bushes, bamboo, cocoa, vines, pink petals,
  seagrass and kelp, coral, and the biome's own trees (jungle trees, dark oaks, cherry trees,
  acacias, huge mushrooms...). Plants that other mods add to vanilla biomes come too, for
  example Farmer's Delight's wild crops (checked with Farmer's Delight NeoForged 1.3.4).
- `/galaxy find biome <biome>` teleports you to the nearest planet of that biome (for
  example `/galaxy find biome jungle`). `/galaxy info` shows the nearest planet's biome.

### Changed
- On grassy, fungal, ocean, crimson and warped planets the biome's plants and trees replace
  our own grass, cornflowers and trees outside (the inside of hollow planets keeps ours).
  Frost and mossy planets keep our own trees and plants, since their biome's don't grow on
  snow or open moss.
- Space keeps its black sky and dark fog around planets whose biome has a blue sky. Music,
  particles and water color come from the biome.
- No vanilla structures (villages, strongholds...) are placed, as before.

### Notes
- Only newly generated chunks get biomes and plants. Planets you already explored stay as
  they are; explore new ones (or start a new world) to see the change.
- Mob spawns still follow our own lists per kind of planet, not the biome.

## 0.7.6

### Changed
- Gravity Isles is now open source under the MIT license (see `LICENSE`): anyone may use,
  change and share the code, including in add-ons and modpacks, as long as the license
  notice is kept. The jars say MIT instead of All Rights Reserved. Nothing plays differently.

## 0.7.5

Third round of fixes from the multiplayer test.

### Fixed
- Digging out of a planet through a tunnel could still leave you tilted halfway between two
  sides, with your head in the tunnel wall (which hurt). Gravity used to start turning to the
  new side, find no room for your body, and stop halfway. Now the turn only starts when your
  body fits standing on the new side; until then body, view and gravity all stay on the old
  side.
- Loot from mobs on a planet's side fell through the planet and came out on the far side.
  Vanilla drops loot at the mob's feet, which on a side face is half inside the ground, and
  an item inside blocks moves through them. Loot now starts just above the mob's feet along
  its own up (all mobs).
- Items on a planet's side crept toward world up. Vanilla gives drops a small hop along world
  up and bounces them along world y when they touch the ground. Drops from broken blocks and
  mobs now hop along their own up, and items on any side slow down, rest and bounce along
  the planet's down. Checked on a test server: drops on a side face stay put.
- No more weather in space (overworld galaxy, Nether, End). There is no day cycle, but the
  weather cycle kept running: rain and storms dim sky light and hide the stars, so planets went
  darker and brighter every so often, like a day/night cycle. It also rained along world down.

## 0.7.4

### Changed
- Donut planets have no bedrock in their middle any more (it floated in the hole). Every
  other planet keeps its center bedrock.

## 0.7.3

Second round of fixes from the multiplayer test. Bedrock and chorus changes apply to
planets generated after updating (new chunks or a new world).

### Changed
- Every planet has a bedrock block at its exact center now, hollow ones and donuts too
  (donuts dropped again in 0.7.4).
- The spawn planet follows the same rules as any planet again, except two: it is a giant
  rounded-cube Verdant planet, and you land in a clear spot without trees. So it can have
  a pond or wet valleys like other Verdant planets.
- Item pickup is back to its normal reach (the wider reach from 0.7.2 is gone).
- Loot from mobs falls along the killer's down again, for all mobs. Once a drop leaves the
  ground it was meant for (falls off the side of a small planet), it follows the planet's
  gravity instead of falling forever into space.
- Chorus plants grow on every side of End planets, not only on top.

### Fixed
- Real cause of items you couldn't pick up: the server's copy of a player on a planet's side
  still fell along world down between moves, so the server often thought you weren't
  standing on the ground and missed items at your feet. The server now uses planet gravity
  for players too. This can also have caused other odd things on side faces (mostly
  anything that checks "is the player on the ground").
- Endermen on planet sides got angry when you looked at their feet: the game looked for
  their eyes along world up. It now uses their own up.

## 0.7.2

Bug fixes from the first multiplayer test of Gravity Isles. The pond and center changes
apply to planets generated after updating (new chunks or a new world).

### Changed
- The spawn planet has no pond and no water in its valleys any more.
- Every solid planet (ball, cube, rounded cube, plate) has a bedrock block at its exact
  center, so you know when you've dug to the middle.
- Sneaking into a one-block gap no longer drops you to crawling, so you can't slip into 1x1
  holes in walls (as in vanilla). You still get up from crawling as before.
- Picking up items on planets reaches 1 block in every direction (it was half a block along
  your up), so items at your feet are always in reach.

### Fixed
- Nether portals now remember which portal they lead to. A trip through a portal comes out
  at the portal it was joined to before, both ways, instead of building a new portal next to
  the planet. Before building a new one, it also looks for a portal already standing on the
  planet it would build on. Checked on a test server: an item sent to the Nether and back
  came out at the portal it left from (vanilla would have built a new one).
- Sneaking at the edge of a block no longer flickers: while you sneak on the ground,
  gravity stays on the side you stand on instead of swinging to the next side and back.
- Digging out of a planet could leave gravity pulling one way while your body stood
  another, stuck between two directions. When there's no room to turn yet, gravity now
  keeps pulling the way you stand.
- Loot from mobs killed by a player falls onto the ground the mob stood on. It used to fall
  along the killer's down, which threw it off small planets when the mob stood on another
  side (Endermen in the Nether seemed to drop nothing).
- The End's purple flashes no longer light some planet faces and not others: in a galaxy the
  flash still shows in the sky but doesn't change block light.

## 0.7.1

### Changed
- The mod is now called Gravity Isles and ships as a single jar, `gravity_isles-0.7.1.jar`.
  It carries Core, Planet Gravity and Galaxy Generation inside it, and NeoForge loads them
  from there. **Remove the old `galaxy_core`, `galaxy_gravity` and `galaxy_worldgen` jars**
  from your mods folders (server and client) before adding it.
- The parts show in the mods list as Gravity Isles Core, Gravity Isles Planet Gravity and
  Gravity Isles Galaxy Generation. Their internal ids are unchanged, so existing worlds,
  configs and data packs keep working.
- Nothing plays differently. Checked by starting a dedicated server with only the new jar: all
  four mods loaded, and the spawn planet and galaxy were generated as before.

## 0.7.0

The Nether and the End are back, as galaxies of their own. **Make a new world**: worlds made
before this version may keep their old Nether and End, and keep the Ember and Void planets
already generated in their overworld.

### Added
- The Nether is a galaxy: endless space full of planets, built the same way as the overworld
  (sectors, giant planets, hollow planets, gateways) but with its
  own kinds of planets:
  - Crimson planets: crimson nylium, huge crimson fungi, crimson roots and fungi. Piglins,
    hoglins and zombified piglins. The Nether's middle planet is always one.
  - Warped planets: warped nylium, huge warped fungi and roots. Endermen.
  - Soul planets: soul sand and soul soil around a heart of bone. Skeletons, ghasts, endermen.
  - Ember planets (moved from the overworld): blackstone and basalt with blaze shrines. Magma
    cubes, ghasts and now wither skeletons.
  - Lava planets (moved from the overworld): lava seas with basalt islands. Striders, magma
    cubes, zombified piglins.
  Nether planets only hold the Nether's ores (quartz, nether gold, glowstone, ancient debris
  deep inside). The Nether keeps its dark red fog, sounds, music and rules (water boils, beds
  explode, respawn anchors work).
- The End is a galaxy too, with Void planets (moved from the overworld: end stone, chorus, and
  purpur shrines with shulkers) and new chorus planets covered in chorus plants. Endermen live
  on both. There is no dragon.
- Nether portals work again, one block in the Nether for eight in the overworld. The portal at
  the other end is built on top of the nearest planet instead of in empty space.
- End gates: a ring of twelve end portal frames on a few overworld planets more than 1,000
  blocks from the spawn. Fill it with eyes of ender to open a portal to the End. A thrown eye
  of ender flies toward the nearest gate (within about 1,150 blocks).
- The End portal takes you to the top of the End's middle planet. A return portal sits five
  blocks away: jump in to go home to your bed or the world spawn (no end poem).
- Obsidian and lava in the overworld, so you can build your first nether portal: half of the
  big rocky and canyon planets have an obsidian heart (mine it with a diamond pickaxe), and
  some big dune planets have a small lava lake on top, a few blocks from where you land (pour
  water on it for obsidian, like in vanilla).
- `/galaxy find` works in all three dimensions and only finds planets of the one you're in.
  New kinds: `gate`, `crimson`, `warped`, `soul`, `chorus` and `obsidian`; `lava` also finds
  dune planets with a lava lake.

### Changed
- Ember, lava and Void planets no longer appear in the overworld.
- Ember planets have no crimson trees any more (crimson planets do).
- A thrown eye of ender in the overworld looks for End gates instead of strongholds.
- You now start on a giant green (Verdant) rounded cube planet, otherwise like any other
  Verdant planet. The Nether and End arrival planets stay normal size.
- Green (Verdant) planets are no longer completely dry: they are a bit hillier and water
  fills their valleys as lakes with sandy, clay-spotted beds (between a dry planet and an
  ocean planet; about a third of the spawn planet's top is water). Half of the big ones also
  have a small pond on top.
- Blazes also spawn now and then on Ember planets in the Nether, not only from the spawner
  of a blaze shrine.
- Gravity bubbles have a new look, picked in Options, Video Settings, "Gravity Bubbles":
  Fancy (new, the default) is nearly clear with a soft glow along the bubble's outline and a
  slow shimmer; Fast is the old plain light blue shell. Also in the mod's own config.

### Fixed
- Crimson and warped nylium no longer turns back into netherrack on the sides and underside
  of Nether planets.
- The Nether's planets are lit evenly on every side by a dim, warm space light, like the
  overworld's planets. Before, only block light (portals, lava) lit them, so the top of the
  arrival planet looked brighter than its underside.
- Charged jumps work in the Nether (they need open space above you, which the Nether had no
  light for).
- Fire works on every side of a planet: lit with flint and steel or a fire charge, it stays on
  the ground under it, burns forever on netherrack, burns out on stone, and spreads and burns
  wood like fire on top (it spreads more toward the planet's "up").
- Nether portals can be lit on every side of a planet, and in any direction: standing up on a
  side face, lying flat, or upside down. Before, only frames standing upright in the world
  worked.
- Leaves of generated trees now fall apart after the trunk is cut, like in vanilla. Before,
  they stayed forever.
- Water no longer pours off planets into space. A planet's gravity used to switch on only when
  a player came within about 190 blocks, but its chunks could already be loaded (and its water
  flowing) from farther away, so the water fell "down" in world terms. Now a planet gets its
  gravity as soon as any of its chunks loads, and keeps it while any of them stays loaded.
  This also keeps plants and fire on far planets from breaking for the same reason.

### Removed
- Launch Blooms and Homeward Blooms, with their blocks and the /galaxy find bloom and
  /galaxy find homeward commands. They will come back later in an add-on mod.
- The message "This portal leads nowhere out here": portals lead somewhere again.

## 0.6.3

### Fixed
- Items lying on a planet's side or underside lie flat on the ground. Before, they were
  turned by the planet's round pull and leaned at an angle.
- Name tags above other players and mobs standing on a planet's side face you straight
  instead of leaning with them.
- The player shown in the inventory stands upright whatever planet face you are on.
- Particles (block breaking, dust falling from sand and gravel...) fall along the down of the
  block they are in, like water does. Sand and gravel only drop dust from their bottom face
  toward the planet's sky, not from every face that points world down.
- Jumping back and forth across the edge between two planet faces no longer hurts. Each
  gravity switch now forgives the first 3 blocks of falling. Checked with mobs hopping across
  an edge for 8 seconds: none took fall damage.

### Changed
- Verdant planets are now the most common kind. Mossy, ocean and water planets are rarer.

### Not reproduced
- Items that couldn't be picked up on one planet face: not reproduced by a test player on
  all 6 faces, or in game on 0.6.3. Report it again if it comes back.

## 0.6.2

### Fixed
- Open doors on a planet's side or underside can be walked through again. The collision box
  of a turned block was turned twice, so on side faces an open door lay flat against the
  ground and blocked the doorway, and stairs and slabs were solid in the wrong places, so you
  couldn't step onto them. Checked with a test player walking through doors and up stairs
  and slabs in all 4 directions on all 6 faces.
- Items you drop or throw on a planet's side or underside leave your hand and fly where you
  look. Before, they appeared 1.3 blocks along world up (inside the ground on a planet's
  underside) and flew off along world directions.

## 0.6.1

Friendlier to other mods. Nothing should play differently.

### Changed
- The gravity mod's code hooks into Minecraft in a gentler way. Before, 42 of its hooks
  replaced a piece of Minecraft's code outright, so another mod hooking the same spot made the
  game refuse to start, or one of the two mods silently lost. Now every one of them wraps that
  piece instead: several mods can wrap the same spot, and on a plain upright block or player
  the original code (with any other mod's changes) still runs as before.

## 0.6.0

Vanilla blocks work on every side of a planet.

### Added
- Blocks you place while standing on a planet's side or underside are placed as if that side
  were the top: stairs, slabs, fences, walls, panes, doors, trapdoors, beds, signs, chests,
  carpets, pressure plates, buttons, plants, flowers, saplings, scaffolding and so on. They
  are drawn, shaped and held up turned, connect to their neighbors on that side, and pop off
  when what holds them goes. This applies automatically to every block that has an "up" of
  its own but can't already face all six ways; plain cubes (stone, planks) and blocks that
  already face any way (logs, pistons, observers) are placed as before. Blocks placed before
  this version keep their old placement.
- Tall blocks build their other half along the side: doors, beds, tall flowers and tall grass.
- Cactus, sugar cane and bamboo planted on a side grow along it.
- Chests, signs, beds, banners and other blocks with their own renderer are drawn turned.
- Data pack tags for other mods: `galaxy_gravity:turns_on_planets` (always turn) and
  `galaxy_gravity:stays_upright` (never turn).

### Known limits
- Powered, detector and activator rails and pointed dripstone can't be placed on a planet's
  side yet, and hanging signs may hang oddly there. Minecarts don't ride on side rails.
- A note block's sound still comes from the block under it in the world, not on its side.
- Redstone between turned blocks and wires is only partly turned.

## 0.5.2

### Added
- Saplings can be planted on every side of a planet, and grow their tree along that side
  (the same tree shapes as the planets' own trees, in the sapling's wood).
- Torches, ladders, lanterns, buttons and levers placed while standing on a planet's side are
  placed as you see them: a torch on the ground stands up from the ground, one on a wall
  sticks out of the wall. They pop off when the block holding them goes, like upright ones.
  Blocks you placed before this version keep their old (world-up) placement.

### Fixed
- The full charged jump did nothing on planet sides when looking slightly down: crouching's
  "don't walk off the edge" check looked for ground along world down and held the launch
  back. It now checks along your own down, and never holds back a charged jump.

### Changed
- Charged jumps only charge at a planet's surface, under open space: not in mines, caves or
  inside hollow planets.

## 0.5.1

Fixes from the first mob test. Install all three jars on the server and on your game.

### Fixed
- Endless fall underground: when your down switched near another face of the planet while
  you were inside it, your game and the server could disagree about your down, and the server
  kept sending you back in the air. The server now resends your gravity to your game when it
  has to send you back several times in a row. Also, underground you now only switch to a
  new down when there is open space over your head on that side.
- Magma cubes and slimes jump along their own up on planet sides and inside hollow planets,
  instead of hopping toward the world's sky.
- Skeletons (and other mobs) on planet sides and in caves turn their head toward their target
  in their own frame, so they aim at you; their arrows are aimed along their own up. Their
  side-steps while shooting now work on every face.
- Loot from a mob a player kills falls toward the killer's down, like mined blocks.

### Changed
- Ember and lava planets (with magma cubes and zombified piglins) are much rarer and never
  the main kind of planet in a sector.
- New planets get starting herds of animals about three times as often, so farm animals,
  foxes and rabbits are easier to find on the matching planets.

## 0.5.0

Mobs live on the planets now. **Make a new world**: the new lighting only applies to newly
generated planets.

### Added
- Light from space reaches every side of a planet, the sides and the underside as much as
  the top. Inside a planet it is dark: caves, tunnels you dig and the inside of hollow planets
  only get light that spreads in from an opening, fading by one each block like vanilla. Caves
  are now pitch black away from torches and glow lichen.
- Monsters spawn in dark places on every side of a planet, like in vanilla caves: zombies,
  skeletons, spiders, creepers, endermen and witches (only endermen on Void planets, none on
  mushroom planets). Space is always lit, so open ground stays safe.
- Ember and lava planets also get zombified piglins and magma cubes, which, like in the
  Nether, don't need darkness.
- Animals spawn on every side of a planet, chosen by the kind of planet, as in the matching
  vanilla biome: sheep, pigs, chickens, cows and horses on green planets; foxes, rabbits and
  wolves on snowy ones; rabbits on dune planets; goats on rocky ones; armadillos on canyon
  planets; mooshrooms on mushroom planets. New planets also start with a few herds.
- Bats in planet caves; squid, dolphins, cod, tropical fish and pufferfish in planet seas.
- `/galaxy light [pos]` shows the light at a block, whether space light reaches it directly,
  and which mobs that planet can spawn.

### Changed
- Glow lichen in caves is much rarer (it used to light most of a cave), so caves are dark
  enough for monsters.
- A small planet near a player no longer collects every monster or animal allowed around
  that player: spawning stops once 5 monsters (or 6 animals) are within 16 blocks.
- Cave sounds and the vanilla game music play again in the galaxy.

## 0.4.0

The overworld is now the galaxy. **Make a new world**: existing worlds keep their old terrain
and their galaxy dimension won't load any more.

### Changed
- The overworld is replaced by the galaxy: endless space full of planets, with the starry sky,
  2,048 blocks tall (-1024 to 1023). It goes on forever in every direction, like vanilla
  terrain, and is cut into sectors 1,152 blocks wide, each with its own common planet kinds,
  sizes and crowding.
- Players start on the spawn planet, a green planet with trees at the middle of the world,
  and wake up there when they die without a bed.
- Beds set where you wake up (you still can't sleep in space).
- Homeward Blooms throw you back to the spawn planet.
- Void planets appear more than 1,500 blocks from the spawn.
- The top middle of every planet is kept free of trees, so landing there is safe.
- Planets far from every player lose their gravity until someone comes back, so the server
  doesn't keep the gravity of every planet ever visited.
- `/galaxy go` takes you back to the spawn planet; `/galaxy info` shows your sector.
- The overworld counts as space for the Gravity mod: no sun or moon, even lighting on every
  face of a planet, and water no longer freezes.
- New worlds turn off pillager patrols and wandering traders (`spawn_patrols`,
  `spawn_wandering_traders`), which would only appear on top of whatever planet is above you.

### Fixed
- Falls on a planet's underside, and in caves below a planet's middle, now hurt. On a server,
  vanilla forgot a player's fall whenever they moved up in the world, which is what falling
  toward the planet does there.

### Removed
- The Galaxy Ship / Galaxy Station mod (`galaxy_ship`): the station, its dimension, player
  stations, crews, the trader and space rocks. Remove its jar from your mods folder.
- The separate galaxy dimension (`galaxy_worldgen:galaxy`).
- Galaxy timers: galaxies no longer collapse, and `/galaxy timer` and `/galaxy next` are gone.
  `/galaxy leave` is gone too.

## 0.3.0

### Added
- `/galaxy debug ground` (operators): shows what the server thinks of the ground under you
  (standing or not, which way you're turned, the block whose effects apply to you, what
  your game last said and how often the server sent you back).
- Giant planets: balls (radius 40 to 110) and rounded cubes (half size 40 to 90), each
  filling a 288-block space of its own, about a dozen per galaxy. `/galaxy find giant` takes
  you to the nearest one.
- Blocks that face their planet can be turned when placed, like logs: the side you click
  decides, so grass, crops or a furnace placed on a wall stand out of the wall. Blocks nobody
  turned keep facing the planet. Turns are saved with the chunk and sent to every player;
  a block moved by a piston faces its planet again.
- Farming on every face of a planet: a hoe tills grass and dirt on a planet's side or
  underside, and wheat, carrots, potatoes, beetroot and torchflowers planted there grow out
  of the planet, with the usual drops.

### Changed
- Items from a block you break fall along your own down (in a mine, the down you kept when
  you went in), not the planet's down at that block. Other drops keep the planet's down.
- Grass, mycelium, podzol, farmland, crops, short grass, ferns and small flowers are plain
  vanilla blocks turned to face the planet they are on (drawn, selected and behaving along the
  planet's up). Other mods can add blocks to the `galaxy_gravity:faces_planet` block tag.
- Grass and mycelium spread and die along the planet's up, so whole planets stay green.
- Sheep eat grass and regrow their wool on every face of a planet.
- Dune, rocky and canyon planets are covered in sand, gravel and red sand on every face, not
  only on top.
- Dropped items and experience orbs fall straight along the planet's down at their block
  (the same down blocks, water and players use), instead of slanting toward the planet's
  middle.
- Sand, gravel and other falling blocks fall straight along the down of the block they are
  in, the same down water uses.
- Crafting tables, furnaces, blast furnaces, smokers, smithing, fletching and cartography
  tables, looms, stonecutters, composters, pumpkins, jack o'lanterns and melons stand on the
  planet and face the player who placed them.
- Walking up a full block without jumping on a planet now only happens with Auto-Jump on,
  like vanilla. With it off you step up half blocks only.
- The gravity range of balls, cubes and rounded cubes follows the planet's shape: it reaches
  the same distance past the ground everywhere, so the corners of big rounded cubes are no
  longer outside it. The range bubble (`/galaxy planet ranges show`) shows that shape.
- On round planets, water and lava only spread sideways when that isn't uphill from the
  planet's point of view.

### Removed
- Planet Turf, Fungal Turf, Planet Grass and Starbloom (replaced by turned vanilla grass,
  mycelium, short grass and cornflowers). Planets already generated keep air where they were.

### Fixed
- Lava, fire and magma damage on a planet's side or underside no longer flings you off the
  planet. Being hurt makes the server send you its idea of your speed, which for players
  on a planet was out of date; it now uses the speed your game last reported.
- On a server, travelling fast between planets could stop you dead: the server's
  "moved too quickly" check (about 10 blocks a tick) sent you back. It's skipped in
  dimensions with planets, as in single player.
- Players on a planet's side or underside now get block effects like magma burns even when
  their game reports them as in the air: the server checks the ground along their down.
- Far out in a big planet's range (about 17 blocks or more above its ground, so mostly on
  giant planets) gravity could lose its direction and turn you to a random side, often
  away from the planet, so you couldn't reach it. Down now always points at the planet.
- Sand placed on the edge between two faces of a planet no longer keeps appearing and
  disappearing.
- Footstep sounds and the effects of the block you stand on (magma burns, soul sand slows,
  and other mods' blocks) now work on every face of a planet, not only on top.
- Mobs that spawn or load on a planet's side start standing on that side, instead of
  starting upright half inside the ground and getting stuck.
- Falling onto a planet's side or underside now hurts like falling onto its top. Coming down
  from space or from a charged jump never hurts: the fall only counts once you have touched
  ground.
- During a charged jump, the planet you fly toward takes over as soon as it is the closer
  one, instead of the planet you left holding on to you where their ranges overlap.
- Jumping in a tunnel on a planet's side no longer hurts as if your head were in the wall.
- Fire and lava damage no longer shoves you in a random direction (it could knock you off
  the planet).
- Water planets no longer overflow: their round sea kept making new water blocks on each
  step of its surface, grew outward until it left the planet's range and then fell in every
  direction.

### Known issues
- Crops in the galaxy need a torch or glowstone nearby to grow (there is no sun).
- Saplings, sugar cane, bamboo, cactus, pumpkins, melons and mushrooms still grow toward the
  world's up.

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
