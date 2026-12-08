package io.github.chocodanette.galaxy.worldgen;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * What a planet is made of, from the outside in. Blocks are looked up lazily so the
 * generation rules can be unit tested without starting Minecraft.
 *
 * Blocks that fall (sand, gravel) cover every face: they fall toward the planet, so they
 * stay put. Grass, mycelium and plants are turned to face the planet by the Gravity mod.
 */
public enum PlanetTheme {
    VERDANT("verdant", () -> Blocks.GRASS_BLOCK, () -> Blocks.GRASS_BLOCK, () -> Blocks.DIRT,
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.DEEPSLATE,
            0.020, new int[] {6, 5, 4, 2, 2, 2, 1}),
    DUNE("dune", () -> Blocks.SAND, () -> Blocks.SAND, () -> Blocks.SANDSTONE,
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.SMOOTH_SANDSTONE,
            0.018, new int[] {3, 3, 2, 5, 2, 1, 1}),
    FROST("frost", () -> Blocks.SNOW_BLOCK, () -> Blocks.SNOW_BLOCK, () -> Blocks.PACKED_ICE,
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.BLUE_ICE,
            0.016, new int[] {3, 5, 2, 1, 1, 4, 1}),
    ROCKY("rocky", () -> Blocks.GRAVEL, () -> Blocks.GRAVEL, () -> Blocks.TUFF,
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.DEEPSLATE,
            0.028, new int[] {4, 7, 6, 2, 3, 1, 1}),
    /**
     * Nether planets of blackstone and basalt, like the basalt deltas, with a magma heart and
     * the Nether's ores. Big ones often carry a blaze shrine (see {@link Shrines}).
     */
    EMBER("ember", () -> Blocks.BLACKSTONE, () -> Blocks.BLACKSTONE, () -> Blocks.BASALT,
            () -> Blocks.NETHERRACK, () -> Blocks.BLACKSTONE, () -> Blocks.MAGMA_BLOCK,
            0.032, new int[] {0, 0, 0, 0, 0, 0, 0, 8, 4, 3, 6}),
    MOSSY("mossy", () -> Blocks.MOSS_BLOCK, () -> Blocks.MOSS_BLOCK, () -> Blocks.ROOTED_DIRT,
            () -> Blocks.TUFF, () -> Blocks.DEEPSLATE, () -> Blocks.DEEPSLATE,
            0.018, new int[] {4, 3, 7, 1, 1, 3, 1}),
    CANYON("canyon", () -> Blocks.RED_SAND, () -> Blocks.RED_SAND, () -> Blocks.DYED_TERRACOTTA.orange(),
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.DYED_TERRACOTTA.red(),
            0.020, new int[] {3, 3, 3, 6, 2, 1, 1}),
    FUNGAL("fungal", () -> Blocks.MYCELIUM, () -> Blocks.MYCELIUM, () -> Blocks.DIRT,
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.DEEPSLATE,
            0.018, new int[] {5, 4, 4, 2, 3, 2, 1}),
    CRYSTAL("crystal", () -> Blocks.CALCITE, () -> Blocks.CALCITE, () -> Blocks.CALCITE,
            () -> Blocks.SMOOTH_BASALT, () -> Blocks.DEEPSLATE, () -> Blocks.AMETHYST_BLOCK,
            0.026, new int[] {2, 3, 2, 3, 3, 4, 4}),
    /**
     * End planets: end stone, chorus plants on top, an obsidian heart, and often a purpur
     * shrine guarded by shulkers (see {@link Shrines}).
     */
    VOID("void", () -> Blocks.END_STONE, () -> Blocks.END_STONE, () -> Blocks.END_STONE,
            () -> Blocks.END_STONE, () -> Blocks.END_STONE_BRICKS, () -> Blocks.OBSIDIAN,
            0.010, new int[] {0, 0, 0, 0, 0, 2, 3}),
    /**
     * Water planets: a shallow ocean over every face, grassy islands where the hills rise out
     * of it, and a sandy seabed with clay. A prismarine heart deep inside.
     */
    OCEAN("ocean", () -> Blocks.GRASS_BLOCK, () -> Blocks.GRASS_BLOCK, () -> Blocks.DIRT,
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.PRISMARINE,
            0.018, new int[] {5, 4, 6, 2, 2, 5, 1},
            () -> Blocks.WATER, () -> Blocks.SAND, () -> Blocks.CLAY),
    /**
     * Nether lava planets: a sea of lava with basalt islands, magma and obsidian under it, and
     * the Nether's ores in the rock.
     */
    LAVA("lava", () -> Blocks.SMOOTH_BASALT, () -> Blocks.SMOOTH_BASALT, () -> Blocks.BASALT,
            () -> Blocks.NETHERRACK, () -> Blocks.BLACKSTONE, () -> Blocks.MAGMA_BLOCK,
            0.030, new int[] {0, 0, 0, 0, 0, 0, 0, 6, 6, 3, 3},
            () -> Blocks.LAVA, () -> Blocks.MAGMA_BLOCK, () -> Blocks.OBSIDIAN),
    /**
     * Deep water planets: mostly water, to swim in. A small sandy core under a deep ocean,
     * with sea lanterns glowing on the seabed and a prismarine heart.
     */
    WATER("water", () -> Blocks.SAND, () -> Blocks.SAND, () -> Blocks.CLAY,
            () -> Blocks.STONE, () -> Blocks.DEEPSLATE, () -> Blocks.PRISMARINE,
            0.020, new int[] {3, 4, 5, 3, 2, 6, 2},
            () -> Blocks.WATER, () -> Blocks.SAND, () -> Blocks.SEA_LANTERN),
    /**
     * Nether planets like the crimson forest: crimson nylium over netherrack, huge crimson
     * fungi, crimson roots and fungi, quartz and nether gold. The Nether's starting planet.
     */
    CRIMSON("crimson", () -> Blocks.CRIMSON_NYLIUM, () -> Blocks.CRIMSON_NYLIUM, () -> Blocks.NETHERRACK,
            () -> Blocks.NETHERRACK, () -> Blocks.NETHERRACK, () -> Blocks.MAGMA_BLOCK,
            0.030, new int[] {0, 0, 0, 0, 0, 0, 0, 8, 6, 2, 1}),
    /** Nether planets like the warped forest: warped nylium, huge warped fungi and roots. */
    WARPED("warped", () -> Blocks.WARPED_NYLIUM, () -> Blocks.WARPED_NYLIUM, () -> Blocks.NETHERRACK,
            () -> Blocks.NETHERRACK, () -> Blocks.BLACKSTONE, () -> Blocks.WARPED_WART_BLOCK,
            0.028, new int[] {0, 0, 0, 0, 0, 0, 0, 8, 4, 3, 1}),
    /** Nether planets like the soul sand valley: soul sand and soul soil, with a heart of bone. */
    SOUL("soul", () -> Blocks.SOUL_SAND, () -> Blocks.SOUL_SAND, () -> Blocks.SOUL_SOIL,
            () -> Blocks.NETHERRACK, () -> Blocks.BASALT, () -> Blocks.BONE_BLOCK,
            0.026, new int[] {0, 0, 0, 0, 0, 0, 0, 6, 3, 4, 3}),
    /**
     * End planets covered in chorus: end stone with dense chorus groves on top and a purpur
     * heart. No ores, no shrines: they're where chorus fruit comes from.
     */
    CHORUS("chorus", () -> Blocks.END_STONE, () -> Blocks.END_STONE, () -> Blocks.END_STONE,
            () -> Blocks.END_STONE, () -> Blocks.END_STONE, () -> Blocks.PURPUR_BLOCK,
            0.0, new int[] {});

