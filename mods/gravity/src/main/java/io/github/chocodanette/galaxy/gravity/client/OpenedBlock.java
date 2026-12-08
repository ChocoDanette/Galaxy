package io.github.chocodanette.galaxy.gravity.client;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/**
 * The block whose screen you have open (a furnace, a modded cooking pot). Its screen can ask
 * the block about its neighbors (is there heat under the pot?) while it is drawn, outside the
 * block's own tick. For a turned block, that screen runs in the block's own frame, like its
 * tick does ({@link TurnedAttach#enterBlockEntity}), so the pot's flame lights on every side.
 */
public final class OpenedBlock {
    /** The block you last used (right-clicked); a screen opened from it belongs to it. */
    private static @Nullable BlockPos used;

    private OpenedBlock() {
    }

    public static void used(BlockPos pos) {
        used = pos.immutable();
    }

    /** Marks the open screen's code as the used block's own, or returns null when it isn't turned. */
    public static @Nullable Object enter() {
        BlockPos pos = used;
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (pos == null || level == null || minecraft.player == null || PlanetFluids.worldOf(level) == null
                || level.getBlockEntity(pos) == null
                || minecraft.player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > 64.0 * 64.0) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (!PlanetBlockUp.canTurn(state)) {
            return null;
        }
        Direction down = PlanetBlockUp.downFor(level, pos, state);
        return down == Direction.DOWN ? null : new Object[] {TurnedAttach.enterBlockEntity(level, down)};
    }

    public static void leave(@Nullable Object entered) {
        if (entered != null) {
            TurnedAttach.leave(((Object[]) entered)[0]);
        }
    }
}
