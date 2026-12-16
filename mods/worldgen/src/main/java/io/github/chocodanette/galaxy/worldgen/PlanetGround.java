package io.github.chocodanette.galaxy.worldgen;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.VerticalAnchor;
//? if <26.4 {
import net.minecraft.world.level.levelgen.WorldGenerationContext;
//?}
//? if >=26.3 {
import net.minecraft.world.level.levelgen.material.condition.AbovePreliminarySurfaceCondition;
import net.minecraft.world.level.levelgen.material.condition.BiomeCondition;
import net.minecraft.world.level.levelgen.material.condition.HoleCondition;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.condition.NoiseThresholdCondition;
import net.minecraft.world.level.levelgen.material.condition.NotCondition;
import net.minecraft.world.level.levelgen.material.condition.SteepCondition;
import net.minecraft.world.level.levelgen.material.condition.StoneDepthCondition;
import net.minecraft.world.level.levelgen.material.condition.TemperatureCondition;
import net.minecraft.world.level.levelgen.material.condition.VerticalGradientCondition;
import net.minecraft.world.level.levelgen.material.condition.WaterCondition;
import net.minecraft.world.level.levelgen.material.condition.YCondition;
import net.minecraft.world.level.levelgen.material.rule.BandlandsRule;
import net.minecraft.world.level.levelgen.material.rule.BlockRule;
import net.minecraft.world.level.levelgen.material.rule.ConditionRule;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.SequenceRule;
//?} else {
/*import net.minecraft.world.level.levelgen.SurfaceRules;
*///?}
import net.minecraft.world.level.levelgen.placement.CaveSurface;
//? if >=26.3 {
import net.minecraft.world.level.levelgen.synth.Noise;
//?}
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * The blocks of a planet's ground, from the same rules vanilla uses to cover its terrain:
 * the dimension's "material rules" (data/minecraft/worldgen/material_rule), which say grass
 * over dirt in a forest, sand over sandstone in a desert, terracotta bands in badlands,
 * nylium in a crimson forest, deepslate deep down, and so on. Biome mods that add their own
 * rules to the dimension's list get their blocks on their planets too.
 *
 * Vanilla reads those rules down a column of the world; here each block of a planet gets a
 * made-up column of its own: how deep it is under the planet's surface, and a "virtual y"
 * that goes from the vanilla surface (y 64) at the planet's plain ground down to the bottom of
 * the vanilla world at its center (hills and seas are stretched the same way). So the outside of a planet looks like a biome's surface,
 * its middle like vanilla's deepslate layer, and the same depths hold the same ores (see
 * {@link PlanetOres}).
 *
 * Rule types we don't know (from other mods) count as "doesn't apply", so the next rule in
 * the list is used, and the dimension's default block (stone) is the last resort.
 */
public final class PlanetGround {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Bedrock rules (the floor of the vanilla world) are left out: only the very center is bedrock. */
    private static final int NO_DEPTH = 1000;
    /** Blocks under the surface that still count as "near the surface" for the rules. */
    private static final int PRELIMINARY_DEPTH = 32;

    //? if >=26.3 {
    private final MaterialRule rule;
    //?} else {
    /*private final SurfaceRules.RuleSource rule;
    *///?}
    private final BlockState defaultBlock;
    private final RandomState random;
    //? if >=26.3 {
    private final Noise surfaceNoise;
    private final Noise surfaceSecondaryNoise;
    private final Noise bandOffsetNoise;
    //?} else {
    /*private final NormalNoise surfaceNoise;
    private final NormalNoise surfaceSecondaryNoise;
    private final NormalNoise bandOffsetNoise;
    *///?}
    private final BlockState[] bands;
    private final PositionalRandomFactory surfaceDepthRandom;
    private final ThreadLocal<SurfaceCache> surfaceCache = ThreadLocal.withInitial(SurfaceCache::new);
    private final int seaLevel;
    /** The virtual y of a planet's plain ground and of its center. */
    final int top;
    final int bottom;
    /** The vanilla world's height, for rules that count from its bottom or top. */
    //? if >=26.4 {
    /*final VerticalAnchor.Context heights;
    *///?} else {
    final WorldGenerationContext heights;
    //?}
    //? if >=26.3 {
    private final Map<ResourceKey<NormalNoise>, Noise> noises = new ConcurrentHashMap<>();
    //?} else {
    /*private final Map<ResourceKey<NormalNoise.NoiseParameters>, NormalNoise> noises = new ConcurrentHashMap<>();
    *///?}
    private final Set<Class<?>> unknown = ConcurrentHashMap.newKeySet();

