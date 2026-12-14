package io.github.chocodanette.galaxy.worldgen;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The galaxy is the overworld, and it never ends: planets go on in every direction, like
 * vanilla terrain. To keep travelling interesting, space is cut into square sectors, each
 * with its own personality picked from the world seed and its position: how crowded it is,
 * how thick its layer of planets is, which kinds of planets are common, how big they tend to
 * be and how many are cubes. Cross into the next sector and the planets change.
 *
 * Sectors are centered on multiples of {@link #SIZE}, so the spawn sits in the middle of one.
 *
 * @param realm        the dimension whose galaxy this sector is part of
 * @param x            sector number along x (0 holds the spawn)
 * @param z            sector number along z
 * @param seed         decides everything inside this sector
 * @param thickness    how far planets reach above and below y = {@link #CENTER_Y}, in blocks
 * @param density      chance that a spot holds a planet at the middle height (fewer higher up and lower down)
 * @param favorites    which of its realm's biomes are common here (see {@link BiomeCatalog#pick})
 * @param sizeBias     from -1 (mostly small planets) to 1 (mostly big ones)
 * @param cubeChance   share of planets that are cubes
 * @param hollowChance  share of spots that hold a hollow planet
 * @param gatewayChance share of spots that hold two planets joined by tiny gateway planets
 */
public record Sector(Realm realm, int x, int z, long seed, int thickness, double density, long favorites,
                     double sizeBias, double cubeChance, double hollowChance, double gatewayChance) {
    /**
     * Width of a sector, in blocks: 12 cells, so a block of giant-planet cells never
     * straddles two sectors.
     */
    public static final int SIZE = GalaxyLayout.CELL_SIZE * GalaxyLayout.GIANT_CELLS * 4;
    /** Height of the middle of the layer of planets. */
    public static final int CENTER_Y = 0;

    public static Sector of(Galaxy galaxy, int sectorX, int sectorZ) {
        long seed = Hashing.mix(galaxy.seed() ^ 0x5EC7012L, sectorX, 0, sectorZ);
        SplittableRandom random = new SplittableRandom(seed);
        double density = 0.55 + random.nextDouble() * 0.35;
        long favorites = random.nextLong();
        double sizeBias = random.nextDouble() * 2.0 - 1.0;
        double cubeChance = 0.05 + random.nextDouble() * 0.30;
        double hollowChance = 0.03 + random.nextDouble() * 0.09;
        double gatewayChance = 0.06 + random.nextDouble() * 0.14;
        // Planets fill a layer a few hundred blocks thick, always inside the world's height.
        int thickness = (int) Math.min(GalaxyLayout.MAX_Y - CENTER_Y - 48, 256 + random.nextDouble() * 192);
        return new Sector(galaxy.realm(), sectorX, sectorZ, seed, thickness, density, favorites, sizeBias, cubeChance,
                hollowChance, gatewayChance);
    }

    /** The sector number along one axis that holds this block coordinate. */
    public static int sectorOf(double coordinate) {
        return Math.floorDiv((int) Math.floor(coordinate) + SIZE / 2, SIZE);
    }

    private record Key(Galaxy galaxy, int x, int z) {
    }

    private static final Map<Key, Sector> CACHE = new ConcurrentHashMap<>();
    private static final int CACHE_LIMIT = 1024;

    /** The sector holding this spot (only x and z matter: a sector reaches from the bottom of the world to its top). */
    public static Sector at(Galaxy galaxy, double x, double z) {
        Key key = new Key(galaxy, sectorOf(x), sectorOf(z));
        Sector known = CACHE.get(key);
        if (known == null) {
            if (CACHE.size() > CACHE_LIMIT) {
                CACHE.clear();
            }
            known = of(galaxy, key.x(), key.z());
            CACHE.put(key, known);
        }
        return known;
    }

    /** How common a kind of planet is, compared to the others of its realm. */
    int kindWeight(PlanetKind kind) {
        if (kind.realm() != realm || !BiomeCatalog.hasBiomes(kind)) {
            return 0;
        }
        return switch (kind) {
            // Mostly land: seas are a treat, deep oceans rarer still (Lucas, 2026-12-04).
            case LAND -> 30;
            case OCEAN -> 4;
            case DEEP_OCEAN -> 2;
            case NETHER -> 8;
            case LAVA_SEA -> 2;
            case END -> 1;
        };
    }

    /**
     * Whether the biome at this index (of {@code count} biomes of one kind) is one of this
     * sector's favorites: {@link BiomeCatalog#FAVORITES} of them, picked from the sector's seed.
     */
    boolean favors(int index, int count) {
        if (count <= BiomeCatalog.FAVORITES) {
            return false;
        }
        for (int i = 0; i < BiomeCatalog.FAVORITES; i++) {
            if (Math.floorMod(Hashing.mix(favorites, i, count, 0x5EC7L), count) == index) {
                return true;
            }
        }
        return false;
    }

    /** A few of this sector's favorite biomes, for /galaxy and F3. */
    List<PlanetBiome> favoriteBiomes() {
        List<PlanetBiome> all = BiomeCatalog.of(realm);
        List<PlanetBiome> list = new java.util.ArrayList<>();
        for (PlanetKind kind : realm.kinds()) {
            List<PlanetBiome> ofKind = BiomeCatalog.ofKind(kind);
            for (int i = 0; i < ofKind.size(); i++) {
                if (favors(i, ofKind.size()) && !list.contains(ofKind.get(i)) && all.contains(ofKind.get(i))) {
                    list.add(ofKind.get(i));
                }
            }
        }
        return list;
    }
}
