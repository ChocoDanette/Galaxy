package io.github.chocodanette.galaxy.worldgen;

import java.util.EnumMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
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
 * Which vanilla mobs live on which kind of planet, and the herds a planet starts with.
 *
 * The lists copy the vanilla biome a theme looks like: green planets have the farm animals
 * of the plains, snowy ones foxes, rabbits and wolves, mushroom planets mooshrooms and no
 * monsters at all. Monsters only appear where it is dark (caves, inside hollow planets, under
 * roofs), like vanilla. Nether planets copy the Nether's biomes (piglins and hoglins on
 * crimson planets, endermen on warped ones, skeletons and ghasts on soul planets, magma cubes
 * and ghasts on Ember planets, striders on lava), and End planets have endermen. The Nether
 * and the End have no daylight, so their monsters come out everywhere, like in vanilla.
 *
 * Each mob's own vanilla rule still decides the exact spot (rabbits need sand, snow or grass,
 * goats stone or gravel and so on); the Gravity mod makes those rules look at the planet's
 * ground instead of world "down".
 */
final class PlanetMobs {
    /** Share of chunks that start with a herd on each planet's surface (vanilla: 10% per chunk, but a planet only covers a few chunks). */
    static final float HERD_CHANCE = 0.35F;

    private static final Map<PlanetTheme, Map<MobCategory, WeightedList<MobSpawnSettings.SpawnerData>>> LISTS =
            new EnumMap<>(PlanetTheme.class);

    private PlanetMobs() {
    }

    private static MobSpawnSettings.SpawnerData mob(EntityType<?> type, int min, int max) {
        return new MobSpawnSettings.SpawnerData(type, UniformInt.of(min, max));
    }

    private static WeightedList<MobSpawnSettings.SpawnerData> one(MobSpawnSettings.SpawnerData data, int weight) {
        return WeightedList.<MobSpawnSettings.SpawnerData>builder().add(data, weight).build();
    }

    private static WeightedList.Builder<MobSpawnSettings.SpawnerData> caveMonsters() {
        return WeightedList.<MobSpawnSettings.SpawnerData>builder()
                .add(mob(EntityTypes.SPIDER, 1, 4), 100)
                .add(mob(EntityTypes.ZOMBIE, 1, 4), 95)
                .add(mob(EntityTypes.ZOMBIE_VILLAGER, 1, 1), 5)
                .add(mob(EntityTypes.SKELETON, 1, 4), 100)
                .add(mob(EntityTypes.CREEPER, 1, 4), 100)
                .add(mob(EntityTypes.ENDERMAN, 1, 4), 10)
                .add(mob(EntityTypes.WITCH, 1, 1), 5);
    }

    private static WeightedList.Builder<MobSpawnSettings.SpawnerData> farmAnimals() {
        return WeightedList.<MobSpawnSettings.SpawnerData>builder()
                .add(mob(EntityTypes.SHEEP, 2, 4), 12)
                .add(mob(EntityTypes.PIG, 2, 4), 10)
                .add(mob(EntityTypes.CHICKEN, 2, 4), 10)
                .add(mob(EntityTypes.COW, 2, 4), 8)
                .add(mob(EntityTypes.HORSE, 2, 3), 3);
    }

    private static WeightedList<MobSpawnSettings.SpawnerData> bats() {
        return one(mob(EntityTypes.BAT, 4, 8), 10);
    }

    private static WeightedList<MobSpawnSettings.SpawnerData> seaCreatures() {
        return WeightedList.<MobSpawnSettings.SpawnerData>builder()
                .add(mob(EntityTypes.SQUID, 1, 4), 4)
                .add(mob(EntityTypes.DOLPHIN, 1, 2), 1)
                .build();
    }

    private static WeightedList<MobSpawnSettings.SpawnerData> fish() {
        return WeightedList.<MobSpawnSettings.SpawnerData>builder()
                .add(mob(EntityTypes.COD, 3, 6), 15)
                .add(mob(EntityTypes.TROPICAL_FISH, 4, 8), 10)
                .add(mob(EntityTypes.PUFFERFISH, 1, 3), 2)
                .build();
    }