    private PlanetGround(NoiseGeneratorSettings settings, RandomState random, ChunkGenerator generator, Realm realm) {
        //? if >=26.3 {
        this.rule = settings.materialRule().value();
        //?} else {
        /*this.rule = settings.surfaceRule();
        *///?}
        //? if >=26.4 {
        /*// Minecraft 26.4 dropped the settings' default block: these are the values 26.3 had.
        this.defaultBlock = switch (realm) {
            case NETHER -> net.minecraft.world.level.block.Blocks.NETHERRACK.defaultBlockState();
            case END -> net.minecraft.world.level.block.Blocks.END_STONE.defaultBlockState();
            default -> net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        };
        *///?} else {
        this.defaultBlock = settings.defaultBlock();
        //?}
        this.random = random;
        this.seaLevel = settings.seaLevel();
        this.surfaceNoise = random.getOrCreateNoise(net.minecraft.world.level.levelgen.Noises.SURFACE);
        this.surfaceSecondaryNoise = random.getOrCreateNoise(net.minecraft.world.level.levelgen.Noises.SURFACE_SECONDARY);
        this.bandOffsetNoise = random.getOrCreateNoise(net.minecraft.world.level.levelgen.Noises.CLAY_BANDS_OFFSET);
        this.bands = makeBands(random.getOrCreateRandomFactory(id("clay_bands")).at(0, 0, 0));
        this.surfaceDepthRandom = random.getOrCreateRandomFactory(id("surface_depth"));
        int minY = settings.noiseSettings().minY();
        int height = settings.noiseSettings().height();
        //? if >=26.4 {
        /*this.heights = new VerticalAnchor.Context(minY, height, seaLevel);
        *///?} else {
        this.heights = new VirtualHeights(generator, minY, height, seaLevel);
        //?}
        // The overworld's surface is at about y 64 and deepslate starts at y 0; the Nether is
        // 128 high, with its lava sea at y 32 (kept below a planet's surface).
        switch (realm) {
            case NETHER -> {
                top = 100;
                bottom = minY + 6;
            }
            case END -> {
                top = 60;
                bottom = minY + 4;
            }
            default -> {
                top = seaLevel + 1;
                bottom = minY + 4;
            }
        }
    }

