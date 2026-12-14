package io.github.chocodanette.galaxy.worldgen;

import net.minecraft.world.level.levelgen.RandomState;

/** The world seed a RandomState was made from (every galaxy is laid out from it). */
public final class WorldSeed {
    private WorldSeed() {
    }

    /** Minecraft 26.2: implemented on RandomState by RandomStateSeedMixin. */
    public interface Holder {
        long galaxy$seed();
    }

    public static long of(RandomState randomState) {
        //? if >=26.3 {
        return randomState.seed();
        //?} else {
        /*// 26.2's RandomState doesn't tell its seed; RandomStateSeedMixin keeps it.
        return ((Holder) (Object) randomState).galaxy$seed();
        *///?}
    }
}
