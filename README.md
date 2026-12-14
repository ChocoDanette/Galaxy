# Gravity Isles

Gravity Isles is a multiplayer survival and exploration modpack for **Minecraft 26.3 on NeoForge**. The overworld is replaced by an endless galaxy: space full of small planets with their own gravity, where players start on a planet and gather resources to survive.

## Repository layout

Every mod in the pack is its own Gradle project under `mods/`. They share one build setup in the root `build.gradle`.

| Folder | Mod id | What it does |
| --- | --- | --- |
| `mods/core` | `galaxy_core` | Shared code: ids, networking and save data used by the other mods |
| `mods/gravity` | `galaxy_gravity` | Planet gravity that pulls toward a planet's center |
| `mods/worldgen` | `galaxy_worldgen` | Galaxy Generation: turns the overworld into the galaxy and generates its planets |
| `mods/isles` | `gravity_isles` | The one jar players install: it carries the three mods above inside it (NeoForge "jar in jar") |

Planned next: Survival, Creatures.

## Requirements

- JDK 25 (Gradle downloads it automatically if missing)
- IntelliJ IDEA is recommended: open the repository folder and let Gradle sync

## Building

```
./gradlew build
```

The jar to install is `mods/isles/build/libs/gravity_isles-<version>.jar`: it holds every mod. Each part's own jar also lands in `mods/<mod>/build/libs/`. GitHub Actions builds on each push and pull request and uploads the Gravity Isles jar as a `mod-jars` artifact.

Run one mod in a dev client or server:

```
./gradlew :gravity:runClient
./gradlew :gravity:runServer
```

## Minecraft 1.21.1 edition

`versions/1.21.1` holds a copy of every mod ported to Minecraft 1.21.1 (NeoForge 21.1, Java 21),
with the same features as the 26.3 version it was copied from (0.10.2). It is its own Gradle
build: run `./gradlew build` inside that folder to get `gravity_isles-<version>-mc1.21.1.jar`.
A change to the mod only reaches 1.21.1 players if it is made in both places. See
[versions/1.21.1/README.md](versions/1.21.1/README.md).

## Testing in a CurseForge instance

1. In CurseForge, create a custom profile for Minecraft 26.3 with NeoForge 26.3.0.115 or newer.
2. Build, then copy `gravity_isles-<version>.jar` into the profile's `mods` folder.
3. To test multiplayer, run `./gradlew :<mod>:runServer` and join `localhost` from the instance, or put the same jars on a dedicated server.

## Trying planet gravity

Gravity has test commands until galaxy generation places planets by itself. In a world with cheats on:

```
/galaxy planet add ~ ~-20 ~ 15 45
```

This adds a planet centered 20 blocks below you, with a surface radius of 15 blocks, pulling anything within 45 blocks of its center. Build a ball of blocks there (radius 15) to stand on. An optional last number sets the strength (1 = normal gravity).

For a cube of blocks, give two opposite corner blocks instead, so the center is exact:

```
/galaxy planet cube <x1> <y1> <z1> <x2> <y2> <z2> 25
```

On a cube, each face walks like flat ground, and gravity only bends over the last 2 blocks before an edge.

Other commands: `/galaxy planet list`, `/galaxy planet remove <number>`, `/galaxy planet clear`.

Each planet's gravity center shows as a small glowing block (gold for a sphere, diamond for a cube). Its outline shows through blocks, so you can see the center inside the planet. Turn the markers off and on with `/galaxy planet centers hide` and `/galaxy planet centers show`.

What works so far (our own gravity, no other mods needed):

- Planets are saved with the world and sent to every player.
- Each player and mob has its own "up", which turns gradually (about half a second for a quarter turn) toward the planet's center, so the view tilts smoothly as you walk around a round planet.
- Walking, jumping, friction, aiming (breaking blocks, attacking) and the camera all follow that tilted "up". Other players and mobs are drawn tilted too.
- You can stand and walk on any side of a planet, including underneath.

Known limits: hitboxes must stay box-shaped along the world axes, so a player's hitbox lies along the nearest axis (for example sideways on a planet's east side). Auto step-up onto blocks and sneaking at edges only work on top of planets for now. There's no fall damage while tilted.

## The galaxy

Galaxy Generation turns the overworld into the galaxy: empty, starry space full of planets, which goes on forever in every direction like vanilla terrain. Only new worlds get it (an existing world keeps the terrain it was made with). Planets are generated from rules, so every world is different:

- Space is split into 96 by 96 block cells. Each cell holds at most one planet (or a small group joined by tiny gateway planets), which always fits inside it, so planets never overlap. The world is 2,048 blocks tall (-1024 to 1023), and planets fill a layer a few hundred blocks thick around height 0.
- Space is cut into sectors 1,152 blocks wide. Each sector has its own personality: how crowded it is, which kinds of planets are common, whether planets tend to be small or big, and how many are cubes.
- Players start on the spawn planet, a green planet with trees at the middle of the world. Players who die without a bed wake up there. Beds can't be slept in, but they set where you wake up.
- Each planet gets its gravity automatically as soon as any part of it is loaded or a player comes near, and loses it again when everyone is far away and none of it is loaded (it comes back the same).
- The Nether and the End are galaxies too, each with its own kinds of planets.

Operator commands for testing:

```
/galaxy go            back to the spawn planet
/galaxy info          the sector you're in and the planet nearest you
/galaxy find <kind>   jump to the nearest planet of a kind (hollow, giant, ocean, lava, obsidian...)
```

## Adding a new mod

1. Copy `mods/gravity` to `mods/<name>` and change `gradle.properties` (`mod_id`, `mod_name`, `mod_version`, `mod_description`).
2. Rename the Java package and main class, and update `MODID`.
3. Add it to `settings.gradle` (`include` plus `projectDir`).

## Multiplayer rules

- The server decides everything: gravity, generation, world state. Clients display it and predict their own movement.
- The galaxy is generated on the server from the world seed.
- A feature is done only once it works on a dedicated server with two players.

## Content

All art, names, sounds and music are original. Nothing is copied from Nintendo games.

## License

Gravity Isles is released under the [MIT license](LICENSE).
