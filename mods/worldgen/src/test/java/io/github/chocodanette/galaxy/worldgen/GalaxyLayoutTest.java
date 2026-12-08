package io.github.chocodanette.galaxy.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityField;
import io.github.chocodanette.galaxy.gravity.GravityMath;

class GalaxyLayoutTest {
    private static final Galaxy SEED = Galaxy.overworld(123456789L);

    private static List<Planet> planetsOfGalaxy(Galaxy seed, int number) {
        List<Planet> planets = new ArrayList<>();
        GalaxyLayout.allCells(seed, number).forEach(planets::addAll);
        return planets;
    }

    @Test
    void sameSeedGivesSamePlanets() {
        assertEquals(planetsOfGalaxy(SEED, 1), planetsOfGalaxy(SEED, 1));
    }

    @Test
    void differentSeedsAndGalaxiesDiffer() {
        assertNotEquals(planetsOfGalaxy(SEED, 1), planetsOfGalaxy(Galaxy.overworld(123456790L), 1));
        assertNotEquals(Sector.of(SEED, 0, 0), Sector.of(SEED, 1, 0));
        assertNotEquals(planetsOfGalaxy(SEED, 1).get(0).center().x, planetsOfGalaxy(SEED, 2).get(0).center().x);
    }

    @Test
    void galaxyHasManyVariedPlanets() {
        List<Planet> planets = planetsOfGalaxy(SEED, 1);
        assertTrue(planets.size() > 50, "only " + planets.size() + " planets");
        Set<GravityField.Shape> shapes = EnumSet.noneOf(GravityField.Shape.class);
        Set<PlanetTheme> themes = EnumSet.noneOf(PlanetTheme.class);
        double smallest = Double.MAX_VALUE;
        double biggest = 0;
        for (Planet p : planets) {
            shapes.add(p.shape());
            themes.add(p.theme());
            smallest = Math.min(smallest, p.radius());
            biggest = Math.max(biggest, p.radius());
        }
        assertEquals(EnumSet.allOf(GravityField.Shape.class), shapes);
        assertTrue(themes.size() >= 4, "themes: " + themes);
        assertTrue(biggest > smallest * 2, "sizes " + smallest + " to " + biggest);
    }

    @Test
    void planetsStayInsideTheirCellAndTheWorld() {
        for (int number = 1; number <= 5; number++) {
            for (Planet p : planetsOfGalaxy(SEED, number)) {
                Vec3 c = p.center();
                double e = p.extent();
                if (p.isGiant()) {
                    double r = p.reach();
                    assertEquals(group(c.x - r), group(c.x + r), "x crosses giant block: " + p);
                    assertEquals(group(c.y - r), group(c.y + r), "y crosses giant block: " + p);
                    assertEquals(group(c.z - r), group(c.z + r), "z crosses giant block: " + p);
                    assertTrue(c.y - e >= GalaxyLayout.MIN_Y && c.y + e <= GalaxyLayout.MAX_Y, "outside height: " + p);
                    continue;
                }
                assertEquals(GalaxyLayout.cellOf(c.x - e), GalaxyLayout.cellOf(c.x + e), "x crosses cell: " + p);
                assertEquals(GalaxyLayout.cellOf(c.z - e), GalaxyLayout.cellOf(c.z + e), "z crosses cell: " + p);
                assertEquals(GalaxyLayout.cellOf(c.y - e), GalaxyLayout.cellOf(c.y + e), "y crosses cell: " + p);
                assertTrue(c.y - e >= GalaxyLayout.MIN_Y && c.y + e <= GalaxyLayout.MAX_Y, "outside height: " + p);
                assertTrue(e <= GalaxyLayout.MAX_EXTENT + 1.0e-9);
            }
        }
    }

