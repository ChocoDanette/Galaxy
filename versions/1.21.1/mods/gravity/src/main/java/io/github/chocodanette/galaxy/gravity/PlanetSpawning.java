package io.github.chocodanette.galaxy.gravity;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Natural mob spawning on planets.
 *
 * Vanilla picks a random height in a chunk column and walks a spawn group along world x and
 * z, then checks the block "below" (world y). On planets that almost never lands on ground
 * and never on a side or the underside. Here:
 * <ul>
 * <li>the first spot is a random point inside a planet, moved along that planet's "down" to
 *     the nearest floor (the surface, or a cave floor),</li>
 * <li>the rest of the group spreads out along that floor,</li>
 * <li>"below" and "above" in the spawn rules follow the planet (see the Spawn*Mixins), and</li>
 * <li>the mob is placed with its feet on that floor, already turned to stand on it.</li>
 * </ul>
 * Everything else stays vanilla: mob caps, despawning, light checks and each mob's own rules.
 */
public final class PlanetSpawning {
    /** How far a first spot may move along "down" (or "up" out of rock) to find a floor. */
    private static final int FLOOR_SEARCH = 32;
    /** How far a group member's spot may move along "down"/"up" to land on the same floor. */
    private static final int GROUP_SEARCH = 3;

    /** How far around a spawn spot {@link #crowded} counts mobs. */
    private static final double CROWD_RADIUS = 16.0;
    /** Monsters already that close that keep more from spawning (a planet is small: without it a cave fills up). */
    private static final int MONSTER_CROWD = 5;
    /** Animals already that close that keep more from spawning. */
    private static final int ANIMAL_CROWD = 6;

    private PlanetSpawning() {
    }

    /** The planets of a level when spawning there should follow them, else null. */
    public static @Nullable GravityWorld worldOf(BlockGetter level) {
        return level instanceof ServerLevel ? PlanetFluids.worldOf(level) : null;
    }

    /** The block "below" a spawn spot: toward its planet, or world down off planets. */
    public static BlockPos below(BlockGetter level, BlockPos pos) {
        GravityWorld world = worldOf(level);
        return world == null ? pos.below() : pos.relative(PlanetFluids.downAt(world, pos));
    }

    /** The block "above" a spawn spot: away from its planet, or world up off planets. */
    public static BlockPos above(BlockGetter level, BlockPos pos) {
        GravityWorld world = worldOf(level);
        return world == null ? pos.above() : pos.relative(PlanetFluids.downAt(world, pos).getOpposite());
    }

    /** Which way is "up" for a mob standing in this block: away from its planet, or world up off planets. */
    public static Direction upAt(BlockGetter level, BlockPos pos) {
        GravityWorld world = worldOf(level);
        return world == null ? Direction.UP : PlanetFluids.downAt(world, pos).getOpposite();
    }

    /** Which way is down for a spot on a planet, or null when it isn't on one (open space, a floating planet). */
    private static @Nullable Direction planetDown(GravityWorld world, BlockPos pos) {
        var pull = GravityMath.pull(world, Vec3.atCenterOf(pos), Double.NaN);
        if (pull.isEmpty() || !pull.get().inField() || pull.get().floating()) {
            return null;
        }
        return PlanetFluids.downAt(world, pos);
    }

