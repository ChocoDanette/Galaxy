package io.github.chocodanette.galaxy.worldgen;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
//? if >=26.3 {
import net.minecraft.world.attribute.EnvironmentAttributes;
//?}
import net.minecraft.world.level.biome.Biome;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityMath;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Which mobs live on a planet: those of its biome, like vanilla (cows and sheep on plains,
 * wolves in taigas, mooshrooms on mushroom fields, piglins in crimson forests, and the mobs
 * other mods add to a biome). Monsters only appear where it is dark (caves, inside hollow
 * planets, under roofs), like vanilla; the Nether and the End have no daylight, so their
 * monsters come out everywhere. Also the herds a planet starts with.
 *
 * Each mob's own vanilla rule still decides the exact spot (rabbits need sand, snow or grass,
 * goats stone or gravel and so on); the Gravity mod makes those rules look at the planet's
 * ground instead of world "down".
 */
final class PlanetMobs {
    /** Share of chunks that start with a herd on each planet's surface (vanilla: 10% per chunk, but a planet only covers a few chunks). */
    static final float HERD_CHANCE = 0.35F;

    private PlanetMobs() {
    }

    /**
     * The mobs that may spawn on a planet of this biome, for one category: the biome's own
     * list, vanilla's plus whatever other mods add to it.
     */
    static WeightedList<MobSpawnSettings.SpawnerData> mobsFor(Holder<Biome> biome, MobCategory category) {
        //? if >=26.3 {
        return biome.value().getModifiedEnvironmentAttributes()
                .applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY)
                .getMobsToSpawn(category);
        //?} else {
        /*return biome.value().getMobSettings().getMobs(category);
        *///?}
    }

    /** The planet whose ground (or the air just around it) holds this block, or null in open space. */
    static @Nullable Planet planetAt(Galaxy galaxy, BlockPos pos) {
        Planet best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Planet planet : GalaxyLayout.planetsTouching(galaxy, pos.getX(), pos.getZ(), pos.getX(), pos.getZ())) {
            Vec3 c = planet.center();
            double reach = planet.extent() + 4.0;
            double dx = Math.abs(pos.getX() + 0.5 - c.x);
            double dy = Math.abs(pos.getY() + 0.5 - c.y);
            double dz = Math.abs(pos.getZ() + 0.5 - c.z);
            if (Math.max(dx, Math.max(dy, dz)) > reach) {
                continue;
            }
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = planet;
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- herds at world creation

    /**
     * Like vanilla's animals at world creation: now and then a chunk gets a herd on the
     * surface of a planet that passes through it, on whichever side of the planet that is.
     */
    static void spawnHerds(WorldGenRegion region, Galaxy galaxy, PlanetBiomeSource biomes) {
        ChunkPos chunk = region.getCenter();
        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        RandomSource random = RandomSource.create(galaxy.seed() ^ chunk.pack() * 0x5DEECE66DL);
        for (Planet planet : GalaxyLayout.planetsTouching(galaxy, minX, minZ, minX + 15, minZ + 15)) {
            // Herds are farm and wild animals; the Nether's striders find their own way onto lava.
            if (planet.isGateway() || planet.kind().realm() != Realm.OVERWORLD || random.nextFloat() >= HERD_CHANCE) {
                continue;
            }
            WeightedList<MobSpawnSettings.SpawnerData> animals = mobsFor(biomes.biomeOf(planet), MobCategory.CREATURE);
            var picked = animals.getRandom(random);
            if (picked.isEmpty()) {
                continue;
            }
            BlockPos start = surfaceSpot(region, planet, minX + random.nextInt(16), minZ + random.nextInt(16), random);
            if (start == null) {
                continue;
            }
            spawnHerd(region, planet, picked.get(), start, random);
        }
    }

    private static void spawnHerd(WorldGenRegion region, Planet planet, MobSpawnSettings.SpawnerData data,
            BlockPos start, RandomSource random) {
        //? if >=26.3 {
        int count = data.count().sample(random);
        //?} else {
        /*int count = data.minCount() + random.nextInt(1 + data.maxCount() - data.minCount());
        *///?}
        SpawnGroupData group = null;
        Direction down = downAt(planet, start);
        for (int i = 0; i < count; i++) {
            BlockPos spot = i == 0 ? start
                    : PlanetBlockUp.offset(start, down, random.nextInt(9) - 4, 0, random.nextInt(9) - 4);
            spot = settle(region, spot, down, 3);
            if (spot == null || !region.getCenter().equals(ChunkPos.containing(spot))) {
                continue;
            }
            if (!(data.type().create(region.getLevel(), EntitySpawnReason.CHUNK_GENERATION) instanceof Mob mob)) {
                return;
            }
            Vec3 feet = Vec3.atCenterOf(spot).add(down.getUnitVec3().scale(0.5));
            mob.snapTo(feet.x, feet.y, feet.z, random.nextFloat() * 360.0F, 0.0F);
            DifficultyInstance difficulty = region.getCurrentDifficultyAt(spot);
            group = mob.finalizeSpawn(region, difficulty, EntitySpawnReason.CHUNK_GENERATION, group);
            region.addFreshEntityWithPassengers(mob);
        }
    }

    /**
     * A spot on the planet's surface (open to space, with the planet's top block under it)
     * near this column of the chunk, on any side of the planet, or null.
     */
    private static @Nullable BlockPos surfaceSpot(WorldGenRegion region, Planet planet, int x, int z, RandomSource random) {
        Vec3 c = planet.center();
        double extent = planet.extent();
        for (int attempt = 0; attempt < 24; attempt++) {
            int y = (int) Math.floor(c.y + (random.nextDouble() * 2.0 - 1.0) * extent);
            BlockPos guess = new BlockPos(x, y, z);
            if (planet.coversSky(x, y, z)) {
                continue;
            }
            BlockPos spot = settle(region, guess, downAt(planet, guess), (int) Math.ceil(extent));
            if (spot != null && !planet.coversSky(spot.getX(), spot.getY(), spot.getZ())) {
                return spot;
            }
        }
        return null;
    }

    /**
     * Moves a spot along {@code down} until it is in an open block with solid ground under
     * it and room above. Null when there is none within {@code limit} blocks, or the search
     * leaves the chunk being generated.
     */
    private static @Nullable BlockPos settle(WorldGenRegion region, BlockPos from, Direction down, int limit) {
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i <= limit * 2; i++) {
            if (!inRegion(region, pos) || !inRegion(region, pos.relative(down))) {
                return null;
            }
            BlockState here = region.getBlockState(pos);
            if (here.isSolid() || !here.getFluidState().isEmpty()) {
                if (i >= limit) {
                    return null;
                }
                pos.move(down.getOpposite());
                continue;
            }
            BlockState under = region.getBlockState(pos.relative(down));
            if (under.isSolid()) {
                BlockPos head = pos.relative(down.getOpposite());
                if (!inRegion(region, head) || region.getBlockState(head).isSolid()) {
                    return null;
                }
                return pos.immutable();
            }
            pos.move(down);
        }
        return null;
    }

    private static boolean inRegion(WorldGenRegion region, BlockPos pos) {
        // Only the chunk being filled: its neighbours may not be finished yet at this step.
        ChunkPos center = region.getCenter();
        return (pos.getX() >> 4) == center.x() && (pos.getZ() >> 4) == center.z()
                && pos.getY() > region.getMinY() && pos.getY() < region.getMaxY();
    }

    /** Which way is down at a block of this planet. */
    private static Direction downAt(Planet planet, BlockPos pos) {
        Vec3 down = GravityMath.downDirection(planet.gravityField(), Vec3.atCenterOf(pos), new Vec3(0, -1, 0));
        return Direction.getApproximateNearest(down.x, down.y, down.z);
    }
}