    /** The ground of one dimension's planets, from that dimension's vanilla settings. */
    static PlanetGround create(Realm realm, HolderGetter<NoiseGeneratorSettings> settings,
            //? if >=26.3 {
            HolderGetter<NormalNoise> noiseGetter, long seed, ChunkGenerator generator) {
            //?} else {
            /*HolderGetter<NormalNoise.NoiseParameters> noiseGetter, long seed, ChunkGenerator generator) {
            *///?}
        ResourceKey<NoiseGeneratorSettings> key = switch (realm) {
            case OVERWORLD -> NoiseGeneratorSettings.OVERWORLD;
            case NETHER -> NoiseGeneratorSettings.NETHER;
            case END -> NoiseGeneratorSettings.END;
        };
        NoiseGeneratorSettings vanilla = settings.getOrThrow(key).value();
        //? if >=26.4 {
        /*return new PlanetGround(vanilla, RandomState.createForTesting(noiseGetter, seed, vanilla), generator, realm);
        *///?} else if >=26.3 {
        return new PlanetGround(vanilla, RandomState.create(noiseGetter, seed, vanilla), generator, realm);
        //?} else {
        /*return new PlanetGround(vanilla, RandomState.create(vanilla, noiseGetter, seed), generator, realm);
        *///?}
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GalaxyWorldgen.MODID, path);
    }

    /** The span of virtual y from a planet's surface to its center. */
    int span() {
        return top - bottom;
    }

    /**
     * Blocks under a planet's surface that keep vanilla's one level per block, so the top
     * layers (dirt under grass, sandstone under sand, badlands stripes) are as thick as vanilla's.
     */
    static final int SOFT_DEPTH = 8;

    private static int softDepth(Planet.Ground ground) {
        return (int) Math.min(SOFT_DEPTH, Math.floor(ground.reach / 3.0));
    }

    /** How many vanilla levels a block of the planet's height stands for (hills and seas). */
    private double hillScale(Planet.Ground ground) {
        return Math.max(1.0, span() / Math.max(1.0, ground.reach));
    }

    /** How many vanilla levels a block stands for below the top layers, down to the center. */
    private double deepScale(Planet.Ground ground) {
        int soft = softDepth(ground);
        return Math.max(1.0, (span() - soft) / Math.max(1.0, ground.reach - soft));
    }

    /**
     * The virtual y of a block of a planet's ground (see the class notes). The top few
     * blocks count one level each, like vanilla; below them the rest of the vanilla column is
     * squeezed in down to the center. Hills and seas are stretched the same way, so a sea a
     * few blocks deep counts like a vanilla ocean (sand and gravel on its floor).
     */
    int virtualY(Planet.Ground ground) {
        int depth = (int) Math.floor(ground.depth);
        int soft = softDepth(ground);
        double base = top + Math.floor(ground.hill * hillScale(ground));
        double y = depth <= soft ? base - depth : base - soft - (depth - soft) * deepScale(ground);
        return Math.max(bottom, (int) Math.floor(y));
    }

    /** How many vanilla levels this block of ground stands for. */
    double scale(Planet.Ground ground) {
        return Math.floor(ground.depth) < softDepth(ground) ? 1.0 : deepScale(ground);
    }

    /** The virtual y of the surface of a planet's sea or lakes. */
    int virtualWater(Planet planet, Planet.Ground ground) {
        return top + (int) Math.floor(planet.seaRise() * hillScale(ground));
    }

    /**
     * One column of the rules: the block being worked out. Not shared between threads (each
     * chunk being built makes its own).
     */
    public static final class Column {
        private int a;
        private int b;
        private int y;
        private int above;
        private int below;
        private int water;
        private int surfaceDepth;
        private double secondary = Double.NaN;
        private Holder<Biome> biome;
        // Where this block's (a, b) values sit in the surface cache (see SurfaceCache).
        private int cacheSlot;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    }

    /**
     * The surface depth and secondary noise only depend on a block's (a, b), and the blocks of
     * a chunk share a few thousand of them (each face's columns, and the same rows again one
     * layer deeper), so they are kept per thread instead of worked out for every block.
     */
    private static final class SurfaceCache {
        private static final int SIZE = 1 << 14;
        final long[] keys = new long[SIZE];
        final boolean[] filled = new boolean[SIZE];
        final int[] surfaceDepth = new int[SIZE];
        final double[] secondary = new double[SIZE];

        int slot(int a, int b) {
            // a runs along a chunk (16 values) and b along a chunk or up a face (y), so this keeps
            // every (a, b) of a chunk apart.
            return (a & 15) << 10 | (b & 1023);
        }
    }

    public Column column() {
        return new Column();
    }

    /**
     * The block of a planet's ground at a position.
     *
     * @param material the layer {@link Planet#materialAt} gave (a ground layer)
     * @param ground   where the block sits in the planet, from the same call
     */
    public BlockState blockAt(Column c, Planet planet, Holder<Biome> biome, int x, int y, int z, Planet.Ground ground) {
        // The planet's face this block is on decides which two world axes run along the ground,
        // so the noise patterns (patches of coarse dirt, gravel...) lie flat on each face.
        double dx = Math.abs(x + 0.5 - planet.center().x);
        double dy = Math.abs(y + 0.5 - planet.center().y);
        double dz = Math.abs(z + 0.5 - planet.center().z);
        int inX = 0;
        int inY = 0;
        int inZ = 0;
        if (dy >= dx && dy >= dz) {
            c.a = x;
            c.b = z;
            inY = y + 0.5 > planet.center().y ? -1 : 1;
        } else if (dx >= dz) {
            c.a = z;
            c.b = y;
            inX = x + 0.5 > planet.center().x ? -1 : 1;
        } else {
            c.a = x;
            c.b = y;
            inZ = z + 0.5 > planet.center().z ? -1 : 1;
        }
        c.biome = biome;
        c.y = virtualY(ground);
        c.above = (int) Math.floor(ground.depth) + 1;
        // A tunnel right under the block makes it a "ceiling": vanilla then uses sandstone
        // instead of sand, stone instead of gravel, so nothing falls into caves.
        c.below = NO_DEPTH;
        if (ground.depth < 10 && planet.caves()
                && planet.materialAt(x + inX, y + inY, z + inZ) == null) {
            c.below = 1;
        }
        c.water = planet.hasWater() ? virtualWater(planet, ground) : Integer.MIN_VALUE;
        SurfaceCache cache = surfaceCache.get();
        long key = ((long) c.a << 32) ^ (c.b & 0xFFFFFFFFL);
        int slot = cache.slot(c.a, c.b);
        if (cache.keys[slot] != key || !cache.filled[slot]) {
            cache.keys[slot] = key;
            cache.filled[slot] = true;
            //? if >=26.3 {
            cache.surfaceDepth[slot] = (int) (surfaceNoise.get(c.a, 0.0, c.b) * 2.75 + 3.0
            //?} else {
            /*cache.surfaceDepth[slot] = (int) (surfaceNoise.getValue(c.a, 0.0, c.b) * 2.75 + 3.0
            *///?}
                    + surfaceDepthRandom.at(c.a, 0, c.b).nextDouble() * 0.25);
            cache.secondary[slot] = Double.NaN;
        }
        c.cacheSlot = slot;
        c.surfaceDepth = cache.surfaceDepth[slot];
        c.secondary = cache.secondary[slot];
        BlockState state = apply(rule, c);
        if (state != null && (state.isAir() || !state.getFluidState().isEmpty())) {
            // Holes and puddles (frozen oceans, swamps) don't fit a planet's ground: use what
            // lies just under them instead.
            c.above++;
            state = apply(rule, c);
            if (state != null && (state.isAir() || !state.getFluidState().isEmpty())) {
                state = null;
            }
        }
        return state != null ? state : defaultBlock;
    }

    // ---------------------------------------------------------------- the rules

    //? if >=26.3 {
    private BlockState apply(MaterialRule rule, Column c) {
    //?} else {
    /*// 26.2: the rules are SurfaceRules' sources (26.3 renamed them material rules).
    private BlockState apply(SurfaceRules.RuleSource rule, Column c) {
    *///?}
        return switch (rule) {
            //? if >=26.3 {
            case MaterialRule.HolderHolder holder -> apply(holder.holder().value(), c);
            case SequenceRule sequence -> {
                for (MaterialRule next : sequence.sequence()) {
            //?} else {
            /*case SurfaceRules.SequenceRuleSource sequence -> {
                for (SurfaceRules.RuleSource next : sequence.sequence()) {
            *///?}
                    BlockState state = apply(next, c);
                    if (state != null) {
                        yield state;
                    }
                }
                yield null;
            }
            //? if >=26.3 {
            case ConditionRule condition -> test(condition.ifTrue(), c) ? apply(condition.thenRun(), c) : null;
            case BlockRule block -> block.resultState().is(Blocks.BEDROCK) ? null : block.resultState();
            case BandlandsRule bands -> band(c);
            //?} else {
            /*case SurfaceRules.TestRuleSource condition -> test(condition.ifTrue(), c) ? apply(condition.thenRun(), c) : null;
            case SurfaceRules.BlockRuleSource block -> block.resultState().is(Blocks.BEDROCK) ? null : block.resultState();
            case SurfaceRules.Bandlands bands -> band(c);
            *///?}
            default -> {
                // Rule types from other mods (and, since 26.3, big ore veins of copper and iron): skipped.
                if (unknown.add(rule.getClass())) {
                    //? if >=26.3 {
                    LOGGER.debug("Planet ground skips material rule {}", rule.getClass().getName());
                    //?} else {
                    /*LOGGER.debug("Planet ground skips surface rule {}", rule.getClass().getName());
                    *///?}
                }
                yield null;
            }
        };
    }

    //? if >=26.3 {
    private boolean test(MaterialCondition condition, Column c) {
    //?} else {
    /*private boolean test(SurfaceRules.ConditionSource condition, Column c) {
    *///?}
        return switch (condition) {
            //? if >=26.3 {
            case MaterialCondition.HolderHolder holder -> test(holder.holder().value(), c);
            case NotCondition not -> !test(not.target(), c);
            case BiomeCondition biome -> biome.biomes().contains(c.biome);
            case StoneDepthCondition stone -> {
            //?} else if >=26.2 {
            /*case SurfaceRules.NotConditionSource not -> !test(not.target(), c);
            case SurfaceRules.BiomeConditionSource biome -> biome.biomes().contains(c.biome);
            case SurfaceRules.StoneDepthCheck stone -> {
            *///?} else {
            /*case SurfaceRules.NotConditionSource not -> !test(not.target(), c);
            case SurfaceRules.BiomeConditionSource biome -> c.biome.unwrapKey().map(biome.biomeNameTest::test).orElse(false);
            case SurfaceRules.StoneDepthCheck stone -> {
            *///?}
                int depth = stone.surfaceType() == CaveSurface.CEILING ? c.below : c.above;
                int surface = stone.addSurfaceDepth() ? c.surfaceDepth : 0;
                int secondary = stone.secondaryDepthRange() == 0 ? 0
                        : (int) Mth.map(secondary(c), -1.0, 1.0, 0.0, stone.secondaryDepthRange());
                yield depth <= 1 + stone.offset() + surface + secondary;
            }
            //? if >=26.3 {
            case YCondition y -> c.y + (y.addStoneDepth() ? c.above : 0)
            //?} else {
            /*case SurfaceRules.YConditionSource y -> c.y + (y.addStoneDepth() ? c.above : 0)
            *///?}
                    >= resolve(y.anchor()) + c.surfaceDepth * y.surfaceDepthMultiplier();
            //? if >=26.3 {
            case WaterCondition water -> c.water == Integer.MIN_VALUE
            //?} else {
            /*case SurfaceRules.WaterConditionSource water -> c.water == Integer.MIN_VALUE
            *///?}
                    || c.y + (water.addStoneDepth() ? c.above : 0)
                    >= c.water + water.offset() + c.surfaceDepth * water.surfaceDepthMultiplier();
            //? if >=26.3 {
            case NoiseThresholdCondition noise -> {
                double value = noise(noise.noise()).get(c.a, noise.is3d() ? c.y : 0.0, c.b);
            //?} else if >=26.2 {
            /*case SurfaceRules.NoiseThresholdConditionSource noise -> {
                double value = noise(noise.noise()).getValue(c.a, noise.is3d() ? c.y : 0.0, c.b);
            *///?} else {
            /*case SurfaceRules.NoiseThresholdConditionSource noise -> {
                double value = noise(noise.noise()).getValue(c.a, 0.0, c.b);
            *///?}
                yield value >= noise.minThreshold() && value <= noise.maxThreshold();
            }
            //? if >=26.3 {
            case VerticalGradientCondition gradient -> {
            //?} else {
            /*case SurfaceRules.VerticalGradientConditionSource gradient -> {
            *///?}
                int trueAt = resolve(gradient.trueAtAndBelow());
                int falseAt = resolve(gradient.falseAtAndAbove());
                if (c.y <= trueAt) {
                    yield true;
                }
                if (c.y >= falseAt) {
                    yield false;
                }
                double chance = Mth.map(c.y, trueAt, falseAt, 1.0, 0.0);
                yield random.getOrCreateRandomFactory(gradient.randomName()).at(c.a, c.y, c.b).nextFloat() < chance;
            }
            //? if >=26.3 {
            case TemperatureCondition temperature ->
            //?} else {
            /*case SurfaceRules.Temperature temperature ->
            *///?}
                    c.biome.value().coldEnoughToSnow(c.pos.set(c.a, c.y, c.b), seaLevel);
            //? if >=26.3 {
            case SteepCondition steep -> false;
            case HoleCondition hole -> c.surfaceDepth <= 0;
            case AbovePreliminarySurfaceCondition above -> c.above <= PRELIMINARY_DEPTH;
            //?} else {
            /*case SurfaceRules.Steep steep -> false;
            case SurfaceRules.Hole hole -> c.surfaceDepth <= 0;
            case SurfaceRules.AbovePreliminarySurface above -> c.above <= PRELIMINARY_DEPTH;
            *///?}
            default -> {
                if (unknown.add(condition.getClass())) {
                    //? if >=26.3 {
                    LOGGER.debug("Planet ground skips material condition {}", condition.getClass().getName());
                    //?} else {
                    /*LOGGER.debug("Planet ground skips surface condition {}", condition.getClass().getName());
                    *///?}
                }
                yield false;
            }
        };
    }

    private double secondary(Column c) {
        if (Double.isNaN(c.secondary)) {
            //? if >=26.3 {
            c.secondary = surfaceSecondaryNoise.get(c.a, 0.0, c.b);
            //?} else {
            /*c.secondary = surfaceSecondaryNoise.getValue(c.a, 0.0, c.b);
            *///?}
            surfaceCache.get().secondary[c.cacheSlot] = c.secondary;
        }
        return c.secondary;
    }

    private int resolve(VerticalAnchor anchor) {
        return anchor.resolveY(heights);
    }

    //? if >=26.3 {
    private Noise noise(ResourceKey<NormalNoise> key) {
    //?} else {
    /*private NormalNoise noise(ResourceKey<NormalNoise.NoiseParameters> key) {
    *///?}
        return noises.computeIfAbsent(key, random::getOrCreateNoise);
    }

    // ---------------------------------------------------------------- badlands bands

    private BlockState band(Column c) {
        //? if >=26.3 {
        int offset = (int) Math.round(bandOffsetNoise.get(c.a, 0.0, c.b) * 4.0);
        //?} else {
        /*int offset = (int) Math.round(bandOffsetNoise.getValue(c.a, 0.0, c.b) * 4.0);
        *///?}
        return bands[Math.floorMod(c.y + offset, bands.length)];
    }

    /** Terracotta stripes like vanilla's badlands (same recipe, our own random). */
    private static BlockState[] makeBands(RandomSource random) {
        BlockState terracotta = Blocks.TERRACOTTA.defaultBlockState();
        BlockState[] bands = new BlockState[192];
        java.util.Arrays.fill(bands, terracotta);
        for (int i = 0; i < bands.length; i++) {
            i += random.nextInt(5) + 1;
            if (i < bands.length) {
                //? if >=26.2 {
                bands[i] = Blocks.DYED_TERRACOTTA.orange().defaultBlockState();
                //?} else {
                /*bands[i] = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                *///?}
            }
        }
        //? if >=26.2 {
        addBands(random, bands, 1, Blocks.DYED_TERRACOTTA.yellow().defaultBlockState());
        addBands(random, bands, 2, Blocks.DYED_TERRACOTTA.brown().defaultBlockState());
        addBands(random, bands, 1, Blocks.DYED_TERRACOTTA.red().defaultBlockState());
        int whiteCount = random.nextIntBetweenInclusive(9, 15);
        BlockState white = Blocks.DYED_TERRACOTTA.white().defaultBlockState();
        BlockState lightGray = Blocks.DYED_TERRACOTTA.lightGray().defaultBlockState();
        //?} else {
        /*addBands(random, bands, 1, Blocks.YELLOW_TERRACOTTA.defaultBlockState());
        addBands(random, bands, 2, Blocks.BROWN_TERRACOTTA.defaultBlockState());
        addBands(random, bands, 1, Blocks.RED_TERRACOTTA.defaultBlockState());
        int whiteCount = random.nextIntBetweenInclusive(9, 15);
        BlockState white = Blocks.WHITE_TERRACOTTA.defaultBlockState();
        BlockState lightGray = Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState();
        *///?}
        int placed = 0;
        for (int start = 0; placed < whiteCount && start < bands.length; start += random.nextInt(16) + 4) {
            bands[start] = white;
            if (start - 1 > 0 && random.nextBoolean()) {
                bands[start - 1] = lightGray;
            }
            if (start + 1 < bands.length && random.nextBoolean()) {
                bands[start + 1] = lightGray;
            }
            placed++;
        }
        return bands;
    }

    private static void addBands(RandomSource random, BlockState[] bands, int baseWidth, BlockState state) {
        int count = random.nextIntBetweenInclusive(6, 15);
        for (int i = 0; i < count; i++) {
            int width = baseWidth + random.nextInt(3);
            int start = random.nextInt(bands.length);
            for (int p = 0; start + p < bands.length && p < width; p++) {
                bands[start + p] = state;
            }
        }
    }

    //? if <26.4 {
    /** The vanilla dimension's height, so rules that count from its bottom or top still work. */
    private static final class VirtualHeights extends WorldGenerationContext {
        private final int minY;
        private final int height;
        private final int seaLevel;

        VirtualHeights(ChunkGenerator generator, int minY, int height, int seaLevel) {
            super(generator, LevelHeightAccessor.create(minY, height));
            this.minY = minY;
            this.height = height;
            this.seaLevel = seaLevel;
        }

        @Override
        public int getMinGenY() {
            return minY;
        }

        @Override
        public int getGenDepth() {
            return height;
        }

//? if >=26.3 {

        @Override
        public int seaLevel() {
            return seaLevel;
        }

//?}
    }
    //?}
}