    /**
     * For the natural spawner: a random spot on a floor of a planet that reaches into this
     * chunk column. Returns null to let vanilla choose (no planets in this level), and a spot
     * at the bottom of the world (which vanilla skips) when this try found nothing.
     */
    public static @Nullable BlockPos randomSpot(ServerLevel level, LevelChunk chunk) {
        GravityWorld world = worldOf(level);
        if (world == null) {
            return null;
        }
        RandomSource random = level.getRandom();
        int x = chunk.getPos().getMinBlockX() + random.nextInt(16);
        int z = chunk.getPos().getMinBlockZ() + random.nextInt(16);
        BlockPos nothing = new BlockPos(x, level.getMinBuildHeight(), z);

        // Planets whose ground can reach this column (hills included).
        GravityField picked = null;
        int seen = 0;
        for (GravityField field : world.fields()) {
            double reach = groundReach(field);
            if (Math.abs(x + 0.5 - field.center().x) <= reach && Math.abs(z + 0.5 - field.center().z) <= reach) {
                seen++;
                if (random.nextInt(seen) == 0) {
                    picked = field;
                }
            }
        }
        if (picked == null) {
            return nothing;
        }
        double reach = groundReach(picked);
        int y = Mth.floor(picked.center().y + (random.nextDouble() * 2.0 - 1.0) * reach);
        if (y <= level.getMinBuildHeight() || y >= level.getMaxBuildHeight() - 1) {
            return nothing;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        Direction down = planetDown(world, pos);
        if (down == null || !toFloor(level, pos, down, FLOOR_SEARCH)) {
            return nothing;
        }
        return pos.immutable();
    }

    /**
     * Whether a spot already has enough mobs of this kind around it. Vanilla only caps mobs
     * per player, spread over a big area; a planet near a player is small, so without this
     * every monster allowed near the player would end up on that one planet.
     */
    public static boolean crowded(ServerLevel level, net.minecraft.world.entity.MobCategory category, BlockPos pos) {
        int limit = switch (category) {
            case MONSTER -> MONSTER_CROWD;
            case CREATURE -> ANIMAL_CROWD;
            default -> Integer.MAX_VALUE;
        };
        if (limit == Integer.MAX_VALUE || worldOf(level) == null) {
            return false;
        }
        var area = new net.minecraft.world.phys.AABB(pos).inflate(CROWD_RADIUS);
        return level.getEntities((net.minecraft.world.entity.Entity) null, area,
                entity -> entity.getType().getCategory() == category).size() >= limit;
    }

    /** How far from its center a planet's ground can reach, hills included. */
    private static double groundReach(GravityField field) {
        return field.radius() * 1.3 + 3.0;
    }

    /**
     * Where the next mob of a spawn group tries to appear. Vanilla moves it along world x and
     * z from the group's first spot; on a planet's side or underside the same move goes along
     * that face instead, then settles onto the floor there.
     */
    public static BlockPos groupSpot(ServerLevel level, BlockPos start, int x, int y, int z) {
        GravityWorld world = worldOf(level);
        if (world == null) {
            return new BlockPos(x, y, z);
        }
        Direction down = PlanetFluids.downAt(world, start);
        if (down == Direction.DOWN) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
            return toFloor(level, pos, down, GROUP_SEARCH) ? pos.immutable() : new BlockPos(x, y, z);
        }
        BlockPos moved = PlanetBlockUp.offset(start, down, x - start.getX(), 0, z - start.getZ());
        BlockPos.MutableBlockPos pos = moved.mutable();
        return toFloor(level, pos, down, GROUP_SEARCH) ? pos.immutable() : moved;
    }

    /**
     * Where a mob spawned in this block puts its feet: on the floor along its planet's down.
     * Off planets (or upright) that is vanilla's spot, the middle of the block's bottom.
     */
    public static Vec3 feet(ServerLevel level, BlockPos pos) {
        GravityWorld world = worldOf(level);
        Direction down = world == null ? Direction.DOWN : PlanetFluids.downAt(world, pos);
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(down.getNormal()).scale(0.5));
    }

    /**
     * Moves a spot onto a floor along {@code down}: up out of solid ground, or down through air
     * and liquid until the next block is solid. False when no floor is near, or the search
     * would read an unloaded chunk.
     */
    private static boolean toFloor(ServerLevel level, BlockPos.MutableBlockPos pos, Direction down, int limit) {
        BlockState state = stateIfLoaded(level, pos);
        if (state == null) {
            return false;
        }
        if (state.isSolid()) {
            for (int i = 0; i < limit; i++) {
                pos.move(down.getOpposite());
                state = stateIfLoaded(level, pos);
                if (state == null) {
                    return false;
                }
                if (!state.isSolid()) {
                    return true;
                }
            }
            return false;
        }
        for (int i = 0; i < limit; i++) {
            BlockState under = stateIfLoaded(level, pos.relative(down));
            if (under == null) {
                return false;
            }
            if (under.isSolid()) {
                return true;
            }
            pos.move(down);
        }
        return false;
    }

    private static @Nullable BlockState stateIfLoaded(ServerLevel level, BlockPos pos) {
        if (pos.getY() < level.getMinBuildHeight() || pos.getY() > level.getMaxBuildHeight() - 1) {
            return null;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(pos);
    }
}
