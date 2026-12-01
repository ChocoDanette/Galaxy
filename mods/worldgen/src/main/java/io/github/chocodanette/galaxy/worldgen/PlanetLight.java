package io.github.chocodanette.galaxy.worldgen;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;

import io.github.chocodanette.galaxy.gravity.light.PlanetSky;

/**
 * Tells the Gravity mod's lighting where planets cover the sky ({@link PlanetSky}): inside a
 * planet's ground. Everything else in the galaxy is open space and gets full light, so the
 * sides and underside of a planet are as bright as its top, and caves are dark.
 */
final class PlanetLight {
    /** Planets per chunk column, kept for a while: lighting asks for every block that changes. */
    private static final java.util.Map<Long, List<Planet>> PLANETS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int CACHE_LIMIT = 4096;
    private static volatile long cachedSeed;

    private PlanetLight() {
    }

    static void register() {
        PlanetSky.setRule(PlanetLight::shadeFor);
    }

    private static PlanetSky.@Nullable Shade shadeFor(BlockGetter level, int chunkX, int chunkZ) {
        if (!(level instanceof ServerLevel server) || !PlanetGravityLink.isGalaxy(server)) {
            return null;
        }
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        long seed = server.getSeed();
        if (seed != cachedSeed || PLANETS.size() > CACHE_LIMIT) {
            PLANETS.clear();
            cachedSeed = seed;
        }
        List<Planet> planets = PLANETS.computeIfAbsent(net.minecraft.world.level.ChunkPos.pack(chunkX, chunkZ),
                key -> GalaxyLayout.planetsTouching(seed, minX, minZ, minX + 15, minZ + 15));
        if (planets.isEmpty()) {
            return null;
        }
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (Planet planet : planets) {
            double extent = planet.extent() + 1.0;
            lowest = Math.min(lowest, (int) Math.floor(planet.center().y - extent));
            highest = Math.max(highest, (int) Math.ceil(planet.center().y + extent));
        }
        Planet[] list = planets.toArray(Planet[]::new);
        int minY = lowest;
        int maxY = highest;
        return new PlanetSky.Shade() {
            @Override
            public boolean covered(int x, int y, int z) {
                if (y < minY || y > maxY) {
                    return false;
                }
                for (Planet planet : list) {
                    if (planet.coversSky(x, y, z)) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public int minY() {
                return minY;
            }

            @Override
            public int maxY() {
                return maxY;
            }
        };
    }
}
