package io.github.chocodanette.galaxy.gravity;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Torches, ladders, lanterns, buttons and levers on a planet ({@link PlanetBlockUp#TURNS_ON_PLANETS}).
 *
 * Placing one, the game works it out as if the placing player's "down" were world down (the
 * clicked side and the way they look are turned into that upright frame), and the block keeps
 * that turn ({@link BlockFacings}). It is then drawn, shaped and held up turned: a torch put on
 * the ground of a planet's side stands up from that ground, and one put on a wall of that side
 * sticks out of the wall.
 */
public final class TurnedAttach {
    /** The turn of the block being placed right now on this thread, while vanilla picks its state. */
    private static final ThreadLocal<Direction> PLACING = new ThreadLocal<>();

    private TurnedAttach() {
    }

    /** The "down" to place a turning block with for this player, or null to place it as usual. */
    public static @Nullable Direction downForPlacer(Level level, @Nullable Player player, BlockState block) {
        if (player == null || !block.is(PlanetBlockUp.TURNS_ON_PLANETS) || PlanetFluids.worldOf(level) == null) {
            return null;
        }
        GravityFrame frame = GravityFrames.tilted(player);
        if (frame == null) {
            return null;
        }
        Direction down = GravityFrames.boxAxis(frame).getOpposite();
        return down == Direction.DOWN ? null : down;
    }

    public static void startPlacing(Direction down) {
        PLACING.set(down);
    }

    public static void stopPlacing() {
        PLACING.remove();
    }

    /** A world direction seen in the upright frame of the block being placed (unchanged when none). */
    public static Direction placing(Direction world) {
        Direction down = PLACING.get();
        return down == null ? world : PlanetBlockUp.unturn(down, world);
    }

    public static boolean isPlacing() {
        return PLACING.get() != null;
    }

    /**
     * Whether a turned block can stay where it is, or null to let vanilla decide (not turned,
     * or a block whose rule isn't known here).
     */
    public static @Nullable Boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!state.is(PlanetBlockUp.TURNS_ON_PLANETS)) {
            return null;
        }
        Direction down = PlanetBlockUp.downFor(level, pos, state);
        if (down == Direction.DOWN) {
            return null;
        }
        Block block = state.getBlock();
        Direction toSupport;
        boolean centerOnly;
        if ((block instanceof WallTorchBlock || block instanceof RedstoneWallTorchBlock || block instanceof LadderBlock)
                && state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            toSupport = state.getValue(HorizontalDirectionalBlock.FACING).getOpposite();
            centerOnly = false;
        } else if (block instanceof BaseTorchBlock) {
            toSupport = Direction.DOWN;
            centerOnly = true;
        } else if (block instanceof LanternBlock && state.hasProperty(BlockStateProperties.HANGING)) {
            toSupport = state.getValue(BlockStateProperties.HANGING) ? Direction.UP : Direction.DOWN;
            centerOnly = true;
        } else if (block instanceof FaceAttachedHorizontalDirectionalBlock
                && state.hasProperty(FaceAttachedHorizontalDirectionalBlock.FACE)) {
            AttachFace face = state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE);
            toSupport = switch (face) {
                case FLOOR -> Direction.DOWN;
                case CEILING -> Direction.UP;
                case WALL -> state.getValue(HorizontalDirectionalBlock.FACING).getOpposite();
            };
            centerOnly = false;
        } else {
            return null;
        }
        Direction world = PlanetBlockUp.turn(down, toSupport);
        BlockPos support = pos.relative(world);
        return centerOnly
                ? Block.canSupportCenter(level, support, world.getOpposite())
                : level.getBlockState(support).isFaceSturdy(level, support, world.getOpposite());
    }
}
