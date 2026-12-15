# Gravity Isles for Minecraft 1.21.1

This branch (`1.21.1`) is the Minecraft 1.21.1 edition of Gravity Isles: the same mods as
`main` (Minecraft 26.x), ported to Minecraft 1.21.1, NeoForge 21.1.268 and Java 21. It has the same version
number and the same features as `main`. One jar cannot work on two Minecraft versions, so this
edition lives on its own branch. Pull requests for it target the `1.21.1` branch.

```
./gradlew build
```

The jar to install is `mods/isles/build/libs/gravity_isles-<version>-mc1.21.1.jar`. It holds
Core, Planet Gravity and Galaxy Generation, like the main jar. GitHub Actions builds it on every
push to this branch (artifact `mod-jars-mc1.21.1`, kept 14 days). **Actions > Release
(Minecraft 1.21.1) > Run workflow** (on this branch) attaches it to the GitHub release
`v<version>`, the same release that holds the jars for the other Minecraft versions, and
creates that release if it doesn't exist yet.

## Keeping it up to date

Changes are not shared with `main` on their own: a fix made there must be brought here too
(cherry-pick when the code is the same, port by hand when it isn't) for 1.21.1 players to get
it. Every branch uses one version number: give this edition the same `mod_version` as `main`,
and bump both together.
`CHANGELOG.md` has one `## <version>` section per version; lines only about this edition end
with "(1.21.1 only)".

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
