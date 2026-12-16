package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityField;

/**
 * The rules that place planets. Space is cut into cube cells; each cell holds at most one
 * planet (or one small gateway group), which always fits inside its cell, so planets never
 * overlap. Cells stack up and down too, so the galaxy fills a thick layer, not a flat sheet.
 * A cell's planet depends only on the world seed and the cell's position, so any chunk can be
 * built on its own, in any order, on any thread, and always gets the same result.
 */
public final class GalaxyLayout {
    /** Width of a cell, in blocks. */
    public static final int CELL_SIZE = 96;
    /** Space kept free between a planet and the edge of its cell, in blocks. */
    private static final int CELL_MARGIN = 6;

    /** Lowest and highest block of the overworld (the galaxy); must match dimension_type/overworld.json. */
    public static final int MIN_Y = -1024;
    public static final int MAX_Y = 1023;
    /**
     * Cells stack up and down, so far more of them hold planets than when the galaxy was flat:
     * this keeps a galaxy about as crowded to look around in as before.
     */
    private static final double STACKED_DENSITY = 0.55;

    public static final double MIN_SPHERE_RADIUS = 6.0;
    public static final double MAX_SPHERE_RADIUS = 28.0;
    public static final double MAX_BUMPINESS = 0.15;
    /** Half size of rounded-cube planets, the usual kind. */
    public static final double MIN_ROUNDED_HALF = 6.0;
    public static final double MAX_ROUNDED_HALF = 22.0;
    public static final double MIN_CUBE_HALF = 5.0;
    public static final double MAX_CUBE_HALF = 13.0;
    /** Largest distance from a planet's center to any of its blocks. */
    public static final double MAX_EXTENT = MAX_SPHERE_RADIUS * (1.0 + MAX_BUMPINESS);
    /** Largest distance from a planet's center to anything of it, trees included. */
    public static final double MAX_REACH = MAX_EXTENT + Trees.MAX_HEIGHT;

    private GalaxyLayout() {
    }

    public static int cellOf(double blockCoordinate) {
        return Math.floorDiv((int) Math.floor(blockCoordinate), CELL_SIZE);
    }

    /** Smallest hollow planet: it needs room inside to walk around. */
    public static final double MIN_HOLLOW_RADIUS = 18.0;
    /** Size range of the two big planets of a gateway pair. */
    private static final double MIN_PAIR_RADIUS = 9.0;
    private static final double MAX_PAIR_RADIUS = 13.0;
    /** Size range of the tiny gateway planets between them. */
    public static final double MIN_GATEWAY_RADIUS = 2.5;
    public static final double MAX_GATEWAY_RADIUS = 3.5;
    /**
     * Empty space between neighbouring planets of a gateway chain, surface to surface. You
     * float {@link Planet#GATEWAY_HOVER} above each tiny planet, so floating heights nearly
     * touch, and gravity is weak near them, so a jump from a big planet reaches the first one.
     */
    public static final double GATEWAY_GAP = 7.0;
    /** Smallest sphere or cube with caves inside. */
    private static final double MIN_CAVE_RADIUS = 9.0;

    /**
     * Giant planets: one fills a block of this many cells along each axis (288 blocks), so
     * it never overlaps a normal planet.
     */
    public static final int GIANT_CELLS = 3;
    /** Share of the blocks of cells inside the layer of planets that hold a giant planet. */
    static final double GIANT_CHANCE = 0.25;
    /** Giant planets are balls or rounded cubes at least this big (radius or half size). */
    public static final double MIN_GIANT_RADIUS = 40.0;
    static final double MAX_GIANT_SPHERE_RADIUS = 110.0;
    static final double MAX_GIANT_ROUNDED_HALF = 90.0;
    static final double GIANT_ROUND_CHANCE = 0.4;
    /** Largest distance from a giant's center to its ground, so it and its trees stay in its block of cells. */
    static final double MAX_GIANT_EXTENT = GIANT_CELLS * CELL_SIZE / 2.0 - CELL_MARGIN - Trees.MAX_HEIGHT;
    /** Largest distance from a giant's center to anything of it. */
    static final double MAX_GIANT_REACH = MAX_GIANT_EXTENT + Trees.MAX_HEIGHT;

