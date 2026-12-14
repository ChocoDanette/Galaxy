package io.github.chocodanette.galaxy.gravity;

import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Plants such as bamboo, flowers and tall grass get a small random sideways nudge
 * ({@code BlockState.getOffset}). Vanilla picks it from the block's world X and Z, so every
 * block of an upright bamboo stalk, or both halves of a tall flower, get the same nudge.
 * On a planet's side the stalk runs along X or Z, so each block got its own nudge and the
 * stalk came apart. Here the nudge is picked from the block's position in its own upright
 * frame, so a turned stalk stays in one piece too.
 */
public final class PlantNudges {
    /** Where the nudge of the plant whose outline is being made on this thread is picked from. */
    private static final ThreadLocal<BlockPos[]> SHAPE_KEY = ThreadLocal.withInitial(() -> new BlockPos[1]);

    /** Set by the client: a turned block's down when it's drawn (null when not drawing). */
    public static volatile @Nullable BiFunction<BlockPos, BlockState, @Nullable Direction> drawnDown;

    private PlantNudges() {
    }

    /** Marks the start of making a block's outline; returns what to give back to {@link #end}. */
    public static @Nullable BlockPos start(BlockPos key) {
        BlockPos[] slot = SHAPE_KEY.get();
        BlockPos before = slot[0];
        slot[0] = key;
        return before;
    }

    public static void end(@Nullable BlockPos before) {
        SHAPE_KEY.get()[0] = before;
    }

    /** The position the nudge of the block at {@code pos} is picked from. */
    public static BlockPos key(BlockState state, BlockPos pos) {
        BlockPos key = SHAPE_KEY.get()[0];
        if (key != null) {
            return key;
        }
        BiFunction<BlockPos, BlockState, @Nullable Direction> drawn = drawnDown;
        if (drawn == null) {
            return pos;
        }
        // Working out a block's turn may ask for nudges again: those get the plain one.
        BlockPos[] slot = SHAPE_KEY.get();
        slot[0] = pos;
        Direction down;
        try {
            down = drawn.apply(pos, state);
        } finally {
            slot[0] = null;
        }
        return down == null ? pos : uprightPos(pos, down);
    }

    /** A position seen from a frame whose down is {@code down}: along that down is its Y. */
    public static BlockPos uprightPos(BlockPos pos, Direction down) {
        if (down == Direction.DOWN) {
            return pos;
        }
        int[] upright = PlanetBlockUp.unturnOffset(down, pos.getX(), pos.getY(), pos.getZ());
        return new BlockPos(upright[0], upright[1], upright[2]);
    }
}
