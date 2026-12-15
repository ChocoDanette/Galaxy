package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
//? if >=26.3 {
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
//?} else {
/*import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.ScatteredOreFeature;
*///?}
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.GeodeFeature;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.phys.Vec3;

/**
 * Puts each planet's biome ores inside it: vanilla's coal, iron, diamonds and so on (and the
 * granite, tuff and dirt blobs, and amethyst geodes), plus the ores other mods add to that
 * biome. Each ore keeps its vanilla depths: a planet's ground stands for a vanilla column,
 * its surface at y 64 and its center at the bottom of the world (see {@link PlanetGround}), so
 * diamonds sit near the middle of a planet, coal near its outside.
 *
 * How it works: for each 16x16x16 section of a planet, the ore's own placement rules run as
 * if for a whole vanilla chunk, giving spots with a vanilla y. Each spot goes to the block of
 * the section's matching column whose virtual y is that y, if there is one. A small planet
 * squeezes many vanilla levels into each block, so a spot is kept only now and then, which
 * keeps the share of ore in the rock the same as vanilla's.
 *
 * Only features whose placement is plain counting, spreading and height picking are used
 * (what ores use); others are skipped, since they look for vanilla terrain that isn't there.
 */
final class PlanetOres {
    private static final int[] STEPS = {GenerationStep.Decoration.LOCAL_MODIFICATIONS.ordinal(),
            GenerationStep.Decoration.UNDERGROUND_ORES.ordinal(),
            GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal()};
    /** Smallest planet (blocks from surface to center) that gets geodes: they're big. */
    private static final double MIN_GEODE_REACH = 16.0;

    /** One ore feature of a biome, with its step and its place in that step (for its random seed). */
    private record Ore(PlacedFeature feature, int step, int index, boolean geode) {
    }

    private static final Map<Holder<Biome>, List<Ore>> ORES = new ConcurrentHashMap<>();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private PlanetOres() {
    }