    private final String name;
    private final Supplier<Block> top;
    private final Supplier<Block> side;
    private final Supplier<Block> soil;
    private final Supplier<Block> stone;
    private final Supplier<Block> deep;
    private final Supplier<Block> core;
    private final double oreChance;
    private final int[] oreWeights;
    private final Supplier<Block> liquid;
    private final Supplier<Block> seabed;
    private final Supplier<Block> seabedPatch;

    PlanetTheme(String name, Supplier<Block> top, Supplier<Block> side, Supplier<Block> soil,
            Supplier<Block> stone, Supplier<Block> deep, Supplier<Block> core,
            double oreChance, int[] oreWeights) {
        this(name, top, side, soil, stone, deep, core, oreChance, oreWeights, null, null, null);
    }

    PlanetTheme(String name, Supplier<Block> top, Supplier<Block> side, Supplier<Block> soil,
            Supplier<Block> stone, Supplier<Block> deep, Supplier<Block> core,
            double oreChance, int[] oreWeights,
            Supplier<Block> liquid, Supplier<Block> seabed, Supplier<Block> seabedPatch) {
        this.liquid = liquid;
        this.seabed = seabed;
        this.seabedPatch = seabedPatch;
        this.name = name;
        this.top = top;
        this.side = side;
        this.soil = soil;
        this.stone = stone;
        this.deep = deep;
        this.core = core;
        this.oreChance = oreChance;
        this.oreWeights = oreWeights;
    }

    /** The dimension whose galaxy has this kind of planet. */
    public Realm realm() {
        return switch (this) {
            case EMBER, LAVA, CRIMSON, WARPED, SOUL -> Realm.NETHER;
            case VOID, CHORUS -> Realm.END;
            default -> Realm.OVERWORLD;
        };
    }

