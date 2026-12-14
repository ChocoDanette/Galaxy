package io.github.chocodanette.galaxy.worldgen;

/**
 * One layer of a planet. The ground layers (top, side, soil, stone, deep, core, seabed) become
 * real blocks through the planet's biome (see {@link PlanetGround}): grass and dirt in a
 * forest, sand and sandstone in a desert, deepslate deep down. Ores come from the biome too
 * (see {@link PlanetOres}).
 */
public enum Material {
    TOP, SIDE, SOIL, STONE, DEEP, CORE,
    /** A light block, like the little sun in the middle of a hollow planet. */
    GLOW,
    /** The ground under a water or lava sea (or a lake). */
    SEABED, SEABED_PATCH,
    /** The obsidian heart some planets have instead of their usual core. */
    HEART,
    /** The bedrock block at the very middle of a solid planet. */
    CENTER;

    /** Whether this layer is the planet's ground, whose block its biome decides. */
    public boolean isGround() {
        return this != GLOW && this != HEART && this != CENTER;
    }
}
