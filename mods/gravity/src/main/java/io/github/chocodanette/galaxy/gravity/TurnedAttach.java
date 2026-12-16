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
 * Blocks with an "up" of their own placed on a planet's side ({@link PlanetBlockUp#turnsWhenPlaced}).
 *
 * Placing one, the game works it out as if the placing player's "down" were world down (the
 * clicked side and the way they look are turned into that upright frame), and the block keeps
 * that turn ({@link BlockFacings}). It is then drawn, shaped and held up turned, and its own
 * rules run through a {@link TurnedView}: a torch put on the ground of a planet's side stands
 * up from that ground, stairs climb away from it, a fence connects to its neighbors on that side.
 */
public final class TurnedAttach {
    /** The turn of the block being placed right now on this thread, while vanilla picks its state. */
    private static final ThreadLocal<Direction> PLACING = new ThreadLocal<>();

    private TurnedAttach() {
    }

    /** The "down" to place a turning block with for this player, or null to place it as usual. */
    public static @Nullable Direction downForPlacer(Level level, @Nullable Player player, BlockState block) {
        if (player == null || block.is(PlanetBlockUp.FACES_PLANET) || !PlanetBlockUp.turnsWhenPlaced(block)
                || PlanetFluids.worldOf(level) == null) {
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

    /** The down of the turned block being placed right now, or null. */
    public static @Nullable Direction placingDown() {
        return PLACING.get();
    }

    /** The down of the turned block whose code runs right now (see {@link #enter}), or null. */
    public static @Nullable Direction runningDown() {
        Turn turn = RUNNING.get();
        return turn == null ? null : turn.down();
    }

    /**
     * A turned block whose own code is running right now on this thread (see {@link #relative}).
     * {@code everywhere}: every {@code above()}/{@code below()} asked on this thread follows it,
     * not just those in the vanilla blocks we know (see {@link #enterBlockEntity}).
     */
    private record Turn(net.minecraft.world.level.LevelReader level, Direction down, boolean everywhere) {
    }

    private static final ThreadLocal<Turn> RUNNING = new ThreadLocal<>();

    /**
     * Marks that a turned block's own code runs now (placing it, a random tick, bone meal).
     * Returns what was marked before, to hand back to {@link #leave}.
     */
    public static @Nullable Object enter(net.minecraft.world.level.LevelReader level, Direction down) {
        Turn before = RUNNING.get();
        if (down == Direction.DOWN) {
            RUNNING.remove();
        } else {
            RUNNING.set(new Turn(level, down, false));
        }
        return before;
    }

    /**
     * Marks that a turned block's block entity ticks now (a furnace, or a modded cooking pot
     * checking for heat under it). Code we don't know runs here, so every "above" and "below"
     * asked on this thread follows the block's own up until {@link #leave}. Another block's
     * code reached from here (a neighbor reacting to a change) pauses it.
     */
    public static @Nullable Object enterBlockEntity(net.minecraft.world.level.LevelReader level, Direction down) {
        Turn before = RUNNING.get();
        if (down == Direction.DOWN) {
            RUNNING.remove();
        } else {
            RUNNING.set(new Turn(level, down, true));
        }
        return before;
    }

    /** {@code pos.above(steps)} or {@code pos.below(steps)} while a block entity's tick is marked, else null. */
    public static @Nullable BlockPos everywhereStep(BlockPos pos, Direction upright, int steps) {
        Turn turn = RUNNING.get();
        if (turn == null || !turn.everywhere()) {
            return null;
        }
        return pos.relative(PlanetBlockUp.turn(turn.down(), upright), steps);
    }

    /** Pauses the mark (code that already runs in an upright view, or another block's code). */
    public static @Nullable Object pause() {
        Turn before = RUNNING.get();
        RUNNING.remove();
        return before;
    }

    public static void leave(@Nullable Object before) {
        if (before == null) {
            RUNNING.remove();
        } else {
            RUNNING.set((Turn) before);
        }
    }

    /**
     * {@code pos.relative(direction, steps)} for the vanilla code of tall and growing blocks
     * (doors, beds, tall flowers, cactus, sugar cane, bamboo): while a turned one's code runs,
     * "above" means its own up. A spot it may build into (the top half of a door, the next
     * cactus block) is told the same turn first, so the new block is turned too.
     */
    public static BlockPos relative(BlockPos pos, Direction direction, int steps) {
        Turn turn = RUNNING.get();
        if (turn == null) {
            return pos.relative(direction, steps);
        }
        BlockPos target = pos.relative(PlanetBlockUp.turn(turn.down(), direction), steps);
        if (turn.level() instanceof Level real) {
            if (real.isLoaded(target) && real.getBlockState(target).canBeReplaced() && BlockFacings.get(real, target) == null) {
                BlockFacings.set(real, target, turn.down());
            }
        }
        return target;
    }
}
