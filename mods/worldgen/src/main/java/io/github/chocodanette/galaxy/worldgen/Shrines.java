package io.github.chocodanette.galaxy.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityField;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/**
 * Small structures built on top of planets.
 * <ul>
 * <li>An <b>End gate</b> stands on top of a few overworld planets far from the spawn: a ring of
 * twelve end portal frames, a few of them already holding an eye. Fill the rest with eyes of
 * ender to open a portal to the End. Thrown eyes of ender fly toward the nearest gate.</li>
 * <li>The <b>return portal</b> sits on the End's arrival planet, next to where players arrive:
 * jump in to go home to the overworld.</li>
 * <li>An <b>Ember shrine</b> stands on top of many Nether Ember planets: a nether brick platform with a
 * blaze spawner (blaze rods), nether wart growing in soul sand, and a chest of Nether loot
 * (quartz, glowstone, ghast tears, and with luck a wither skeleton skull or a netherite
 * upgrade template). Ember planets also hold quartz, nether gold and glowstone in their rock,
 * and ancient debris in their core.</li>
 * <li>A <b>Void shrine</b> stands on top of many End Void planets: a purpur platform guarded by
 * shulkers, with a chest of End loot (ender pearls, chorus, dragon's breath, and sometimes an
 * elytra). Chorus plants grow on the top of Void and chorus planets.</li>
 * </ul>
 * Everything is built on the planet's top face, where planet "down" is the normal down, so
 * spawners, nether wart and chorus behave as in vanilla.
 */
public final class Shrines {
    private Shrines() {
    }

    public enum Kind {
        EMBER, VOID, GATE, RETURN
    }

    /** Smallest planet (half size or radius) with room for a shrine on top. */
    static final double MIN_RADIUS = 8.0;
    /** Share of big enough Ember planets that get a shrine. */
    static final double EMBER_SHRINE_CHANCE = 0.6;
    /** Share of big enough Void planets that get a shrine. */
    static final double VOID_SHRINE_CHANCE = 0.4;
    /** Share of big enough overworld planets far from the spawn that carry an End gate. */
    static final double GATE_CHANCE = 0.015;
    /** No End gate this close to the spawn, across (in blocks): the End takes a journey. */
    static final double GATE_MIN_DISTANCE = 1000.0;
    /** Half width of a shrine's platform: 5 by 5 blocks. */
    static final int HALF = 2;
    /** Half width of an End gate's platform: 7 by 7 blocks around the 5 by 5 ring of frames. */
    static final int GATE_HALF = 3;
    /** How far the End's return portal sits from the arrival spot (the top middle of the planet). */
    static final int RETURN_OFFSET = 5;
    /** Share of an End gate's frames that already hold an eye (as in vanilla strongholds). */
    static final double GATE_EYE_CHANCE = 0.1;
    /** Air kept above the platform. */
    private static final int HEADROOM = 4;