    @Test
    void spaceGoesOnForever() {
        // Planets far out in every direction, and the middle of the world always holds the spawn planet.
        assertTrue(GalaxyLayout.arrivalPlanet(SEED).isGiant());
        for (int far : new int[] {50_000, -200_000, 1_000_000}) {
            int cell = GalaxyLayout.cellOf(far);
            int found = 0;
            for (int dx = 0; dx < 6; dx++) {
                for (int dz = 0; dz < 6; dz++) {
                    found += GalaxyLayout.planetsInColumn(SEED, cell + dx, cell - dz).size();
                }
            }
            assertTrue(found > 10, "only " + found + " planets near " + far);
        }
        // Nothing far above or below the layer of planets.
        assertEquals(List.of(), GalaxyLayout.planetsInCell(SEED, 3, GalaxyLayout.cellOf(GalaxyLayout.MAX_Y - 10), 3));
    }

    @Test
    void sectorsCoverTheSpawnFromTheMiddle() {
        assertEquals(0, Sector.sectorOf(0));
        assertEquals(0, Sector.sectorOf(-Sector.SIZE / 2));
        assertEquals(-1, Sector.sectorOf(-Sector.SIZE / 2 - 1));
        assertEquals(1, Sector.sectorOf(Sector.SIZE / 2));
        // A block of giant-planet cells never straddles two sectors.
        assertEquals(0, (Sector.SIZE / 2) % (GalaxyLayout.GIANT_CELLS * GalaxyLayout.CELL_SIZE));
    }

    @Test
    void arrivalPlanetHasGroundAndGravity() {
        for (int number = 1; number <= 20; number++) {
            Planet planet = GalaxyLayout.arrivalPlanet(Galaxy.overworld(123456789L + number));
            Vec3 spot = planet.landingSpot();
            int x = (int) Math.floor(spot.x);
            int y = (int) Math.floor(spot.y);
            int z = (int) Math.floor(spot.z);
            assertNotNull(planet.materialAt(x, y - 1, z), "no ground under landing spot");
            assertFalse(planet.hasSea(), "nobody arrives in a sea");
            assertEquals(PlanetTheme.VERDANT, planet.theme(), "the spawn planet is green");
            assertTrue(planet.isGiant(), "the spawn planet is a giant");
            assertTrue(planet.theme().biomePlants(), "the spawn planet gets its biome's trees and plants");
            for (Planet.TreeBlock tree : planet.trees()) {
                boolean blocks = tree.x() == x && tree.z() == z && tree.y() >= y && tree.y() <= y + 2;
                assertFalse(blocks, "a tree at the spawn: " + tree);
            }
            assertNull(planet.materialAt(x, y, z));
            assertNull(planet.materialAt(x, y + 1, z));
            GravityField field = planet.gravityField();
            assertTrue(field.contains(spot));
            Vec3 down = GravityMath.downDirection(List.of(field), spot);
            assertTrue(down.y < -0.9, "gravity at the landing spot should point down, got " + down);
        }
    }

    @Test
    void sphereIsSolidInsideWithLayers() {
        Planet planet = new Planet(42L, new Vec3(0.5, 100.5, 0.5), 15, GravityField.Shape.SPHERE,
                PlanetTheme.VERDANT, 0.0, 1.0);
        assertEquals(Material.TOP, planet.materialAt(0, 115, 0));
        assertEquals(Material.SIDE, planet.materialAt(15, 100, 0));
        assertEquals(Material.SOIL, planet.materialAt(0, 113, 0));
        assertNull(planet.materialAt(0, 116, 0));
        assertNull(planet.materialAt(11, 111, 0));
        assertEquals(Material.CENTER, planet.materialAt(0, 100, 0), "bedrock at the very center");
        Material core = planet.materialAt(1, 100, 0);
        assertTrue(core == Material.CORE || core.ore() != null, "core is " + core);
        assertEquals(115, planet.topY(0, 0));
    }