    /** Whether small plants grow on this kind of planet (grass and starblooms, or roots and fungi). */
    boolean hasPlants() {
        return this == VERDANT || this == MOSSY || this == OCEAN || this == CRIMSON || this == WARPED;
    }

    /**
     * Whether this planet's biome plants and trees (see {@link PlanetBiomes}) replace our own on
     * its outside. Kept where the biome's plants can't grow on our blocks (spruces on snow) or
     * need a cave roof (azaleas of the lush caves). Hollow planets keep our own plants inside.
     */
    boolean biomePlants() {
        return this == VERDANT || this == FUNGAL || this == OCEAN || this == CRIMSON || this == WARPED;
    }

    /** The small plant that grows here: the common one, or the rarer "bloom" one. */
    Block plant(boolean bloom) {
        return switch (this) {
            case CRIMSON -> bloom ? Blocks.CRIMSON_FUNGUS : Blocks.CRIMSON_ROOTS;
            case WARPED -> bloom ? Blocks.WARPED_FUNGUS : Blocks.WARPED_ROOTS;
            default -> bloom ? Blocks.CORNFLOWER : Blocks.SHORT_GRASS;
        };
    }

    /** Share of open spots on top of the planet where a chorus plant grows (End planets only). */
    double chorusChance() {
        return switch (this) {
            case VOID -> 0.012;
            case CHORUS -> 0.06;
            default -> 0.0;
        };
    }

    /** Whether this kind of planet is covered by a sea (water or lava). */
    public boolean hasSea() {
        return liquid != null;
    }

    /** Whether water fills the low valleys of this kind of planet (lakes, not a whole sea). */
    public boolean hasLakes() {
        return this == VERDANT;
    }

    /** Whether the sea is deep: most of the planet is water, over a small core. */
    public boolean deepSea() {
        return this == WATER;
    }

    /** The sea's liquid block (water or lava); only for themes with a sea. */
    public Block liquid() {
        return liquid.get();
    }

    /** Whether the top block falls (sand, gravel), so caves and inner ground must avoid it. */
    boolean topFalls() {
        return this == DUNE || this == ROCKY || this == CANYON;
    }

    /** The kinds of trees that grow here (none on bare planets). */
    List<Trees.Style> treeStyles() {
        return switch (this) {
            case VERDANT -> List.of(Trees.Style.OAK, Trees.Style.OAK, Trees.Style.BIRCH);
            case MOSSY -> List.of(Trees.Style.AZALEA);
            case FROST -> List.of(Trees.Style.SPRUCE);
            case FUNGAL -> List.of(Trees.Style.RED_MUSHROOM, Trees.Style.BROWN_MUSHROOM);
            case CRIMSON -> List.of(Trees.Style.CRIMSON);
            case WARPED -> List.of(Trees.Style.WARPED);
            case OCEAN -> List.of(Trees.Style.OAK, Trees.Style.BIRCH);
            default -> List.of();
        };
    }

    /** How many tries at a tree per block of surface; many tries miss, so it's a rough guide. */
    double treeDensity() {
        return switch (this) {
            case VERDANT -> 0.018;
            case MOSSY -> 0.012;
            case FROST -> 0.008;
            case FUNGAL -> 0.006;
            case CRIMSON, WARPED -> 0.008;
            case OCEAN -> 0.010;
            default -> 0.0;
        };
    }

    public String displayName() {
        return name;
    }

    /** Share of rock blocks that start a small ore cluster. */
    double oreChance() {
        return oreChance;
    }

    /** How common each {@link Material.Ore} is on this kind of planet, in the enum's order. */
    int oreWeight(Material.Ore ore) {
        // Ores added later count as 0 on themes that don't list them.
        return ore.ordinal() < oreWeights.length ? oreWeights[ore.ordinal()] : 0;
    }

    /** The block for one material of this theme. */
    public Block block(Material material) {
        return switch (material) {
            case TOP -> top.get();
            case SIDE -> side.get();
            case SOIL -> soil.get();
            case STONE -> stone.get();
            case DEEP -> deep.get();
            case CORE -> core.get();
            case GLOW -> Blocks.SHROOMLIGHT;
            case HEART -> Blocks.OBSIDIAN;
            case CENTER -> Blocks.BEDROCK;
            case SEABED -> seabed != null ? seabed.get() : hasLakes() ? Blocks.SAND : top.get();
            case SEABED_PATCH -> seabedPatch != null ? seabedPatch.get() : hasLakes() ? Blocks.CLAY : top.get();
            default -> material.ore().block(material.isDeepOre());
        };
    }
}
