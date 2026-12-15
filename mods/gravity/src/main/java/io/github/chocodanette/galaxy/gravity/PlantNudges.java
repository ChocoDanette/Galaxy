package io.github.chocodanette.galaxy.gravity;

import java.util.function.BiFunction;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Plants such as bamboo, flowers and tall grass get a small random sideways nudge
 * ({@code BlockState.getOffset}). Vanilla picks it from the block's world X and Z, so every
 * block of an upright bamboo stalk, or both halves of a tall flower, get the same nudge.
 * On a planet's side the stalk runs along X or Z, so each block got its own nudge and the
 * stalk came apart. Here the nudge is picked from the block's position in its own upright
 * frame, so a turned stalk stays in one piece too. On the client the nudge is also turned
 * with the plant ({@link #offset}).
 */
public final class PlantNudges {
    /** Where the nudge of the plant whose outline is being made on this thread is picked from. */
    private static final ThreadLocal<BlockPos[]> SHAPE_KEY = ThreadLocal.withInitial(() -> new BlockPos[1]);

    /** How deep this thread is in code that turns its own result (see {@link #startUpright}). */
    private static final ThreadLocal<int[]> UPRIGHT = ThreadLocal.withInitial(() -> new int[1]);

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

    /**
     * The nudge of the block at {@code pos}. While an outline is made it is the upright nudge
     * (the outline is turned whole afterwards). When the client asks for it anywhere else (to
     * draw the plant, whatever draws the world) it is turned with the plant, so every renderer
     * puts the plant where its outline is.
     */
    public static Vec3 offset(BlockState state, BlockPos pos, Function<BlockPos, Vec3> original) {
        BlockPos[] slot = SHAPE_KEY.get();
        if (slot[0] != null) {
            return original.apply(slot[0]);
        }
        BiFunction<BlockPos, BlockState, @Nullable Direction> drawn = drawnDown;
        if (drawn == null) {
            return original.apply(pos);
        }
        // Working out a block's turn may ask for nudges again: those get the plain one.
        slot[0] = pos;
        Direction down;
        try {
            down = drawn.apply(pos, state);
        } finally {
            slot[0] = null;
        }
        if (down == null || down == Direction.DOWN) {
            return original.apply(pos);
        }
        Vec3 nudge = original.apply(uprightPos(pos, down));
        if (UPRIGHT.get()[0] > 0 || nudge.lengthSqr() == 0) {
            return nudge;
        }
        float[] t = PlanetFluids.turn(down, (float) nudge.x, (float) nudge.y, (float) nudge.z);
        return new Vec3(t[0], t[1], t[2]);
    }

    /**
     * Code that works in a turned block's own upright frame and turns its result itself (a
     * block's {@code animateTick} placing particles) gets nudges left upright meanwhile.
     */
    public static void startUpright() {
        UPRIGHT.get()[0]++;
    }

    public static void endUpright() {
        UPRIGHT.get()[0]--;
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