    @Test
    void cubeHasFlatFaces() {
        Planet cube = new Planet(7L, new Vec3(0.5, 100.5, 0.5), 6.5, GravityField.Shape.CUBE,
                PlanetTheme.ROCKY, 0.0, 1.0);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                assertEquals(106, cube.topY(x, z));
                assertEquals(Material.TOP, cube.materialAt(x, 106, z));
                assertEquals(Material.SIDE, cube.materialAt(x, 94, z));
            }
        }
        assertNull(cube.materialAt(7, 100, 0));
    }

    @Test
    void oresAppearAndDeepOresStayDeep() {
        Planet planet = new Planet(99L, new Vec3(0.5, 100.5, 0.5), 25, GravityField.Shape.SPHERE,
                PlanetTheme.CRYSTAL, 0.0, 1.0);
        int ores = 0;
        for (int x = -25; x <= 25; x++) {
            for (int y = 75; y <= 125; y++) {
                for (int z = -25; z <= 25; z++) {
                    Material m = planet.materialAt(x, y, z);
                    if (m == null || m.ore() == null) {
                        continue;
                    }
                    ores++;
                    double depth = 25 - Math.sqrt(x * x + (y - 100) * (y - 100) + z * z);
                    assertTrue(depth / 25 >= m.ore().minDepth - 0.05, m + " too shallow at depth " + depth);
                }
            }
        }
        assertTrue(ores > 100, "only " + ores + " ore blocks");
    }

    private static int group(double coordinate) {
        return GalaxyLayout.groupOf(GalaxyLayout.cellOf(coordinate));
    }

    @Test
    void giantPlanetsAppearAloneInTheirBlockOfCells() {
        int giants = 0;
        for (int number = 1; number <= 5; number++) {
            List<Planet> planets = planetsOfGalaxy(SEED, number);
            for (Planet giant : planets) {
                if (!giant.isGiant()) {
                    continue;
                }
                giants++;
                assertTrue(giant.shape() == GravityField.Shape.SPHERE
                        || giant.shape() == GravityField.Shape.ROUNDED_CUBE, giant.toString());
                for (Planet other : planets) {
                    if (other != giant) {
                        assertTrue(other.center().distanceTo(giant.center()) > giant.reach() + other.reach(),
                                "overlaps giant: " + other);
                    }
                }
                // A chunk on the giant's ground, far from its center cell, still finds it.
                int x = (int) Math.floor(giant.center().x + giant.radius() * 0.9);
                int z = (int) Math.floor(giant.center().z);
                assertTrue(GalaxyLayout.planetsTouching(SEED, x, z, x + 15, z + 15).contains(giant));
                assertTrue(GalaxyLayout.planetsNear(SEED, new Vec3(x, giant.center().y, z), 1).contains(giant));
            }
        }
        assertTrue(giants > 0, "no giant planets in 5 galaxies");
    }

    @Test
    void chunkQueryFindsEveryPlanetThatReachesIt() {
        Planet planet = GalaxyLayout.arrivalPlanet(SEED);
        int x = (int) Math.floor(planet.center().x);
        int z = (int) Math.floor(planet.center().z);
        int chunkMinX = Math.floorDiv(x, 16) * 16;
        int chunkMinZ = Math.floorDiv(z, 16) * 16;
        assertTrue(GalaxyLayout.planetsTouching(SEED, chunkMinX, chunkMinZ, chunkMinX + 15, chunkMinZ + 15).contains(planet));
    }

    @Test
    void roundedCubeHasFlatFacesAndRoundEdges() {
        Planet planet = new Planet(3L, new Vec3(0.5, 100.5, 0.5), 15, GravityField.Shape.ROUNDED_CUBE,
                PlanetTheme.VERDANT, 0.0, 1.0);
        double bevel = GravityField.roundedBevel(15);
        int flat = (int) (15 - bevel) - 1;
        // The top face is flat across its whole middle part.
        for (int x = -flat; x <= flat; x++) {
            for (int z = -flat; z <= flat; z++) {
                assertEquals(115, planet.topY(x, z), "top at " + x + " " + z);
            }
        }
        // The corner is cut round: the block at the very corner of the bounding box is empty.
        assertNull(planet.materialAt(14, 114, 14));
        // On the middle of a face gravity points straight into it.
        GravityField field = planet.gravityField();
        Vec3 down = GravityMath.downDirection(List.of(field), new Vec3(3.5, 116.0, -2.5));
        assertEquals(-1.0, down.y, 1.0e-9);
        Vec3 side = GravityMath.downDirection(List.of(field), new Vec3(16.0, 101.0, 4.0));
        assertEquals(-1.0, side.x, 1.0e-9);
    }
}
