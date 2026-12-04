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
 * @param favorites    kinds of planets that are common here; the others are rare
 * @param sizeBias     from -1 (mostly small planets) to 1 (mostly big ones)
 * @param cubeChance   share of planets that are cubes
 * @param hollowChance  share of spots that hold a hollow planet
 * @param gatewayChance share of spots that hold two planets joined by tiny gateway planets
 */
public record Sector(Realm realm, int x, int z, long seed, int thickness, double density, List<PlanetTheme> favorites,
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
        PlanetTheme[] themes = galaxy.realm().themes().toArray(PlanetTheme[]::new);
        // Always leave some kinds out, so the favorites stand out (the End has only two kinds).
        int favoriteCount = Math.max(1, Math.min(2 + random.nextInt(3), themes.length - 1));
        PlanetTheme[] favorites = new PlanetTheme[favoriteCount];
        for (int i = 0; i < favoriteCount; i++) {
            PlanetTheme pick;
            do {
                pick = themes[random.nextInt(themes.length)];
            } while (contains(favorites, pick));
            favorites[i] = pick;
        }
        double sizeBias = random.nextDouble() * 2.0 - 1.0;
        double cubeChance = 0.05 + random.nextDouble() * 0.30;
        double hollowChance = 0.03 + random.nextDouble() * 0.09;
        double gatewayChance = 0.06 + random.nextDouble() * 0.14;
        // Planets fill a layer a few hundred blocks thick, always inside the world's height.
        int thickness = (int) Math.min(GalaxyLayout.MAX_Y - CENTER_Y - 48, 256 + random.nextDouble() * 192);
        return new Sector(galaxy.realm(), sectorX, sectorZ, seed, thickness, density, List.of(favorites), sizeBias, cubeChance,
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

    /** How common a kind of planet is in this sector, compared to the others. */
    int themeWeight(PlanetTheme theme) {
        if (theme.realm() != realm) {
            return 0;
        }
        int weight = favorites.contains(theme) ? 18 : 3;
        return switch (theme) {
            // The most common kind everywhere (Lucas, 2026-12-04).
            case VERDANT -> weight * 2;
            // A third as common as the others.
            case MOSSY, OCEAN, WATER -> weight / 3;
            default -> weight;
        };
    }

    private static boolean contains(PlanetTheme[] array, PlanetTheme theme) {
        for (PlanetTheme t : array) {
            if (t == theme) {
                return true;
            }
        }
        return false;
    }
}