    /**
     * The planets in a cell: none, one, or a small group (two planets joined by tiny gateway
     * planets). Everything stays inside the cell, so neighbouring cells never collide.
     */
    public static List<Planet> planetsInCell(Galaxy galaxy, int cellX, int cellY, int cellZ) {
        double middleX = cellX * (double) CELL_SIZE + CELL_SIZE / 2.0;
        double middleY = cellY * (double) CELL_SIZE + CELL_SIZE / 2.0;
        double middleZ = cellZ * (double) CELL_SIZE + CELL_SIZE / 2.0;
        if (cellY * CELL_SIZE < MIN_Y || cellY * CELL_SIZE + CELL_SIZE - 1 > MAX_Y) {
            return List.of();
        }
        Sector sector = Sector.at(galaxy, middleX, middleZ);
        Planet giant = giantInGroup(galaxy, groupOf(cellX), groupOf(cellY), groupOf(cellZ));
        if (giant != null) {
            // The giant belongs to the cell holding its center; the rest of its block stays empty.
            Vec3 c = giant.center();
            return cellOf(c.x) == cellX && cellOf(c.y) == cellY && cellOf(c.z) == cellZ
                    ? List.of(giant) : List.of();
        }
        // How far up or down the sector's layer of planets this cell is: 0 in the middle, 1 at the edge.
        double edge = Math.abs(middleY - Sector.CENTER_Y) / sector.thickness();
        if (edge > 1.0) {
            return List.of();
        }

        long seed = Hashing.mix(sector.seed(), cellX, cellY, cellZ);
        SplittableRandom random = new SplittableRandom(seed);
        // Crowded at the middle height, sparse toward the top and bottom of the layer.
        double chance = sector.density() * STACKED_DENSITY * (1.0 - 0.6 * edge * edge);
        // The spawn always has a planet, so there's somewhere to start.
        boolean isArrivalCell = isArrivalCell(cellX, cellY, cellZ);
        if (!isArrivalCell && random.nextDouble() >= chance) {
            return List.of();
        }
        if (isArrivalCell) {
            return List.of(singlePlanet(sector, random, seed, cellX, cellY, cellZ, false));
        }
        double kind = random.nextDouble();
        if (kind < sector.gatewayChance()) {
            return gatewayGroup(sector, random, cellX, cellY, cellZ);
        }
        if (kind < sector.gatewayChance() + sector.hollowChance()) {
            return List.of(hollowPlanet(sector, random, seed, cellX, cellY, cellZ));
        }
        return List.of(singlePlanet(sector, random, seed, cellX, cellY, cellZ, true));
    }

    /** Every planet in a stack of cells, from the bottom of the sector's layer of planets to its top. */
    public static List<Planet> planetsInColumn(Galaxy galaxy, int cellX, int cellZ) {
        Sector sector = Sector.at(galaxy, cellX * (double) CELL_SIZE + CELL_SIZE / 2.0,
                cellZ * (double) CELL_SIZE + CELL_SIZE / 2.0);
        List<Planet> planets = new ArrayList<>();
        for (int cy = cellOf(Sector.CENTER_Y - sector.thickness()); cy <= cellOf(Sector.CENTER_Y + sector.thickness()); cy++) {
            planets.addAll(planetsInCell(galaxy, cellX, cy, cellZ));
        }
        return planets;
    }

    /** How many cells around the spawn {@link #allCells} looks through, along x and z. */
    static final int TEST_AREA_CELLS = 9;

    /**
     * The planets of every non-empty cell within {@link #TEST_AREA_CELLS} of the spawn
     * (slow: for tests and tools; space goes on forever past it).
     */
    static List<List<Planet>> allCells(Galaxy galaxy) {
        return allCells(galaxy, 1);
    }

    /**
     * Like {@link #allCells(long)}, around a different spot: area 1 is around the spawn, and
     * each next area is three sectors further along x (for tests that want several different
     * places).
     */
    static List<List<Planet>> allCells(Galaxy galaxy, int area) {
        int middle = (area - 1) * 3 * Sector.SIZE / CELL_SIZE;
        List<List<Planet>> cells = new ArrayList<>();
        for (int cx = middle - TEST_AREA_CELLS; cx <= middle + TEST_AREA_CELLS; cx++) {
            for (int cz = -TEST_AREA_CELLS; cz <= TEST_AREA_CELLS; cz++) {
                for (int cy = cellOf(MIN_Y); cy <= cellOf(MAX_Y); cy++) {
                    List<Planet> cell = planetsInCell(galaxy, cx, cy, cz);
                    if (!cell.isEmpty()) {
                        cells.add(cell);
                    }
                }
            }
        }
        return cells;
    }