    static void place(WorldGenLevel level, ChunkAccess chunk, PlanetChunkGenerator generator, Galaxy galaxy,
            PlanetGround ground) {
        if (!(level instanceof WorldGenRegion region)) {
            return;
        }
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX();
        int minZ = pos.getMinBlockZ();
        List<Planet> planets = GalaxyLayout.planetsTouching(galaxy, minX, minZ, pos.getMaxBlockX(), pos.getMaxBlockZ());
        if (planets.isEmpty()) {
            return;
        }
        PlanetBiomeSource biomes = generator.planetBiomes();
        Planet.Ground info = new Planet.Ground();
        int[] virtual = new int[16 * 16 * 16];
        double[] scales = new double[16 * 16 * 16];
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        //? if >=26.4 {
        /*// Minecraft 26.4: the vanilla dimension's height goes straight into the placement context.
        PlacementContext context = new PlacementContext(ground.heights, region, generator, Optional.empty());
        *///?} else {
        VirtualContext context = new VirtualContext(region, generator, ground);
        //?}
        var registry = region.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        for (Planet planet : planets) {
            if (planet.isGateway()) {
                continue;
            }
            Holder<Biome> biome = biomes.biomeOf(planet);
            List<Ore> ores = oresOf(generator, biome);
            if (ores.isEmpty()) {
                continue;
            }
            Vec3 c = planet.center();
            double extent = planet.extent();
            int lowSection = Math.max(region.getMinY(), (int) Math.floor(c.y - extent)) >> 4;
            int highSection = Math.min(region.getMaxY(), (int) Math.floor(c.y + extent)) >> 4;
            for (int section = lowSection; section <= highSection; section++) {
                int minY = section << 4;
                if (!mapSection(planet, ground, minX, minY, minZ, info, virtual, scales)) {
                    continue;
                }
                long seed = region.getSeed() ^ planet.seed() ^ Hashing.mix(section, pos.x(), pos.z());
                long decorationSeed = random.setDecorationSeed(seed, minX, minZ);
                for (Ore ore : ores) {
                    if (ore.geode() && info.reach < MIN_GEODE_REACH && planet.radius() < MIN_GEODE_REACH) {
                        continue;
                    }
                    random.setFeatureSeed(decorationSeed, ore.index(), ore.step());
                    List<BlockPos> spots = spots(ore.feature(), context, random, new BlockPos(minX, 0, minZ));
                    for (BlockPos spot : spots) {
                        BlockPos real = match(spot, minX, minY, minZ, virtual, scales, random);
                        if (real == null) {
                            continue;
                        }
                        try {
                            ore.feature().feature().value().place(region, generator, random, real);
                        } catch (RuntimeException e) {
                            String name = registry.getResourceKey(ore.feature()).map(Object::toString)
                                    .orElseGet(ore.feature()::toString);
                            if (FAILED.add(name)) {
                                GalaxyWorldgen.LOGGER.warn("Ore {} failed inside a planet; skipping it", name, e);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Works out the virtual y of each ground block of one section of a planet. False when the
     * section holds none.
     */
    private static boolean mapSection(Planet planet, PlanetGround ground, int minX, int minY, int minZ,
            Planet.Ground info, int[] virtual, double[] scales) {
        boolean any = false;
        double deepest = 0.0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 16; y++) {
                    int i = (x * 16 + z) * 16 + y;
                    Material material = planet.materialAt(minX + x, minY + y, minZ + z, info);
                    if (material == null || !material.isGround()) {
                        virtual[i] = Integer.MIN_VALUE;
                        continue;
                    }
                    virtual[i] = ground.virtualY(info);
                    scales[i] = ground.scale(info);
                    deepest = Math.max(deepest, info.reach);
                    any = true;
                }
            }
        }
        info.reach = deepest;
        return any;
    }

    /**
     * The block of the section for a vanilla spot: in the same column of the section, the
     * ground block whose span of vanilla levels holds the spot's y, kept with a chance of one
     * in the number of levels it spans. Null for none.
     */
    private static BlockPos match(BlockPos spot, int minX, int minY, int minZ, int[] virtual, double[] scales,
            RandomSource random) {
        int x = spot.getX() - minX;
        int z = spot.getZ() - minZ;
        if (x < 0 || x > 15 || z < 0 || z > 15) {
            return null;
        }
        int wanted = spot.getY();
        for (int y = 0; y < 16; y++) {
            int i = (x * 16 + z) * 16 + y;
            int top = virtual[i];
            if (top == Integer.MIN_VALUE) {
                continue;
            }
            double scale = scales[i];
            if (wanted <= top && wanted > top - scale) {
                if (random.nextDouble() * scale >= 1.0) {
                    return null;
                }
                return new BlockPos(minX + x, minY + y, minZ + z);
            }
        }
        return null;
    }

    /** Runs a feature's placement rules for a whole vanilla chunk at this corner. */
    private static List<BlockPos> spots(PlacedFeature feature, PlacementContext context, RandomSource random,
            BlockPos corner) {
        List<BlockPos> spots = new ArrayList<>();
        spots.add(corner);
        for (PlacementModifier modifier : feature.placement()) {
            if (modifier instanceof BiomeFilter) {
                // Already the planet's own biome.
                continue;
            }
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos spot : spots) {
                //? if >=26.3 {
                modifier.modify(context, random, spot, next::add);
                //?} else {
                /*modifier.getPositions(context, random, spot).forEach(next::add);
                *///?}
            }
            spots = next;
        }
        return spots;
    }

    /** The ore features of a biome that can go inside a planet, in vanilla's order. */
    private static List<Ore> oresOf(PlanetChunkGenerator generator, Holder<Biome> biome) {
        return ORES.computeIfAbsent(biome, b -> {
            List<HolderSet<PlacedFeature>> steps = generator.getBiomeGenerationSettings(b).features();
            List<Ore> ores = new ArrayList<>();
            for (int step : STEPS) {
                if (step >= steps.size()) {
                    continue;
                }
                int index = 0;
                for (Holder<PlacedFeature> holder : steps.get(step)) {
                    PlacedFeature feature = holder.value();
                    int i = index++;
                    //? if >=26.3 {
                    Feature inner = feature.feature().value();
                    //?} else {
                    /*Feature<?> inner = feature.feature().value().feature();
                    *///?}
                    boolean geode = inner instanceof GeodeFeature;
                    //? if >=26.3 {
                    if (!(inner instanceof AbstractOreFeature) && !geode) {
                    //?} else {
                    /*if (!(inner instanceof OreFeature) && !(inner instanceof ScatteredOreFeature) && !geode) {
                    *///?}
                        continue;
                    }
                    if (feature.placement().stream().allMatch(PlanetOres::plain)) {
                        ores.add(new Ore(feature, step, i, geode));
                    }
                }
            }
            return List.copyOf(ores);
        });
    }

    /** Placement rules that only count, spread and pick heights (no looking at the terrain). */
    private static boolean plain(PlacementModifier modifier) {
        return modifier instanceof CountPlacement || modifier instanceof InSquarePlacement
                || modifier instanceof HeightRangePlacement || modifier instanceof RarityFilter
                || modifier instanceof BiomeFilter;
    }

    /** Forgets the ore lists (another world, maybe with other data packs). */
    static void clear() {
        ORES.clear();
    }

    //? if <26.4 {
    /** A placement context with the vanilla dimension's height, so ore heights mean the same. */
    private static final class VirtualContext extends PlacementContext {
        private final PlanetGround ground;

        VirtualContext(WorldGenLevel level, PlanetChunkGenerator generator, PlanetGround ground) {
            super(level, generator, Optional.empty());
            this.ground = ground;
        }

        @Override
        public int getMinGenY() {
            return ground.heights.getMinGenY();
        }

        @Override
        public int getGenDepth() {
            return ground.heights.getGenDepth();
        }

        @Override
        public int getMinY() {
            return ground.heights.getMinGenY();
        }

//? if >=26.3 {

        @Override
        public int seaLevel() {
            return ground.heights.seaLevel();
        }

//?}
    }
    //?}
}
