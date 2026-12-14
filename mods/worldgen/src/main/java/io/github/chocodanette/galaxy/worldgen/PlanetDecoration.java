package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.SpringFeature;
//? if >=26.3 {
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
//?}
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.phys.Vec3;

/**
 * Grows each planet's biome plants on all six of its sides: flowers, grass, sugar cane,
 * pumpkins, berry bushes, trees, and whatever other mods add to that biome (Farmer's Delight's
 * wild crops, for example). Vanilla only knows how to decorate ground that faces up, so each
 * side is decorated through a {@link TurnedGenLevel} in which that side faces up.
 *
 * The biome's lakes step runs first (vanilla's lava lakes, on the surface and underground),
 * then its plant step (vanilla's "vegetal decoration"), then its top layer step (snow and ice
 * on cold biomes). Ores come from the biome too, but go inside the planet (see
 * {@link PlanetOres}); the planets have their own caves. Springs are left out: the
 * Nether puts its lava springs in the plant step, and they'd pour lava down the planets.
 *
 * Each side of a planet is cut into 16x16 tiles that line up with the chunk grid, and each
 * tile is decorated once, by the chunk its ground is in. A chunk owns the top and bottom of the
 * planets in its column, and the tiles of their other sides whose ground lies inside it.
 */
final class PlanetDecoration {
    /** The steps of the biome's features that run on each side, in vanilla's order. */
    private static final int[] STEPS = {GenerationStep.Decoration.LAKES.ordinal(),
            GenerationStep.Decoration.VEGETAL_DECORATION.ordinal(),
            GenerationStep.Decoration.TOP_LAYER_MODIFICATION.ordinal()};

    /** One feature of a biome, with its step and its place in that step (for its random seed). */
    record Step(PlacedFeature feature, int step, int index) {
    }
    private static final int TILE = 16;
    /** Points of a tile tried, middle first, to find where its ground is. */
    private static final int[][] SAMPLES = {{8, 8}, {3, 3}, {12, 3}, {3, 12}, {12, 12}};

    /** Features that already failed once, so the log tells about each only once. */
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private PlanetDecoration() {
    }

    static void decorate(WorldGenLevel level, ChunkAccess chunk, PlanetChunkGenerator generator, Galaxy galaxy) {
        if (!(level instanceof WorldGenRegion region)) {
            return;
        }
        ChunkPos pos = chunk.getPos();
        List<Planet> planets = GalaxyLayout.planetsTouching(galaxy, pos.getMinBlockX(), pos.getMinBlockZ(),
                pos.getMaxBlockX(), pos.getMaxBlockZ());
        if (planets.isEmpty()) {
            return;
        }
        PlanetBiomeSource biomes = generator.planetBiomes();
        biomes.setSeed(level.getSeed());
        for (Planet planet : planets) {
            if (planet.isGateway()) {
                continue;
            }
            Holder<Biome> biome = biomes.biomeOf(planet);
            List<Step> features = featuresOf(generator, biome);
            if (features.isEmpty()) {
                continue;
            }
            for (Direction up : Direction.values()) {
                for (BlockPos tile : tiles(planet, up, pos, level)) {
                    decorateTile(region, generator, planet, biome, up, tile, features);
                }
            }
        }
        region.setCurrentlyGenerating(null);
    }

    /** The lake, plant and top layer features of a biome, in order, leaving out springs. */
    static List<Step> featuresOf(ChunkGenerator generator, Holder<Biome> biome) {
        List<HolderSet<PlacedFeature>> steps = generator.getBiomeGenerationSettings(biome).features();
        List<Step> features = new ArrayList<>();
        for (int step : STEPS) {
            if (step >= steps.size()) {
                continue;
            }
            int index = 0;
            for (Holder<PlacedFeature> holder : steps.get(step)) {
                PlacedFeature feature = holder.value();
                int i = index++;
                //? if >=26.3 {
                if (feature.getFeatures().anyMatch(f -> f.value() instanceof SpringFeature)) {
                //?} else {
                /*if (feature.getFeatures().anyMatch(f -> f.value().feature() instanceof SpringFeature)) {
                *///?}
                    continue;
                }
                features.add(new Step(feature, step, i));
            }
        }
        return features;
    }

    /**
     * The tiles of one side of a planet that this chunk decorates, each as the corner of its
     * 16x16 square in the turned view (the y is the world's bottom, as vanilla's).
     */
    static List<BlockPos> tiles(Planet planet, Direction up, ChunkPos chunk, WorldGenLevel level) {
        Vec3 c = planet.center();
        BlockPos origin = BlockPos.containing(c.x, c.y, c.z);
        double extent = planet.extent() + 1.0;
        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        List<BlockPos> tiles = new ArrayList<>();
        Direction.Axis axis = up.getAxis();
        if (axis == Direction.Axis.Y) {
            // The chunk's column is the tile, top or bottom.
            if (anySurface(planet, up, minX, origin.getY(), minZ)) {
                tiles.add(corner(origin, up, new BlockPos(minX, origin.getY(), minZ), level));
            }
            return tiles;
        }
        // A side: tiles run along the chunk's other horizontal axis and every 16 blocks of height.
        int lowY = Math.floorDiv((int) Math.floor(c.y - extent), TILE) * TILE;
        int highY = (int) Math.floor(c.y + extent);
        for (int tileY = lowY; tileY <= highY; tileY += TILE) {
            int x = axis == Direction.Axis.X ? origin.getX() : minX;
            int z = axis == Direction.Axis.Z ? origin.getZ() : minZ;
            Integer ground = null;
            for (int[] sample : SAMPLES) {
                ground = surface(planet, up, x, tileY, z, sample[0], sample[1]);
                if (ground != null) {
                    break;
                }
            }
            if (ground == null) {
                continue;
            }
            // The chunk whose x (or z) range holds the ground decorates this tile.
            int own = axis == Direction.Axis.X ? minX : minZ;
            if (ground < own || ground >= own + TILE) {
                continue;
            }
            BlockPos corner = axis == Direction.Axis.X
                    ? new BlockPos(ground, tileY, minZ)
                    : new BlockPos(minX, tileY, ground);
            tiles.add(corner(origin, up, corner, level));
        }
        return tiles;
    }