    /** Whether this block of giant-planet cells is the one at the middle of the world. */
    static boolean isArrivalGroup(int gx, int gy, int gz) {
        return gx == groupOf(0) && gy == groupOf(cellOf(Sector.CENTER_Y)) && gz == groupOf(0);
    }

    /** Whether this planet is its realm's spawn (arrival) planet: normal or giant. */
    static boolean isArrival(Planet planet) {
        Vec3 c = planet.center();
        int cx = cellOf(c.x);
        int cy = cellOf(c.y);
        int cz = cellOf(c.z);
        return planet.isGiant() ? isArrivalGroup(groupOf(cx), groupOf(cy), groupOf(cz)) : isArrivalCell(cx, cy, cz);
    }

    /** Whether this is the cell of the spawn planet, at the middle of the world (when it isn't a giant). */
    static boolean isArrivalCell(int cellX, int cellY, int cellZ) {
        return cellX == 0 && cellY == cellOf(Sector.CENTER_Y) && cellZ == 0;
    }

    /** Every planet in the cells up to {@code cells} away from the one holding this position, along each axis. */
    public static List<Planet> planetsNear(Galaxy galaxy, Vec3 pos, int cells) {
        int cx = cellOf(pos.x);
        int cy = cellOf(pos.y);
        int cz = cellOf(pos.z);
        List<Planet> planets = new ArrayList<>();
        for (int x = cx - cells; x <= cx + cells; x++) {
            for (int y = cy - cells; y <= cy + cells; y++) {
                for (int z = cz - cells; z <= cz + cells; z++) {
                    planets.addAll(planetsInCell(galaxy, x, y, z));
                }
            }
        }
        // A giant reaches far past its own cell: add the ones whose block of cells is in view.
        for (int gx = groupOf(cx - cells); gx <= groupOf(cx + cells); gx++) {
            for (int gy = groupOf(cy - cells); gy <= groupOf(cy + cells); gy++) {
                for (int gz = groupOf(cz - cells); gz <= groupOf(cz + cells); gz++) {
                    Planet giant = giantInGroup(galaxy, gx, gy, gz);
                    if (giant != null && !planets.contains(giant)) {
                        planets.add(giant);
                    }
                }
            }
        }
        return planets;
    }

    /** The block of giant-planet cells a cell belongs to, along one axis. */
    public static int groupOf(int cell) {
        return Math.floorDiv(cell, GIANT_CELLS);
    }

    private record GroupKey(Galaxy galaxy, int x, int y, int z) {
    }

    private static final Map<GroupKey, Optional<Planet>> GIANTS = new ConcurrentHashMap<>();
    private static final int GIANT_CACHE_LIMIT = 4096;

    /** The giant planet filling this block of cells, or null when it holds normal planets. */
    public static Planet giantInGroup(Galaxy galaxy, int gx, int gy, int gz) {
        GroupKey key = new GroupKey(galaxy, gx, gy, gz);
        Optional<Planet> known = GIANTS.get(key);
        if (known == null) {
            if (GIANTS.size() > GIANT_CACHE_LIMIT) {
                GIANTS.clear();
            }
            known = Optional.ofNullable(makeGiant(galaxy, gx, gy, gz));
            GIANTS.put(key, known);
        }
        return known.orElse(null);
    }

