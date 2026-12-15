# Minecraft versions

Gravity Isles is made for several Minecraft versions. Code changes a lot between some of them,
so they are organized in three families:

| Minecraft | Loader | Java | Where the code lives |
|---|---|---|---|
| 26.x and later | NeoForge | 25 | `main` branch, one shared codebase (this file) |
| 1.21.1 | NeoForge | 21 | `1.21.1` branch, updated only when needed |
| 1.20.1 | Forge | 17 | `1.20.1` branch (planned) |

A fix made on `main` reaches every 26.x version at once. It reaches 1.21.1 or 1.20.1 only if
it is also made on that branch (cherry-pick or by hand).

## 26.x: one codebase, one jar per Minecraft version

`main` uses [Stonecutter](https://stonecutter.kikugie.dev/), a Gradle plugin that builds the
same code once per Minecraft version. Players need the jar made for their version:
`gravity_isles-<version>-mc<minecraft>.jar`.

- The versions built are listed in `settings.gradle` (`minecraftVersions`).
- Each version has a `versions/<minecraft>.properties` file: NeoForge version, Java version, and
  the Minecraft version range written in the jar.
- `./gradlew build` builds and tests every version. The jars end up in
  `mods/isles/versions/<minecraft>/build/libs/`.
- `./gradlew :isles:26.3:build` builds only one version (any mod and version: `:<mod>:<minecraft>:<task>`).
- Dev runs work the same way: `./gradlew :worldgen:26.3:runClient`.

### Code that differs between versions

When a Minecraft version renames or changes something, the code for each version is written in
special comments. Stonecutter turns the right lines on or off for each version:

```java
//? if >=26.4 {
level.newMethodName(pos);
//?} else {
/*level.oldMethodName(pos);
*///?}
```

The code in git is always written for the "active" version (`vcsVersion` in `settings.gradle`,
`stonecutter.active` in `stonecutter.gradle`); the other branches of each `//?` block stay
commented out. Keep these blocks small: when a lot differs, put the version-specific part in its
own small class and switch only the line that uses it.

Files that differ completely can also go in `mods/<mod>/versions/<minecraft>/src/...`: files
there are added for that version only. A resource file there (JSON data, an access transformer)
replaces the shared file with the same path for that version: JSON has no comments, so this is
how data that differs between versions is handled (26.2's biome and dimension type files, for
example). Each mod's `META-INF/accesstransformer.cfg` works the same way: the shared one is
used unless the version has its own.

Supported now: 26.1.2 (NeoForge 26.1.2.130+), 26.2 (NeoForge 26.2.0.95+), 26.3 and 26.4
(NeoForge 26.4.0.31-beta+; NeoForge for 26.4 is still a beta, so mark that jar as beta).
Version conditions for 26.4-only code use `>=26.4`.
Version conditions for 26.1-only code use `<26.2` (and `>=26.2` for the newer code).

### Switching versions (in an IDE)

To work on another version in IntelliJ, run the Gradle task `Set active project to <version>`
(group `stonecutter`). It rewrites the comments so that version's code is active. Switch back to
the `vcsVersion` (task `Reset active project`) before committing.

### Adding a Minecraft version

1. Add `versions/<minecraft>.properties` (copy the closest one and change the numbers).
2. Add the version to `minecraftVersions` in `settings.gradle`.
3. `./gradlew :isles:<minecraft>:build` and fix what breaks with `//? if` blocks.

## Releases

**One version number for every branch** (Lucas, Dec 15): `main` and the `1.21.1` branch always
use the same `mod_version`, and are bumped together. `CHANGELOG.md` is the same file on every
branch.

Every mod version has **one** GitHub release, tagged `v<version>`, holding the jar of every
Minecraft version. `Actions > Release > Run workflow` on `main` adds the 26.x jars, the Release
workflow of the `1.21.1` branch adds the 1.21.1 jar. Whichever runs first creates the release.
Notes come from the `## <version>` section of `CHANGELOG.md`; mark lines that only concern one
Minecraft version, for example "(26.4 only)" or "(1.21.1 only)".

On CurseForge and Modrinth, each jar is uploaded as its own file, tagged with its Minecraft
version and loader.

## Bugs

`BUGS.md` is shared: say which Minecraft versions a bug affects ("all", "26.4 only", ...).
