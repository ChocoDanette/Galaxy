package io.github.chocodanette.galaxy.gravity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Vanilla blocks that have a "top" (grass, farmland, crops, small plants) turned to face
 * the planet they sit on, without making new blocks. Which blocks turn is decided by the
 * block tag {@code galaxy_gravity:faces_planet}, so other mods can add their own blocks with
 * a data pack.
 *
 * A tagged block's "down" is the same as a liquid's in that spot ({@link PlanetFluids#downAt}):
 * the planet's pull, rounded to the nearest block side. It isn't stored anywhere: the server
 * and every player work it out from the planets, so it stays in step in multiplayer.
 * Vanilla rules for these blocks ("the block above me", "the 3x3 blocks around me") are
 * measured in that turned frame; see the mixins that use {@link #offset}.
 */
public final class PlanetBlockUp {
    public static final TagKey<Block> FACES_PLANET =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(GalaxyGravity.MODID, "faces_planet"));
    /**
     * Blocks that hang on another block (torches, ladders, lanterns, buttons, levers): placed on
     * a planet, they are placed as if the player's own "down" were world down, then turned with
     * it. Unlike {@link #FACES_PLANET}, they keep world down unless a player turned them, so
     * torches the world itself puts down stay as they are.
     */
    public static final TagKey<Block> TURNS_ON_PLANETS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(GalaxyGravity.MODID, "turns_on_planets"));

    private static final int SHAPE_CACHE_LIMIT = 4096;
    private static final Map<VoxelShape, VoxelShape[]> SHAPES = new ConcurrentHashMap<>();

    private PlanetBlockUp() {
    }

    /**
     * Which way is "down" for this block: the way a player turned it ({@link BlockFacings}),
     * else toward the planet if it's tagged, otherwise world down.
     */
    public static Direction downFor(BlockGetter level, BlockPos pos, BlockState state) {
        // A real level first: block shapes are also asked for while the game starts, before tags exist.
        if (level instanceof net.minecraft.world.level.Level real && canTurn(state)) {
            Direction chosen = BlockFacings.get(real, pos);
            if (chosen != null) {
                return chosen;
            }
        }
        GravityWorld world = PlanetFluids.worldOf(level);
        if (world == null || !state.is(FACES_PLANET)) {
            return Direction.DOWN;
        }
        return PlanetFluids.downAt(world, pos);
    }

    /** True for blocks that can keep a turn ({@link #FACES_PLANET} or {@link #TURNS_ON_PLANETS}). */
    public static boolean canTurn(BlockState state) {
        return state.is(FACES_PLANET) || state.is(TURNS_ON_PLANETS);
    }

    /** A direction seen from the block's upright frame, in the world. */
    public static Direction turn(Direction down, Direction upright) {
        if (down == Direction.DOWN) {
            return upright;
        }
        int[] t = PlanetFluids.turn(down, upright.getStepX(), upright.getStepY(), upright.getStepZ());
        return Direction.getApproximateNearest(t[0], t[1], t[2]);
    }

    /** The world direction that {@link #turn} turns into {@code world}. */
    public static Direction unturn(Direction down, Direction world) {
        for (Direction upright : Direction.values()) {
            if (turn(down, upright) == world) {
                return upright;
            }
        }
        return world;
    }

    /** {@code pos.offset(x, y, z)}, with the offset measured in the block's upright frame. */
    public static BlockPos offset(BlockPos pos, Direction down, int x, int y, int z) {
        if (down == Direction.DOWN) {
            return pos.offset(x, y, z);
        }
        int[] t = PlanetFluids.turn(down, x, y, z);
        return pos.offset(t[0], t[1], t[2]);
    }

    /** A block shape (made for upright) turned around the block's center. */
    public static VoxelShape turnShape(VoxelShape shape, Direction down) {
        if (down == Direction.DOWN || shape.isEmpty()) {
            return shape;
        }
        if (SHAPES.size() > SHAPE_CACHE_LIMIT) {
            SHAPES.clear();
        }
        VoxelShape[] turned = SHAPES.computeIfAbsent(shape, s -> new VoxelShape[6]);
        VoxelShape known = turned[down.ordinal()];
        if (known != null) {
            return known;
        }
        List<AABB> boxes = new ArrayList<>();
        for (AABB box : shape.toAabbs()) {
            float[] a = PlanetFluids.turn(down, (float) box.minX - 0.5F, (float) box.minY - 0.5F, (float) box.minZ - 0.5F);
            float[] b = PlanetFluids.turn(down, (float) box.maxX - 0.5F, (float) box.maxY - 0.5F, (float) box.maxZ - 0.5F);
            boxes.add(new AABB(a[0] + 0.5, a[1] + 0.5, a[2] + 0.5, b[0] + 0.5, b[1] + 0.5, b[2] + 0.5));
        }
        VoxelShape result = Shapes.empty();
        for (AABB box : boxes) {
            result = Shapes.or(result, Shapes.create(box));
        }
        result = result.optimize();
        turned[down.ordinal()] = result;
        return result;
    }
}