    private static Planet makeGiant(Galaxy galaxy, int gx, int gy, int gz) {
        int span = GIANT_CELLS * CELL_SIZE;
        int x0 = gx * span;
        int y0 = gy * span;
        int z0 = gz * span;
        if (y0 < MIN_Y || y0 + span - 1 > MAX_Y) {
            return null;
        }
        // Inside the sector's layer of planets (by the block's middle), away from the spawn.
        double middleX = x0 + span / 2.0;
        double middleY = y0 + span / 2.0;
        double middleZ = z0 + span / 2.0;
        Sector sector = Sector.at(galaxy, middleX, middleZ);
        if (Math.abs(middleY - Sector.CENTER_Y) / sector.thickness() > 1.0) {
            return null;
        }
        // The block of cells at the middle of the world holds the spawn planet: a giant of the
        // realm's home kind in the overworld, a normal planet elsewhere.
        boolean home = isArrivalGroup(gx, gy, gz);
        if (home && !galaxy.realm().giantHome()) {
            return null;
        }
        long seed = Hashing.mix(sector.seed() ^ 0x61A47F1A2E7B3C5DL, gx, gy, gz);
        SplittableRandom random = new SplittableRandom(seed);
        double roll = random.nextDouble();
        if (!home && roll >= GIANT_CHANCE) {
            return null;
        }
        PlanetBiome biome = pickBiome(sector, random);
        if (home) {
            biome = BiomeCatalog.arrival(galaxy.realm());
        }
        // The spawn planet is always a rounded cube (flat faces to build on).
        boolean round = random.nextDouble() < GIANT_ROUND_CHANCE && !home;
        double size = random.nextDouble();
        double radius = round
                ? MIN_GIANT_RADIUS + size * (MAX_GIANT_SPHERE_RADIUS - MIN_GIANT_RADIUS)
                : MIN_GIANT_RADIUS + size * (MAX_GIANT_ROUNDED_HALF - MIN_GIANT_RADIUS);
        double bumpiness = seaBumpiness(biome.kind(), random.nextDouble(), radius);
        radius = Math.max(MIN_GIANT_RADIUS, Math.min(radius, MAX_GIANT_EXTENT / Planet.extentFactor(biome.kind(), bumpiness)));
        double extent = radius * Planet.extentFactor(biome.kind(), bumpiness);
        double strength = 0.8 + random.nextDouble() * 0.2;
        boolean caves = random.nextDouble() < 0.8;
        double room = Math.max(0.0, span - 2 * (extent + CELL_MARGIN + Trees.MAX_HEIGHT));
        Vec3 center = new Vec3(
                Math.floor(x0 + span / 2.0 - room / 2.0 + random.nextDouble() * room) + 0.5,
                Math.floor(y0 + span / 2.0 - room / 2.0 + random.nextDouble() * room) + 0.5,
                Math.floor(z0 + span / 2.0 - room / 2.0 + random.nextDouble() * room) + 0.5);
        return new Planet(seed, center, radius,
                round ? GravityField.Shape.SPHERE : GravityField.Shape.ROUNDED_CUBE, biome, bumpiness, strength, caves);
    }

    /** Share of single planets that are balls. */
    static final double ROUND_CHANCE = 0.25;
    /** Share of single planets that are donuts. */
    static final double DONUT_CHANCE = 0.10;
    /** Share of single planets that are plates. */
    static final double PLATE_CHANCE = 0.10;
    /** Smallest donut and plate (half their width), so the hole and the thickness stay walkable. */
    static final double MIN_RING_RADIUS = 14.0;

    /**
     * The shape of a single planet other than a cube or rounded cube, or null for those.
     * Rolled from its own hash, so the rest of the planet (size, place, caves) stays as before.
     */
    static GravityField.Shape specialShape(long seed) {
        double roll = Hashing.unit(seed ^ 0x5EA5EDB0A11L, 0, 0, 0);
        if (roll < ROUND_CHANCE) {
            return GravityField.Shape.SPHERE;
        }
        if (roll < ROUND_CHANCE + DONUT_CHANCE) {
            return GravityField.Shape.DONUT;
        }
        if (roll < ROUND_CHANCE + DONUT_CHANCE + PLATE_CHANCE) {
            return GravityField.Shape.PLATE;
        }
        return null;
    }

    /** A rounded cube (most planets), a sharp-edged cube, a ball, a donut or a plate. */
    private static Planet singlePlanet(Sector sector, SplittableRandom random, long seed, int cellX, int cellY,
            int cellZ, boolean varied) {
        Planet planet = cubePlanet(sector, random, seed, cellX, cellY, cellZ, varied);
        GravityField.Shape special = varied ? specialShape(seed) : null;
        if (special == null) {
            return planet;
        }
        double size = (planet.radius() - MIN_ROUNDED_HALF) / (MAX_ROUNDED_HALF - MIN_ROUNDED_HALF);
        size = Math.max(0.0, Math.min(1.0, size));
        double radius;
        double bumpiness = 0.0;
        if (special == GravityField.Shape.SPHERE) {
            radius = MIN_SPHERE_RADIUS + size * (MAX_SPHERE_RADIUS - MIN_SPHERE_RADIUS);
            double roll = Hashing.unit(seed ^ 0xB0B0L, 0, 0, 0);
            bumpiness = seaBumpiness(planet.biome().kind(), roll, radius);
            // Tall island hills and deep oceans must still fit in the cell like any other planet.
            radius = Math.min(radius, MAX_EXTENT / Planet.extentFactor(planet.biome().kind(), bumpiness));
        } else {
            radius = MIN_RING_RADIUS + size * (MAX_SPHERE_RADIUS - MIN_RING_RADIUS);
        }
        double extent = special == GravityField.Shape.SPHERE
                ? radius * Planet.extentFactor(planet.biome().kind(), bumpiness)
                : radius;
        Vec3 center = placeInCell(new SplittableRandom(seed ^ 0xC3A5C85C97CB3127L), cellX, cellY, cellZ,
                extent, extent, extent);
        boolean caves = special == GravityField.Shape.SPHERE && planet.caves();
        return new Planet(seed, center, radius, special, planet.biome(), bumpiness, planet.strength(), caves);
    }

