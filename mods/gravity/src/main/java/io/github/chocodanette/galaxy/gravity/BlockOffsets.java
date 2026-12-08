package io.github.chocodanette.galaxy.gravity;

/**
 * Plants (flowers, grass, bamboo) are nudged a little sideways by {@code BlockState.getOffset}.
 * For a plant facing its planet that nudge must be turned with it. Its outline and collision
 * box are made from the upright nudge and then turned as a whole (BlockShapeMixin), so while a
 * shape is being made the nudge stays upright; everywhere else (drawing it, whatever draws the
 * world) the turned nudge is handed out (the client's BlockOffsetMixin).
 */
public final class BlockOffsets {
    private static final ThreadLocal<int[]> MAKING_SHAPE = ThreadLocal.withInitial(() -> new int[1]);

    private BlockOffsets() {
    }

    public static void startShape() {
        MAKING_SHAPE.get()[0]++;
    }

    public static void endShape() {
        MAKING_SHAPE.get()[0]--;
    }

    /** True while this thread makes a block's outline or collision box. */
    public static boolean makingShape() {
        return MAKING_SHAPE.get()[0] > 0;
    }
}