    private static boolean anySurface(Planet planet, Direction up, int x, int y, int z) {
        for (int[] sample : SAMPLES) {
            if (surface(planet, up, x, y, z, sample[0], sample[1]) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where the planet's ground is along a line toward its middle from the {@code up} side,
     * through a point of a tile: the coordinate along {@code up}'s axis, or null if the line
     * misses. The tile's corner is (x, y, z); a and b step along the tile's two other axes.
     */
    static Integer surface(Planet planet, Direction up, int x, int y, int z, int a, int b) {
        Vec3 c = planet.center();
        int px = x;
        int py = y;
        int pz = z;
        switch (up.getAxis()) {
            case X -> {
                py += a;
                pz += b;
            }
            case Y -> {
                px += a;
                pz += b;
            }
            case Z -> {
                px += a;
                py += b;
            }
        }
        int start = (int) Math.ceil(planet.extent()) + 1;
        int sx = up.getStepX();
        int sy = up.getStepY();
        int sz = up.getStepZ();
        int cx = (int) Math.floor(c.x);
        int cy = (int) Math.floor(c.y);
        int cz = (int) Math.floor(c.z);
        for (int d = start; d >= 0; d--) {
            int bx = sx != 0 ? cx + sx * d : px;
            int by = sy != 0 ? cy + sy * d : py;
            int bz = sz != 0 ? cz + sz * d : pz;
            if (planet.materialAt(bx, by, bz) != null || planet.liquidAt(bx, by, bz)) {
                return switch (up.getAxis()) {
                    case X -> bx;
                    case Y -> by;
                    case Z -> bz;
                };
            }
        }
        return null;
    }

    /** The corner of a real tile, as the corner of its square in the turned view. */
    private static BlockPos corner(BlockPos origin, Direction up, BlockPos realCorner, WorldGenLevel level) {
        // The tile's far corner too: the view may flip an axis, so the smaller of the two wins.
        BlockPos farCorner = switch (up.getAxis()) {
            case X -> realCorner.offset(0, TILE - 1, TILE - 1);
            case Y -> realCorner.offset(TILE - 1, 0, TILE - 1);
            case Z -> realCorner.offset(TILE - 1, TILE - 1, 0);
        };
        BlockPos a = TurnedGenLevel.local(up.getOpposite(), origin, realCorner);
        BlockPos b = TurnedGenLevel.local(up.getOpposite(), origin, farCorner);
        return new BlockPos(Math.min(a.getX(), b.getX()), level.getMinY(), Math.min(a.getZ(), b.getZ()));
    }

    private static void decorateTile(WorldGenRegion region, PlanetChunkGenerator generator, Planet planet,
            Holder<Biome> biome, Direction up, BlockPos corner, List<Step> features) {
        BlockPos clearing = null;
        if (up == Direction.UP) {
            Vec3 landing = planet.landingSpot();
            clearing = BlockPos.containing(landing.x, landing.y, landing.z);
        }
        TurnedGenLevel view = new TurnedGenLevel(region, planet, biome, up, clearing);
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        long seed = region.getSeed() ^ planet.seed() ^ (0x9E3779B97F4A7C15L * (up.ordinal() + 1));
        long decorationSeed = random.setDecorationSeed(seed, corner.getX(), corner.getZ());
        //? if >=26.3 {
        FeaturePlacer placer = new FeaturePlacer(view, generator);
        //?}
        var registry = region.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        view.placing(() -> {
            for (Step step : features) {
                PlacedFeature feature = step.feature();
                random.setFeatureSeed(decorationSeed, step.index(), step.step());
                Supplier<String> name = () -> registry.getResourceKey(feature).map(Object::toString).orElseGet(feature::toString);
                region.setCurrentlyGenerating(() -> name.get() + " on planet side " + up);
                try {
                    //? if >=26.3 {
                    placer.placeWithBiomeCheck(feature, random, corner);
                    //?} else {
                    /*feature.placeWithBiomeCheck(view, generator, random, corner);
                    *///?}
                } catch (RuntimeException e) {
                    // A feature that can't cope with a turned world (from another mod, say) is
                    // skipped on that side, instead of stopping the whole chunk.
                    if (FAILED.add(name.get())) {
                        GalaxyWorldgen.LOGGER.warn("Feature {} failed on a planet's {} side; skipping it there", name.get(), up, e);
                    }
                }
            }
        });
    }
}
