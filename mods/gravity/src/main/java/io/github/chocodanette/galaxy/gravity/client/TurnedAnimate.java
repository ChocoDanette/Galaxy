package io.github.chocodanette.galaxy.gravity.client;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * Particles a block makes by itself (torch and candle flames, campfire smoke, furnace fire,
 * redstone dust, fire...) come from the block's own {@code animateTick}, which places them for
 * an upright block: a torch's flame 0.7 above the bottom of its space. A block facing its
 * planet is drawn turned around its center, so while its {@code animateTick} runs
 * (TurnedAnimateMixin), every particle it makes is placed turned the same way around its center
 * (TurnedParticleSpotMixin), right where the drawn block shows it. Their speed is already read
 * in the planet's frame (ParticleMixin), so only the spot is turned. This covers every block,
 * vanilla or modded. Block ticks run on the client's main thread only.
 */
public final class TurnedAnimate {
    private static @Nullable BlockPos turnedPos;
    private static Direction turnedDown = Direction.DOWN;

    private TurnedAnimate() {
    }

    public static void start(BlockPos pos, Direction down) {
        turnedPos = pos.immutable();
        turnedDown = down;
    }

    public static void end() {
        turnedPos = null;
        turnedDown = Direction.DOWN;
    }

    /** A particle's spot, turned around the animating block's center (or as is). */
    public static double @Nullable [] spot(double x, double y, double z) {
        BlockPos pos = turnedPos;
        if (pos == null) {
            return null;
        }
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        float[] t = PlanetFluids.turn(turnedDown, (float) (x - cx), (float) (y - cy), (float) (z - cz));
        return new double[] {cx + t[0], cy + t[1], cz + t[2]};
    }
}
