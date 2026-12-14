package io.github.chocodanette.galaxy.gravity.light;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.level.BlockGetter;

/**
 * Where light from open space reaches, on a world made of planets.
 *
 * Vanilla only lets sky light fall straight down (world y), so the side and the underside of
 * a planet would sit in a permanent shadow while caves on top got full light down every
 * shaft. Here any see-through block outside a planet's ground counts as open sky: it is fully
 * lit, and the light spreads from there into caves and holes, getting dimmer by one each
 * block like vanilla. Underground, far from any opening, it is pitch dark, so monsters spawn
 * there as they do in vanilla caves.
 *
 * The Gravity mod doesn't know what planets are made of, so the world generator tells it
 * through {@link #setRule}. Only the server lights the world; players get the result.
 */
public final class PlanetSky {
    /** Where planets cover the sky, for one chunk column. */
    public interface Shade {
        /** Whether this block lies inside a planet's ground (so space light doesn't reach it directly). */
        boolean covered(int x, int y, int z);

        /** Lowest block y any planet in this column reaches. */
        int minY();

        /** Highest block y any planet in this column reaches. */
        int maxY();
    }

    /** Gives the shade for a chunk column of a level, or null when that level isn't built of planets or the column has none. */
    public interface Rule {
        @Nullable Shade shadeFor(BlockGetter level, int chunkX, int chunkZ);
    }

    private static volatile @Nullable Rule rule;

    private PlanetSky() {
    }

    /** Set by the world generator when it loads. */
    public static void setRule(Rule newRule) {
        rule = newRule;
    }

    /** The shade for a chunk column, or null for plain vanilla sky light there. */
    public static @Nullable Shade shadeFor(BlockGetter level, int chunkX, int chunkZ) {
        Rule current = rule;
        return current == null ? null : current.shadeFor(level, chunkX, chunkZ);
    }
}
