# Gravity Isles for Minecraft 1.21.1

This folder is the Minecraft 1.21.1 edition of Gravity Isles: the same mods as the main
(26.3) build, ported to Minecraft 1.21.1, NeoForge 21.1.268 and Java 21. It started from
0.10.2 and has the same features.

It is a separate Gradle build, because one jar cannot work on two Minecraft versions:

```
cd versions/1.21.1
./gradlew build
```

The jar to install is `mods/isles/build/libs/gravity_isles-<version>-mc1.21.1.jar`. It holds
Core, Planet Gravity and Galaxy Generation, like the main jar. GitHub Actions builds it on every
push (artifact `mod-jars-mc1.21.1`), and **Actions > Release (Minecraft 1.21.1)** publishes it.

## Keeping it up to date

Changes are not shared with the main build: a fix made in `mods/` must be made here too for
1.21.1 players to get it. When updating this edition, give it the same `mod_version` as the
main version whose features it now matches, and add a `## <version> for Minecraft 1.21.1`
section to `CHANGELOG.md` (the release notes come from there).

## How it differs from the 26.3 code

Minecraft changed a lot between 1.21.1 and 26.x, so some parts work differently here:

- **Space sky**: 1.21.1 has no "environment attributes". The black sky with stars and dark
  fog comes from a sky renderer (`client/SpaceSky`, dimension effects `galaxy_gravity:space`)
  and a mixin that keeps the sky color black near planets whose biome has a blue sky.
- **Beds in the overworld galaxy**: you cannot sleep, but the bed still sets your respawn
  point (`SpaceBeds`, using NeoForge's `CanPlayerSleepEvent`).
- **The End galaxy** has its own dimension type (`galaxy_worldgen:end_galaxy`), so 1.21.1
  doesn't start a dragon fight there.
- **Turned blocks** are drawn by wrapping 1.21.1's baked models (`client/TurnedBlockModels`).
- **Planet surfaces** read the surface rules through access transformers, and the world seed
  through a small mixin (`WorldSeed`).
- **Mobs made by world generation** stand on their planet on their first tick: doing it while
  their chunk is still being finished froze 1.21.1 servers.
- Code that 1.21.1 doesn't have (sulfur spikes, copper torches, the End flash light) is left out.
