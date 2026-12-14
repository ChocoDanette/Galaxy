package io.github.chocodanette.galaxy.gravity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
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
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(GalaxyGravity.MODID, "faces_planet"));
    /**
     * Blocks that hang on another block (torches, ladders, lanterns, buttons, levers): placed on
     * a planet, they are placed as if the player's own "down" were world down, then turned with
     * it. Unlike {@link #FACES_PLANET}, they keep world down unless a player turned them, so
     * torches the world itself puts down stay as they are.
     */
    public static final TagKey<Block> TURNS_ON_PLANETS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(GalaxyGravity.MODID, "turns_on_planets"));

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

    /** Blocks that never turn, even when placed on a planet's side (for blocks the automatic rule gets wrong). */
    public static final TagKey<Block> STAYS_UPRIGHT =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(GalaxyGravity.MODID, "stays_upright"));

    private static final Map<Block, Boolean> AUTO_TURNS = new ConcurrentHashMap<>();

    /** True for blocks that can keep a turn ({@link #FACES_PLANET}, {@link #TURNS_ON_PLANETS} or the automatic rule). */
    public static boolean canTurn(BlockState state) {
        return state.is(FACES_PLANET) || turnsWhenPlaced(state);
    }

    /**
     * True for blocks a player turns by placing them while standing on a planet's side: those
     * in {@link #TURNS_ON_PLANETS}, and automatically every block that has an "up" of its own
     * but can't already face all six ways. That's blocks that turn only left and right
     * (stairs, doors, signs, beds), and blocks that aren't a plain cube (slabs, fences,
     * carpets, plants, rails). Plain cubes (stone, planks) and blocks that already face any
     * way (logs, pistons, observers) are placed as usual.
     */
    public static boolean turnsWhenPlaced(BlockState state) {
        if (state.is(TURNS_ON_PLANETS)) {
            return true;
        }
        return AUTO_TURNS.computeIfAbsent(state.getBlock(), PlanetBlockUp::hasOwnUp) && !state.is(STAYS_UPRIGHT);
    }

    private static boolean hasOwnUp(Block block) {
        BlockState state = block.defaultBlockState();
        if (state.isAir() || !state.getFluidState().isEmpty() && state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
            return false;
        }
        boolean horizontalOnly = false;
        java.util.Set<String> names = new java.util.HashSet<>();
        for (net.minecraft.world.level.block.state.properties.Property<?> property : state.getProperties()) {
            names.add(property.getName());
        }
        if (names.contains("up") && names.contains("down") && names.contains("north")) {
            // Glow lichen, vines, sculk veins, chorus plants: they already cling to any side.
            return false;
        }
        for (net.minecraft.world.level.block.state.properties.Property<?> property : state.getProperties()) {
            if (property.getValueClass() == Direction.Axis.class) {
                return false;
            }
            if (property.getValueClass() == Direction.class) {
                if (property.getPossibleValues().contains(Direction.UP) && property.getPossibleValues().contains(Direction.DOWN)
                        && property.getPossibleValues().size() == 6) {
                    // Already faces any way (pistons, observers, dispensers, end rods).
                    return false;
                }
                horizontalOnly = true;
            }
        }
        if (horizontalOnly) {
            return true;
        }
        // Anything that isn't a plain cube to look at or to bump into (slabs, fences, carpets, plants).
        VoxelShape shape = state.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        VoxelShape collision = state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return Shapes.joinIsNotEmpty(shape, Shapes.block(), net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME)
                || Shapes.joinIsNotEmpty(collision, Shapes.block(), net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME);
    }

    /** A direction seen from the block's upright frame, in the world. */
    public static Direction turn(Direction down, Direction upright) {
        if (down == Direction.DOWN) {
            return upright;
        }
        int[] t = PlanetFluids.turn(down, upright.getStepX(), upright.getStepY(), upright.getStepZ());
        return Direction.getNearest(t[0], t[1], t[2]);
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

    /** The upright offset that {@link PlanetFluids#turn} turns into this world offset. */
    public static int[] unturnOffset(Direction down, int x, int y, int z) {
        if (down == Direction.DOWN) {
            return new int[] {x, y, z};
        }
        // The turn is a rotation of whole axes: its inverse is its transpose.
        int[] ex = PlanetFluids.turn(down, 1, 0, 0);
        int[] ey = PlanetFluids.turn(down, 0, 1, 0);
        int[] ez = PlanetFluids.turn(down, 0, 0, 1);
        return new int[] {
                ex[0] * x + ex[1] * y + ex[2] * z,
                ey[0] * x + ey[1] * y + ey[2] * z,
                ez[0] * x + ez[1] * y + ez[2] * z};
    }

    /** {@code pos.above()} in a block's frame; a plain upright block keeps the wrapped vanilla call. */
    public static BlockPos above(BlockPos pos, Direction down,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<BlockPos> original) {
        return down == Direction.DOWN ? original.call(pos) : pos.relative(down.getOpposite());
    }

    /** {@code pos.below()} in a block's frame; a plain upright block keeps the wrapped vanilla call. */
    public static BlockPos below(BlockPos pos, Direction down,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<BlockPos> original) {
        return down == Direction.DOWN ? original.call(pos) : pos.relative(down);
    }

    /** {@code pos.offset(x, y, z)}, with the offset measured in the block's upright frame. */
    public static BlockPos offset(BlockPos pos, Direction down, int x, int y, int z) {
        if (down == Direction.DOWN) {
            return pos.offset(x, y, z);
        }
        int[] t = PlanetFluids.turn(down, x, y, z);
        return pos.offset(t[0], t[1], t[2]);
    }

    /**
     * A shape of a block whose own down is {@code from}, as seen from a frame whose down is
     * {@code to} (both measured in the world). Used for neighbors seen through a {@link TurnedView}.
     */
    public static VoxelShape reshape(VoxelShape shape, Direction from, Direction to) {
        if (from == to || shape.isEmpty()) {
            return shape;
        }
        VoxelShape result = Shapes.empty();
        for (AABB box : shape.toAabbs()) {
            float[] lo = reframe(from, to, (float) box.minX - 0.5F, (float) box.minY - 0.5F, (float) box.minZ - 0.5F);
            float[] hi = reframe(from, to, (float) box.maxX - 0.5F, (float) box.maxY - 0.5F, (float) box.maxZ - 0.5F);
            result = Shapes.or(result, Shapes.create(new AABB(lo[0] + 0.5, lo[1] + 0.5, lo[2] + 0.5,
                    hi[0] + 0.5, hi[1] + 0.5, hi[2] + 0.5)));
        }
        return result.optimize();
    }

    /** A point (around the block center) from the "from" frame into the world, then into the "to" frame. */
    public static float[] reframe(Direction from, Direction to, float x, float y, float z) {
        float[] w = from == Direction.DOWN ? new float[] {x, y, z} : PlanetFluids.turn(from, x, y, z);
        if (to == Direction.DOWN) {
            return w;
        }
        float[] ex = PlanetFluids.turn(to, 1F, 0F, 0F);
        float[] ey = PlanetFluids.turn(to, 0F, 1F, 0F);
        float[] ez = PlanetFluids.turn(to, 0F, 0F, 1F);
        return new float[] {
                ex[0] * w[0] + ex[1] * w[1] + ex[2] * w[2],
                ey[0] * w[0] + ey[1] * w[1] + ey[2] * w[2],
                ez[0] * w[0] + ez[1] * w[1] + ez[2] * w[2]};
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