    private static Map<MobCategory, WeightedList<MobSpawnSettings.SpawnerData>> build(PlanetTheme theme) {
        Map<MobCategory, WeightedList<MobSpawnSettings.SpawnerData>> lists = new EnumMap<>(MobCategory.class);
        lists.put(MobCategory.MONSTER, switch (theme) {
            case FUNGAL -> WeightedList.of();
            case VOID, CHORUS -> one(mob(EntityTypes.ENDERMAN, 4, 4), 10);
            case CRIMSON -> WeightedList.<MobSpawnSettings.SpawnerData>builder()
                    .add(mob(EntityTypes.ZOMBIFIED_PIGLIN, 2, 4), 1)
                    .add(mob(EntityTypes.HOGLIN, 3, 4), 9)
                    .add(mob(EntityTypes.PIGLIN, 3, 4), 5)
                    .build();
            case WARPED -> one(mob(EntityTypes.ENDERMAN, 4, 4), 1);
            case SOUL -> WeightedList.<MobSpawnSettings.SpawnerData>builder()
                    .add(mob(EntityTypes.SKELETON, 5, 5), 20)
                    .add(mob(EntityTypes.GHAST, 4, 4), 50)
                    .add(mob(EntityTypes.ENDERMAN, 4, 4), 1)
                    .build();
            case EMBER -> WeightedList.<MobSpawnSettings.SpawnerData>builder()
                    .add(mob(EntityTypes.MAGMA_CUBE, 2, 5), 100)
                    .add(mob(EntityTypes.GHAST, 1, 1), 40)
                    // Their skulls summon the Wither; in vanilla they live in fortresses.
                    .add(mob(EntityTypes.WITHER_SKELETON, 1, 2), 8)
                    // Blaze rods for eyes of ender, even far from a blaze shrine's spawner.
                    .add(mob(EntityTypes.BLAZE, 1, 2), 10)
                    .build();
            case LAVA -> WeightedList.<MobSpawnSettings.SpawnerData>builder()
                    .add(mob(EntityTypes.ZOMBIFIED_PIGLIN, 2, 4), 60)
                    .add(mob(EntityTypes.MAGMA_CUBE, 2, 4), 100)
                    .add(mob(EntityTypes.GHAST, 1, 1), 20)
                    .build();
            default -> caveMonsters().build();
        });
        lists.put(MobCategory.CREATURE, switch (theme) {
            case VERDANT, OCEAN -> farmAnimals().build();
            case FROST -> WeightedList.<MobSpawnSettings.SpawnerData>builder()
                    .add(mob(EntityTypes.FOX, 2, 4), 8)
                    .add(mob(EntityTypes.RABBIT, 2, 3), 4)
                    .add(mob(EntityTypes.WOLF, 2, 4), 2)
                    .build();
            case DUNE -> one(mob(EntityTypes.RABBIT, 2, 3), 4);
            case ROCKY -> one(mob(EntityTypes.GOAT, 1, 3), 5);
            case CANYON -> one(mob(EntityTypes.ARMADILLO, 1, 2), 6);
            case FUNGAL -> one(mob(EntityTypes.MOOSHROOM, 2, 4), 8);
            // Striders walk on lava; the Nether's lava seas are where they live.
            case LAVA -> one(mob(EntityTypes.STRIDER, 1, 2), 60);
            default -> WeightedList.of();
        });
        lists.put(MobCategory.AMBIENT, theme.realm() == Realm.OVERWORLD ? bats() : WeightedList.of());
        boolean sea = theme == PlanetTheme.OCEAN || theme == PlanetTheme.WATER;
        lists.put(MobCategory.WATER_CREATURE, sea ? seaCreatures() : WeightedList.of());
        lists.put(MobCategory.WATER_AMBIENT, sea ? fish() : WeightedList.of());
        return lists;
    }

    /** The mobs that may spawn on a planet of this theme, for one category (empty when none). */
    static WeightedList<MobSpawnSettings.SpawnerData> mobsFor(PlanetTheme theme, MobCategory category) {
        Map<MobCategory, WeightedList<MobSpawnSettings.SpawnerData>> lists;
        synchronized (LISTS) {
            lists = LISTS.computeIfAbsent(theme, PlanetMobs::build);
        }
        return lists.getOrDefault(category, WeightedList.of());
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
    static void spawnHerds(WorldGenRegion region, Galaxy galaxy) {
        ChunkPos chunk = region.getCenter();
        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        RandomSource random = RandomSource.create(galaxy.seed() ^ chunk.pack() * 0x5DEECE66DL);
        for (Planet planet : GalaxyLayout.planetsTouching(galaxy, minX, minZ, minX + 15, minZ + 15)) {
            // Herds are farm and wild animals; the Nether's striders find their own way onto lava.
            if (planet.isGateway() || planet.theme().realm() != Realm.OVERWORLD || random.nextFloat() >= HERD_CHANCE) {
                continue;
            }
            WeightedList<MobSpawnSettings.SpawnerData> animals = mobsFor(planet.theme(), MobCategory.CREATURE);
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
        int count = data.count().sample(random);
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
