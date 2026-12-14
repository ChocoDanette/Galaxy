package io.github.chocodanette.galaxy.gravity;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Saplings planted on a planet's side or underside. Vanilla trees only grow toward world up,
 * so a sapling turned to face its planet grows a tree along its own "up" instead. The world
 * generator knows the planet tree shapes and sets the {@link Grower}.
 */
public final class PlanetSaplings {
    /** Grows a tree from a turned sapling. */
    public interface Grower {
        /** Grows the tree (replacing the sapling) and returns true, or false when there's no room. */
        boolean grow(ServerLevel level, BlockPos pos, BlockState sapling, Direction up, RandomSource random);
    }

    private static volatile @Nullable Grower grower;

    private PlanetSaplings() {
    }

    /** Set by the world generator when it loads. */
    public static void setGrower(Grower newGrower) {
        grower = newGrower;
    }

    /**
     * Called when a sapling is ready to become a tree. Returns true when this took care of it
     * (the sapling faces somewhere other than world up), false to let vanilla grow it.
     */
    public static boolean growTurned(ServerLevel level, BlockPos pos, BlockState sapling, RandomSource random) {
        Direction down = PlanetBlockUp.downFor(level, pos, sapling);
        if (down == Direction.DOWN) {
            return false;
        }
        Grower current = grower;
        if (current != null) {
            current.grow(level, pos, sapling, down.getOpposite(), random);
        }
        // Without a grower, or without room, the sapling just waits: a world-up tree would grow sideways out of it.
        return true;
    }
}
