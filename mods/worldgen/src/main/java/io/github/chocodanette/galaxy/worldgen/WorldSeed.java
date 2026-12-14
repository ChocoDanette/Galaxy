package io.github.chocodanette.galaxy.worldgen;

import net.minecraft.world.level.levelgen.RandomState;

/** Minecraft 1.21.1 stand-in for 26.x's RandomState.seed(): the world seed it was made from. */
public final class WorldSeed {
    private WorldSeed() {
    }

    /** Implemented on RandomState by RandomStateSeedMixin. */
    public interface Holder {
        long galaxy$seed();
    }

    public static long of(RandomState randomState) {
        return ((Holder) (Object) randomState).galaxy$seed();
    }
}