    /**
     * How hilly a planet is, from a roll between 0 and 1. Island seas need big hills so some
     * rise out of the water, even on small planets; a deep ocean's floor stays gentle.
     */
    private static double seaBumpiness(PlanetKind kind, double roll, double radius) {
        if (kind.deepSea()) {
            return 0.04 + roll * 0.06;
        }
        if (kind.hasSea()) {
            return 0.16 + roll * 0.10;
        }
        if (kind.hasLakes()) {
            // Between dry ground and an island sea: hills high enough for lakes in the valleys.
            return (0.08 + roll * 0.08) * Math.min(1.0, radius / 14.0);
        }
        return (0.02 + roll * 0.08) * Math.min(1.0, radius / 14.0);
    }

    private static Planet cubePlanet(Sector sector, SplittableRandom random, long seed, int cellX, int cellY,
            int cellZ, boolean varied) {
        boolean cube = varied && random.nextDouble() < sector.cubeChance();
        PlanetBiome biome = pickBiome(sector, random);
        if (biome.kind().hasSea()) {
            if (!varied) {
                // Nobody arrives in the middle of a sea.
                biome = BiomeCatalog.arrival(sector.realm());
            } else {
                // A sea needs hills to make islands, and sharp cubes have none.
                cube = false;
            }
        }
        double size = biasedSize(random, sector.sizeBias());
        if (!varied) {
            // The spawn planet: medium-sized, of the realm's home kind (green with trees in the overworld).
            biome = BiomeCatalog.arrival(sector.realm());
            size = Math.max(size, 0.5);
        }
        double radius;
        double bumpiness;
        if (cube) {
            radius = Math.floor(MIN_CUBE_HALF + size * (MAX_CUBE_HALF - MIN_CUBE_HALF + 1)) + 0.5;
            bumpiness = 0.0;
        } else {
            radius = MIN_ROUNDED_HALF + size * (MAX_ROUNDED_HALF - MIN_ROUNDED_HALF);
            // Hills, as a share of the half size; small planets stay smoother.
            double roll = random.nextDouble();
            bumpiness = seaBumpiness(biome.kind(), roll, radius);
            radius = Math.min(radius, MAX_EXTENT / Planet.extentFactor(biome.kind(), bumpiness));
        }
        double extent = cube ? radius : radius * Planet.extentFactor(biome.kind(), bumpiness);
        double strength = 0.7 + random.nextDouble() * 0.3;
        // The arrival planet has no caves, so nobody lands in a hole.
        boolean caves = varied && radius >= MIN_CAVE_RADIUS && random.nextDouble() < 0.8;
        Vec3 center = placeInCell(random, cellX, cellY, cellZ, extent, extent, extent);
        return new Planet(seed, center, radius,
                cube ? GravityField.Shape.CUBE : GravityField.Shape.ROUNDED_CUBE, biome, bumpiness, strength, caves);
    }

    /** A big round or cube shell to explore inside, with a tunnel through its top and bottom. */
    private static Planet hollowPlanet(Sector sector, SplittableRandom random, long seed, int cellX, int cellY,
            int cellZ) {
        PlanetBiome biome = pickBiome(sector, random);
        double size = biasedSize(random, sector.sizeBias());
        double radius = MIN_HOLLOW_RADIUS + size * (MAX_SPHERE_RADIUS - MIN_HOLLOW_RADIUS);
        double strength = 0.7 + random.nextDouble() * 0.3;
        Vec3 center = placeInCell(random, cellX, cellY, cellZ, radius, radius, radius);
        // Half are hollow balls, half hollow cubes.
        GravityField.Shape shape = Hashing.unit(seed ^ 0x4011011CL, 0, 0, 0) < 0.5
                ? GravityField.Shape.HOLLOW : GravityField.Shape.HOLLOW_CUBE;
        return new Planet(seed, center, radius, shape, biome, 0.0, strength, false);
    }

