package io.github.chocodanette.galaxy.worldgen;

/**
 * The shape of a planet's ground and water, which its biome decides: dry land, a sea with
 * islands, a deep ocean, a lava sea, or End stone. Everything else about a planet (its blocks,
 * plants, ores and mobs) comes from its vanilla biome (see {@link PlanetBiome}), so biomes
 * from other mods get planets too.
 */
public enum PlanetKind {
    /** Dry land, sometimes with lakes in its valleys: every overworld biome that isn't water. */
    LAND("land", Realm.OVERWORLD),
    /** A shallow sea with islands where the hills rise out of it (ocean and river biomes). */
    OCEAN("ocean", Realm.OVERWORLD),
    /** Mostly water, to swim in, over a small core (deep ocean biomes). */
    DEEP_OCEAN("deep_ocean", Realm.OVERWORLD),
    /** A Nether planet: ground of its Nether biome. */
    NETHER("nether", Realm.NETHER),
    /** A Nether planet under a sea of lava, with islands of its biome's ground. */
    LAVA_SEA("lava_sea", Realm.NETHER),
    /** An End planet. */
    END("end", Realm.END);

    private final String name;
    private final Realm realm;

    PlanetKind(String name, Realm realm) {
        this.name = name;
        this.realm = realm;
    }

    /** The dimension whose galaxy has this kind of planet. */
    public Realm realm() {
        return realm;
    }

    public String displayName() {
        return name;
    }

    /** The kind of biome this kind of planet takes its biome from (a lava sea covers any Nether biome). */
    PlanetKind biomeKind() {
        return this == LAVA_SEA ? NETHER : this;
    }

    /** Whether this kind of planet is covered by a sea (water or lava). */
    public boolean hasSea() {
        return this == OCEAN || this == DEEP_OCEAN || this == LAVA_SEA;
    }

    /** Whether water fills the low valleys of this kind of planet (lakes, not a whole sea). */
    public boolean hasLakes() {
        return this == LAND;
    }

    /** Whether the sea is deep: most of the planet is water, over a small core. */
    public boolean deepSea() {
        return this == DEEP_OCEAN;
    }

    /** The sea's liquid block (water or lava); only for kinds with a sea. */
    public net.minecraft.world.level.block.Block liquid() {
        return this == LAVA_SEA ? net.minecraft.world.level.block.Blocks.LAVA : net.minecraft.world.level.block.Blocks.WATER;
    }

    /** Whether our own grass and blooms grow inside hollow planets of this kind (no biome plants reach there). */
    boolean hasInnerPlants() {
        return this == LAND || this == OCEAN;
    }

    /** The kinds of trees that grow inside hollow planets of this kind (biome trees grow outside). */
    java.util.List<Trees.Style> innerTreeStyles() {
        return this == LAND ? java.util.List.of(Trees.Style.OAK, Trees.Style.OAK, Trees.Style.BIRCH) : java.util.List.of();
    }

    /** How many tries at a tree per block of surface inside a hollow planet. */
    double treeDensity() {
        return this == LAND ? 0.018 : 0.0;
    }
}
