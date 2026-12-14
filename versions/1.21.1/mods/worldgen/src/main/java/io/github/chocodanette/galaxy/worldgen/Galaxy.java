package io.github.chocodanette.galaxy.worldgen;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * One galaxy of planets: the world seed plus the realm (overworld, Nether or End) it fills.
 * Everything that places planets takes one, so the same world gets a different galaxy in
 * each dimension.
 *
 * @param worldSeed the world's seed
 * @param realm     which dimension's galaxy this is
 */
public record Galaxy(long worldSeed, Realm realm) {
    /** The overworld galaxy of a world with this seed. */
    public static Galaxy overworld(long worldSeed) {
        return new Galaxy(worldSeed, Realm.OVERWORLD);
    }

    /** The seed this galaxy's planets are laid out from (different in each realm). */
    public long seed() {
        return realm.seed(worldSeed);
    }

    /** The galaxy a world is built of, or null when it has no planets (not made with Galaxy Generation). */
    public static @Nullable Galaxy of(Level level) {
        if (level instanceof ServerLevel server
                && server.getChunkSource().getGenerator() instanceof PlanetChunkGenerator generator) {
            return new Galaxy(server.getSeed(), generator.realm());
        }
        return null;
    }
}