    /**
     * Two planets in a row with one or two tiny planets between them. The gaps are small
     * enough to jump: big planet, tiny planet, (tiny planet,) big planet.
     */
    private static List<Planet> gatewayGroup(Sector sector, SplittableRandom random, int cellX, int cellY,
            int cellZ) {
        int tinyCount = random.nextDouble() < 0.4 ? 2 : 1;
        int count = tinyCount + 2;
        double[] radii = new double[count];
        double[] bumps = new double[count];
        double[] offsets = new double[count];
        for (int i = 0; i < count; i++) {
            boolean big = i == 0 || i == count - 1;
            radii[i] = big
                    ? MIN_PAIR_RADIUS + random.nextDouble() * (MAX_PAIR_RADIUS - MIN_PAIR_RADIUS)
                    : MIN_GATEWAY_RADIUS + random.nextDouble() * (MAX_GATEWAY_RADIUS - MIN_GATEWAY_RADIUS);
            // Nearly flat faces, so the gaps stay the same size all along.
            bumps[i] = big ? 0.02 : 0.0;
        }
        double cursor = 0.0;
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                cursor += radii[i - 1] + GATEWAY_GAP + radii[i];
            }
            offsets[i] = cursor;
        }
        double length = cursor;

        // In a row along x or z, so the rounded cubes face each other flat face to flat face.
        boolean alongX = random.nextBoolean();
        double sign = random.nextBoolean() ? 1.0 : -1.0;
        double dirX = alongX ? sign : 0.0;
        double dirY = 0.0;
        double dirZ = alongX ? 0.0 : sign;
        double halfX = 0.0;
        double halfY = 0.0;
        double halfZ = 0.0;
        for (int i = 0; i < count; i++) {
            double along = offsets[i] - length / 2.0;
            double extent = radii[i] * (1.0 + bumps[i]) + 1.0;
            halfX = Math.max(halfX, Math.abs(dirX * along) + extent);
            halfY = Math.max(halfY, Math.abs(dirY * along) + extent);
            halfZ = Math.max(halfZ, Math.abs(dirZ * along) + extent);
        }
        Vec3 middle = placeInCell(random, cellX, cellY, cellZ, halfX, halfY, halfZ);

        // Gateway gaps are measured from the ground, so no deep ocean here (it would fill them).
        PlanetBiome first = shallow(pickBiome(sector, random));
        PlanetBiome last = shallow(pickBiome(sector, random));
        List<Planet> planets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double along = offsets[i] - length / 2.0;
            Vec3 center = new Vec3(
                    Math.floor(middle.x + dirX * along) + 0.5,
                    Math.floor(middle.y + dirY * along) + 0.5,
                    Math.floor(middle.z + dirZ * along) + 0.5);
            boolean big = i == 0 || i == count - 1;
            // Tiny planets take after the planet they're closest to.
            PlanetBiome biome = i < count / 2.0 ? first : last;
            double strength = 0.7 + random.nextDouble() * 0.3;
            boolean caves = big && radii[i] >= MIN_CAVE_RADIUS && random.nextDouble() < 0.7;
            planets.add(new Planet(random.nextLong(), center, radii[i], GravityField.Shape.ROUNDED_CUBE, biome,
                    bumps[i], strength, caves));
        }
        return planets;
    }

    /**
     * A center for something that reaches this far from it along each axis, somewhere in the
     * cell with {@link #CELL_MARGIN} to spare. Centers sit in the middle of a block, so cubes
     * line up with the block grid.
     */
    private static Vec3 placeInCell(SplittableRandom random, int cellX, int cellY, int cellZ,
            double halfX, double halfY, double halfZ) {
        double roomX = Math.max(0.0, CELL_SIZE - 2 * (halfX + CELL_MARGIN));
        double roomY = Math.max(0.0, CELL_SIZE - 2 * (halfY + CELL_MARGIN));
        double roomZ = Math.max(0.0, CELL_SIZE - 2 * (halfZ + CELL_MARGIN));
        double x = cellX * (double) CELL_SIZE + halfX + CELL_MARGIN + random.nextDouble() * roomX;
        double y = cellY * (double) CELL_SIZE + halfY + CELL_MARGIN + random.nextDouble() * roomY;
        double z = cellZ * (double) CELL_SIZE + halfZ + CELL_MARGIN + random.nextDouble() * roomZ;
        return new Vec3(Math.floor(x) + 0.5, Math.floor(y) + 0.5, Math.floor(z) + 0.5);
    }

    /** Every planet whose blocks (trees included) could reach into this box (block coordinates, inclusive). */
    public static List<Planet> planetsTouching(Galaxy galaxy, int minX, int minZ, int maxX, int maxZ) {
        int reach = (int) Math.ceil(MAX_REACH) + 1;
        List<Planet> planets = new ArrayList<>();
        for (int cx = cellOf(minX - reach); cx <= cellOf(maxX + reach); cx++) {
            for (int cz = cellOf(minZ - reach); cz <= cellOf(maxZ + reach); cz++) {
                for (Planet planet : planetsInColumn(galaxy, cx, cz)) {
                    if (planet.isGiant()) {
                        continue;
                    }
                    double r = planet.reach();
                    Vec3 c = planet.center();
                    if (c.x + r >= minX && c.x - r <= maxX + 1
                            && c.z + r >= minZ && c.z - r <= maxZ + 1) {
                        planets.add(planet);
                    }
                }
            }
        }
        int giantReach = (int) Math.ceil(MAX_GIANT_REACH) + 1;
        for (int gx = groupOf(cellOf(minX - giantReach)); gx <= groupOf(cellOf(maxX + giantReach)); gx++) {
            for (int gz = groupOf(cellOf(minZ - giantReach)); gz <= groupOf(cellOf(maxZ + giantReach)); gz++) {
                for (int gy = groupOf(cellOf(MIN_Y)); gy <= groupOf(cellOf(MAX_Y)); gy++) {
                    Planet giant = giantInGroup(galaxy, gx, gy, gz);
                    if (giant == null) {
                        continue;
                    }
                    double r = giant.reach();
                    Vec3 c = giant.center();
                    if (c.x + r >= minX && c.x - r <= maxX + 1 && c.z + r >= minZ && c.z - r <= maxZ + 1) {
                        planets.add(giant);
                    }
                }
            }
        }
        return planets;
    }

    /** The spawn planet, at the middle of the world, where new players start. */
    public static Planet arrivalPlanet(Galaxy galaxy) {
        Planet giant = giantInGroup(galaxy, groupOf(0), groupOf(cellOf(Sector.CENTER_Y)), groupOf(0));
        if (giant != null) {
            return giant;
        }
        return planetsInCell(galaxy, 0, cellOf(Sector.CENTER_Y), 0).get(0);
    }

    /** A size from 0 (smallest) to 1 (biggest): small planets are most common. */
    private static double biasedSize(SplittableRandom random, double bias) {
        double roll = random.nextDouble();
        // bias -1 squares the roll (more small planets), +1 square-roots it (more big ones).
        double power = Math.pow(2.0, -bias) * 1.6;
        return Math.pow(roll, power);
    }

    private static PlanetBiome shallow(PlanetBiome biome) {
        return biome.kind().deepSea() ? biome.as(PlanetKind.OCEAN) : biome;
    }

    /**
     * Picks a planet's kind (land, sea...) by the sector's weights, then one of the biomes of
     * that kind (see {@link BiomeCatalog#pick}). Uses one roll, so the rest of the layout
     * draws the same numbers whatever biomes the pack has.
     */
    private static PlanetBiome pickBiome(Sector sector, SplittableRandom random) {
        double roll = random.nextDouble();
        int total = 0;
        for (PlanetKind kind : PlanetKind.values()) {
            total += sector.kindWeight(kind);
        }
        double pick = roll * total;
        for (PlanetKind kind : PlanetKind.values()) {
            int weight = sector.kindWeight(kind);
            if (pick < weight) {
                return BiomeCatalog.pick(kind, sector, pick / weight);
            }
            pick -= weight;
        }
        return BiomeCatalog.arrival(sector.realm());
    }

    /** Forgets every planet worked out so far (the server loaded another list of biomes). */
    static void clearCaches() {
        GIANTS.clear();
        PlanetLight.clearCache();
    }
}