    public static final ResourceKey<LootTable> EMBER_LOOT = loot("chests/ember_shrine");
    public static final ResourceKey<LootTable> VOID_LOOT = loot("chests/void_shrine");

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(GalaxyWorldgen.MODID, path));
    }

    /** Shrines sit on a face: only on balls, cubes and rounded cubes. */
    private static boolean isSolidShape(Planet planet) {
        return switch (planet.shape()) {
            case SPHERE, CUBE, ROUNDED_CUBE -> true;
            default -> false;
        };
    }

    /** The kind of shrine on this planet, or null for none. Depends only on the planet. */
    public static Kind of(Planet planet) {
        if (!isSolidShape(planet) || planet.radius() < MIN_RADIUS) {
            return null;
        }
        if (isArrival(planet)) {
            // The End's arrival planet has the way home; the other arrival planets stay plain.
            return planet.theme().realm() == Realm.END ? Kind.RETURN : null;
        }
        if (planet.theme() == PlanetTheme.VOID
                && Hashing.unit(planet.seed() ^ 0x5A1E5A1E5L, 0, 0, 0) < VOID_SHRINE_CHANCE) {
            return Kind.VOID;
        }
        if (isGate(planet)) {
            return Kind.GATE;
        }
        if (planet.theme() == PlanetTheme.EMBER
                && Hashing.unit(planet.seed() ^ 0x5A1E5A1E5L, 0, 0, 0) < EMBER_SHRINE_CHANCE) {
            return Kind.EMBER;
        }
        return null;
    }

    /** The spawn planet, where everyone starts, stays peaceful. */
    private static boolean isArrival(Planet planet) {
        return GalaxyLayout.isArrival(planet);
    }

    /** Whether this overworld planet carries an End gate: rare, and only far from the spawn. */
    private static boolean isGate(Planet planet) {
        if (planet.theme().realm() != Realm.OVERWORLD || planet.hasSea() || planet.isGiant()) {
            return false;
        }
        Vec3 c = planet.center();
        if (Math.hypot(c.x, c.z) < GATE_MIN_DISTANCE) {
            return false;
        }
        return Hashing.unit(planet.seed() ^ 0x6A7E6A7EL, 0, 0, 0) < GATE_CHANCE;
    }

    /** The middle of the shrine's platform: the ground block on top of the planet. */
    static BlockPos platformCenter(Planet planet) {
        int x = (int) Math.floor(planet.center().x);
        int z = (int) Math.floor(planet.center().z);
        if (of(planet) == Kind.RETURN) {
            // Beside the arrival spot, not under it.
            x += RETURN_OFFSET;
        }
        return new BlockPos(x, planet.topY(x, z), z);
    }

    /**
     * Builds the shrines and chorus groves that belong to this chunk. A shrine is built by
     * the chunk holding its middle (it may reach a couple of blocks into the next chunk,
     * which world generation allows).
     */
    static void decorate(WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX();
        int minZ = pos.getMinBlockZ();
        int maxX = pos.getMaxBlockX();
        int maxZ = pos.getMaxBlockZ();
        Galaxy galaxy = Galaxy.of(level.getLevel());
        if (galaxy == null) {
            return;
        }
        for (Planet planet : GalaxyLayout.planetsTouching(galaxy, minX, minZ, maxX, maxZ)) {
            if (planet.theme().chorusChance() > 0.0) {
                growChorus(level, planet, minX, minZ, maxX, maxZ);
            }
            Kind kind = of(planet);
            if (kind == null) {
                continue;
            }
            BlockPos center = platformCenter(planet);
            if (center.getX() < minX || center.getX() > maxX || center.getZ() < minZ || center.getZ() > maxZ) {
                continue;
            }
            RandomSource random = RandomSource.create(planet.seed() ^ 0x5B1E5L);
            switch (kind) {
                case EMBER -> buildEmber(level, center, random);
                case VOID -> buildVoid(level, center, random);
                case GATE -> buildGate(level, center, random);
                case RETURN -> buildReturn(level, center);
            }
        }
    }

    private static void platform(WorldGenLevel level, BlockPos center, Block floor) {
        platform(level, center, floor, HALF);
    }

    private static void platform(WorldGenLevel level, BlockPos center, Block floor, int half) {
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                set(level, center.offset(dx, 0, dz), floor.defaultBlockState());
                // Fill dips under the platform, so it never floats over a hollow in the hills.
                for (int dy = 1; dy <= 3; dy++) {
                    BlockPos below = center.offset(dx, -dy, dz);
                    if (level.getBlockState(below).canBeReplaced()) {
                        set(level, below, floor.defaultBlockState());
                    }
                }
                for (int dy = 1; dy <= HEADROOM; dy++) {
                    set(level, center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private static void buildEmber(WorldGenLevel level, BlockPos center, RandomSource random) {
        platform(level, center, Blocks.NETHER_BRICKS);
        for (int sx : new int[] {-HALF, HALF}) {
            for (int sz : new int[] {-HALF, HALF}) {
                set(level, center.offset(sx, 1, sz), Blocks.NETHER_BRICK_FENCE.defaultBlockState());
                set(level, center.offset(sx, 2, sz), Blocks.NETHER_BRICK_FENCE.defaultBlockState());
                set(level, center.offset(sx, 3, sz), Blocks.NETHER_BRICK_SLAB.defaultBlockState());
            }
        }
        // A small nether wart patch, ripe, so it can be picked and replanted.
        for (int dx : new int[] {-1, 1}) {
            BlockPos soil = center.offset(dx, 0, 1);
            set(level, soil, Blocks.SOUL_SAND.defaultBlockState());
            set(level, soil.above(), Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
        }
        BlockPos spawner = center.above();
        set(level, spawner, Blocks.SPAWNER.defaultBlockState());
        if (level.getBlockEntity(spawner) instanceof SpawnerBlockEntity spawnerEntity) {
            spawnerEntity.setEntityId(EntityTypes.BLAZE, random);
        }
        chest(level, center.offset(0, 1, -1), Direction.SOUTH, EMBER_LOOT, random);
    }

    private static void buildVoid(WorldGenLevel level, BlockPos center, RandomSource random) {
        platform(level, center, Blocks.PURPUR_BLOCK);
        for (int sx : new int[] {-HALF, HALF}) {
            for (int sz : new int[] {-HALF, HALF}) {
                set(level, center.offset(sx, 1, sz), Blocks.PURPUR_PILLAR.defaultBlockState());
                set(level, center.offset(sx, 2, sz), Blocks.PURPUR_PILLAR.defaultBlockState());
                set(level, center.offset(sx, 3, sz),
                        Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
            }
        }
        chest(level, center.above(), Direction.SOUTH, VOID_LOOT, random);
        // Shulkers guard the chest from two sides.
        for (int dx : new int[] {-HALF, HALF}) {
            Shulker shulker = EntityTypes.SHULKER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (shulker != null) {
                BlockPos at = center.offset(dx, 1, 0);
                shulker.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
                shulker.setPersistenceRequired();
                level.addFreshEntity(shulker);
            }
        }
    }

    /**
     * An End gate: a stone brick platform with a ring of twelve end portal frames facing its
     * middle, like a stronghold's portal room. Mossy pillars stand at the corners.
     */
    private static void buildGate(WorldGenLevel level, BlockPos center, RandomSource random) {
        platform(level, center, Blocks.STONE_BRICKS, GATE_HALF);
        for (int dx = -GATE_HALF; dx <= GATE_HALF; dx++) {
            for (int dz = -GATE_HALF; dz <= GATE_HALF; dz++) {
                if (random.nextInt(4) == 0) {
                    set(level, center.offset(dx, 0, dz), random.nextBoolean()
                            ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                            : Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
                }
            }
        }
        for (int sx : new int[] {-GATE_HALF, GATE_HALF}) {
            for (int sz : new int[] {-GATE_HALF, GATE_HALF}) {
                set(level, center.offset(sx, 1, sz), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                set(level, center.offset(sx, 2, sz), Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
        }
        for (int a = -1; a <= 1; a++) {
            frame(level, center.offset(a, 1, -2), Direction.SOUTH, random);
            frame(level, center.offset(a, 1, 2), Direction.NORTH, random);
            frame(level, center.offset(-2, 1, a), Direction.EAST, random);
            frame(level, center.offset(2, 1, a), Direction.WEST, random);
        }
    }

    private static void frame(WorldGenLevel level, BlockPos pos, Direction facing, RandomSource random) {
        set(level, pos, Blocks.END_PORTAL_FRAME.defaultBlockState()
                .setValue(EndPortalFrameBlock.FACING, facing)
                .setValue(EndPortalFrameBlock.HAS_EYE, random.nextDouble() < GATE_EYE_CHANCE));
    }

    /**
     * The way home from the End: a pool of end portal in a bedrock rim, sunk into the top of
     * the arrival planet. Jumping in takes you back to the overworld, to your bed or the spawn.
     */
    private static void buildReturn(WorldGenLevel level, BlockPos center) {
        platform(level, center, Blocks.BEDROCK);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, center.offset(dx, -1, dz), Blocks.BEDROCK.defaultBlockState());
                set(level, center.offset(dx, 0, dz), Blocks.END_PORTAL.defaultBlockState());
            }
        }
    }

    private static void chest(WorldGenLevel level, BlockPos pos, Direction facing, ResourceKey<LootTable> loot,
            RandomSource random) {
        set(level, pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
    }

    /** Chorus plants on the top face of an End planet, grown the way the End grows them. */
    /** How far around a chorus spot the planet's up must stay the same (so the plant never crosses a bevel). */
    private static final int CHORUS_ROOM = 4;
    /** How high a chorus plant can grow, for the same check. */
    private static final int CHORUS_HEIGHT = 10;

    /**
     * Grows chorus plants on every side of an End planet. Each plant grows away from its own
     * ground: the vanilla growth code runs turned (see {@code TurnedAttach.enter}), so its
     * "above" and "north" follow the face it stands on. Spots near a bevel are skipped, so a
     * whole plant always stands on one face.
     */
    private static void growChorus(WorldGenLevel level, Planet planet, int minX, int minZ, int maxX, int maxZ) {
        BlockPos shrine = of(planet) != null ? platformCenter(planet) : null;
        Vec3 center = planet.center();
        int minY = Math.max(level.getMinY(), (int) Math.floor(center.y - planet.reach()));
        int maxY = Math.min(level.getMaxY() - 1, (int) Math.ceil(center.y + planet.reach()));
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    if (Hashing.unit(planet.seed() ^ 0xC40205L, x, y, z) >= planet.theme().chorusChance()) {
                        continue;
                    }
                    BlockPos spot = new BlockPos(x, y, z);
                    if (shrine != null && spot.distChessboard(shrine) <= HALF + 3) {
                        continue;
                    }
                    Direction up = planet.upAt(x, y, z);
                    if (isArrival(planet) && up == Direction.UP
                            && Math.abs(x - center.x) <= 4 && Math.abs(z - center.z) <= 4) {
                        // Where players arrive in the End stays clear.
                        continue;
                    }
                    if (!level.getBlockState(spot).isAir() || !level.getBlockState(spot.relative(up.getOpposite())).is(Blocks.END_STONE)
                            || !oneFace(planet, spot, up)) {
                        continue;
                    }
                    RandomSource random = RandomSource.create(planet.seed() ^ ((long) x * 31L + z) ^ ((long) y << 40));
                    Object running = TurnedAttach.enter(level, up.getOpposite());
                    try {
                        ChorusFlowerBlock.generatePlant(level, spot, random, 8);
                    } finally {
                        TurnedAttach.leave(running);
                    }
                }
            }
        }
    }

    /** True when the planet's up is the same all around (and above) a spot, so a plant there stays on one face. */
    private static boolean oneFace(Planet planet, BlockPos spot, Direction up) {
        for (Direction side : Direction.values()) {
            if (side.getAxis() == up.getAxis()) {
                continue;
            }
            for (int h : new int[] {0, CHORUS_HEIGHT}) {
                BlockPos check = spot.relative(side, CHORUS_ROOM).relative(up, h);
                if (planet.upAt(check.getX(), check.getY(), check.getZ()) != up) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }
}
