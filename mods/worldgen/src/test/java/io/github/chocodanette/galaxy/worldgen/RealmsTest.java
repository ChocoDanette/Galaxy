package io.github.chocodanette.galaxy.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityField;

/** The three galaxies (overworld, Nether, End), their own kinds of planets, shrines and gates. */
class RealmsTest {
    private static final long WORLD_SEED = 123456789L;

    private static Galaxy galaxy(Realm realm) {
        return new Galaxy(WORLD_SEED, realm);
    }

    private static List<Planet> planetsOf(Galaxy galaxy, int area) {
        List<Planet> planets = new ArrayList<>();
        GalaxyLayout.allCells(galaxy, area).forEach(planets::addAll);
        return planets;
    }

    @Test
    void everyRealmOnlyHasItsOwnKindsOfPlanets() {
        for (Realm realm : Realm.values()) {
            Set<PlanetKind> seen = EnumSet.noneOf(PlanetKind.class);
            for (int area = 1; area <= 3; area++) {
                for (Planet p : planetsOf(galaxy(realm), area)) {
                    assertEquals(realm, p.kind().realm(), realm + " has a " + p.biome() + " planet");
                    assertTrue(BiomeCatalog.of(realm).stream().anyMatch(b -> b.key().equals(p.biome().key())),
                            realm + " has a " + p.biome() + " planet");
                    seen.add(p.kind());
                }
            }
            assertEquals(Set.copyOf(realm.kinds()), seen, realm + " is missing some kinds of planets");
        }
    }

    @Test
    void noNetherOrEndBiomesInTheOverworld() {
        assertEquals(Realm.NETHER, PlanetBiome.of("basalt_deltas").kind().realm());
        assertEquals(Realm.NETHER, PlanetBiome.of("basalt_deltas").as(PlanetKind.LAVA_SEA).kind().realm());
        assertEquals(Realm.END, PlanetBiome.of("end_midlands").kind().realm());
        assertTrue(BiomeCatalog.of(Realm.OVERWORLD).stream().noneMatch(b -> b.kind().realm() != Realm.OVERWORLD));
    }

    @Test
    void realmsHaveDifferentLayouts() {
        Vec3 a = GalaxyLayout.arrivalPlanet(galaxy(Realm.OVERWORLD)).center();
        Vec3 b = GalaxyLayout.arrivalPlanet(galaxy(Realm.NETHER)).center();
        Vec3 c = GalaxyLayout.arrivalPlanet(galaxy(Realm.END)).center();
        assertTrue(!a.equals(b) || !b.equals(c));
        assertNotEquals(planetsOf(galaxy(Realm.OVERWORLD), 1).get(0).center(),
                planetsOf(galaxy(Realm.NETHER), 1).get(0).center());
        // The overworld keeps the layout it had before the other realms came back.
        assertEquals(WORLD_SEED, galaxy(Realm.OVERWORLD).seed());
    }

    @Test
    void arrivalPlanetsAreTheRealmsHomeKind() {
        for (Realm realm : Realm.values()) {
            for (int number = 1; number <= 20; number++) {
                Planet arrival = GalaxyLayout.arrivalPlanet(new Galaxy(WORLD_SEED + number, realm));
                assertEquals(realm.homeKind(), arrival.kind());
                assertEquals(BiomeCatalog.arrival(realm), arrival.biome());
                assertTrue(!arrival.hasSea());
                assertEquals(realm == Realm.END ? Shrines.Kind.RETURN : null, Shrines.of(arrival), realm + " " + number);
            }
        }
    }

    @Test
    void theEndsReturnPortalSitsOnTopBesideTheArrivalSpot() {
        for (int number = 1; number <= 20; number++) {
            Planet arrival = GalaxyLayout.arrivalPlanet(new Galaxy(WORLD_SEED + number, Realm.END));
            var portal = Shrines.platformCenter(arrival);
            Vec3 spot = arrival.landingSpot();
            assertEquals(Shrines.RETURN_OFFSET, portal.getX() - (int) Math.floor(spot.x));
            assertTrue(Math.abs(portal.getY() - spot.y) <= 3, "portal far below the arrival spot: " + portal + " " + spot);
            assertNotNull(arrival.materialAt(portal.getX(), portal.getY(), portal.getZ()));
        }
    }

    @Test
    void shrinesAndGatesAppearInTheirRealms() {
        int ember = 0;
        int voids = 0;
        int gates = 0;
        for (int area = 2; area <= 6; area++) {
            for (Planet p : planetsOf(galaxy(Realm.NETHER), area)) {
                if (Shrines.of(p) == Shrines.Kind.EMBER) {
                    ember++;
                }
            }
            for (Planet p : planetsOf(galaxy(Realm.END), area)) {
                if (Shrines.of(p) == Shrines.Kind.VOID) {
                    voids++;
                }
            }
            int here = 0;
            for (Planet p : planetsOf(galaxy(Realm.OVERWORLD), area)) {
                Shrines.Kind kind = Shrines.of(p);
                assertTrue(kind == null || kind == Shrines.Kind.GATE, "overworld shrine " + kind);
                if (kind == Shrines.Kind.GATE) {
                    here++;
                    assertTrue(Math.hypot(p.center().x, p.center().z) >= Shrines.GATE_MIN_DISTANCE);
                    assertTrue(GalaxyPortals.canHoldPortal(p));
                }
            }
            System.out.println("GATES in area " + area + ": " + here);
            assertTrue(here >= 1, "no End gate in area " + area);
            gates += here;
        }
        System.out.println("EMBER " + ember + " VOID " + voids + " GATES " + gates);
        assertTrue(ember >= 5 && voids >= 5, "ember " + ember + " void " + voids);
        // No gate near the spawn.
        for (Planet p : planetsOf(galaxy(Realm.OVERWORLD), 1)) {
            if (Math.hypot(p.center().x, p.center().z) < Shrines.GATE_MIN_DISTANCE) {
                assertNotEquals(Shrines.Kind.GATE, Shrines.of(p));
            }
        }
    }

    @Test
    void theOverworldHasObsidianHeartsAndLavaLakes() {
        int hearts = 0;
        int lakes = 0;
        int ponds = 0;
        for (int area = 1; area <= 3; area++) {
            for (Planet p : planetsOf(galaxy(Realm.OVERWORLD), area)) {
                if (p.hasObsidianHeart()) {
                    hearts++;
                    if (area == 1 && hearts < 3) {
                        System.out.println("OBSIDIAN HEART at " + p.center());
                    }
                    Vec3 c = p.center();
                    assertEquals(Material.HEART, p.materialAt((int) Math.floor(c.x) + 1, (int) Math.floor(c.y),
                            (int) Math.floor(c.z)), "no obsidian at the heart of " + p);
                }
                Planet.Lake lake = p.lake();
                if (lake == null) {
                    continue;
                }
                if (lake.water()) {
                    ponds++;
                } else {
                    lakes++;
                }
                if (area == 1) {
                    System.out.println((lake.water() ? "POND" : "LAVA LAKE") + " at " + lake.x() + " "
                            + lake.level() + " " + lake.z());
                }
                assertEquals(PlanetKind.LAND, p.kind());
                assertEquals(!lake.water(), p.biome().is(PlanetBiome.DRY), "lava lakes only on dry planets: " + p.biome());
                // Never sunk under the planet's own lakes or sea (it would cut a dry shaft through them).
                for (int x = lake.x() - lake.radius(); x <= lake.x() + lake.radius(); x++) {
                    for (int z = lake.z() - lake.radius(); z <= lake.z() + lake.radius(); z++) {
                        for (int y = lake.level() + 1; y <= lake.level() + 24; y++) {
                            assertTrue(!lake.covers(x, z) || !p.liquidAt(x, y, z), "pond under water at " + x + " " + y + " " + z);
                        }
                    }
                }
                // The pool holds: every lava block has lava or ground beside and under it.
                for (int x = lake.x() - 4; x <= lake.x() + 4; x++) {
                    for (int z = lake.z() - 4; z <= lake.z() + 4; z++) {
                        for (int y = lake.level() - 1; y <= lake.level(); y++) {
                            if (p.lakeLiquidAt(x, y, z) == null) {
                                continue;
                            }
                            int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}};
                            for (int[] d : sides) {
                                int nx = x + d[0];
                                int ny = y + d[1];
                                int nz = z + d[2];
                                assertTrue(p.lakeLiquidAt(nx, ny, nz) != null
                                        || (p.materialAt(nx, ny, nz) != null && !p.overLakeAt(nx, ny, nz)),
                                        "liquid leaks out of the lake at " + nx + " " + ny + " " + nz);
                            }
                        }
                    }
                }
                Vec3 spot = p.landingSpot();
                assertTrue(p.lakeLiquidAt((int) Math.floor(spot.x), (int) Math.floor(spot.y) - 1,
                        (int) Math.floor(spot.z)) == null, "landing spot over the lake");
                for (Planet.TreeBlock tree : p.trees()) {
                    assertTrue(!p.overLakeAt(tree.x(), tree.y(), tree.z())
                            && p.lakeLiquidAt(tree.x(), tree.y(), tree.z()) == null, "tree in the lake at " + tree);
                }
            }
        }
        System.out.println("OBSIDIAN HEARTS " + hearts + " LAVA LAKES " + lakes + " PONDS " + ponds);
        assertTrue(ponds >= 3, "only " + ponds + " ponds");
        for (long seed : new long[] {1L, 42L, 123456789L, -7L, 99999L}) {
            Planet home = GalaxyLayout.arrivalPlanet(new Galaxy(seed, Realm.OVERWORLD));
            assertEquals(GravityField.Shape.ROUNDED_CUBE, home.shape(), "spawn planet shape for seed " + seed);
            assertEquals(PlanetBiome.of("plains"), home.biome());
        }
        assertTrue(hearts >= 10, "only " + hearts + " obsidian hearts");
        assertTrue(lakes >= 3, "only " + lakes + " lava lakes");
        for (Realm realm : new Realm[] {Realm.NETHER, Realm.END}) {
            for (Planet p : planetsOf(galaxy(realm), 1)) {
                assertTrue(!p.hasObsidianHeart() && p.lake() == null);
            }
        }
    }

    @Test
    void onlyTheOverworldSpawnPlanetIsAGiant() {
        assertTrue(GalaxyLayout.arrivalPlanet(galaxy(Realm.OVERWORLD)).isGiant());
        assertTrue(!GalaxyLayout.arrivalPlanet(galaxy(Realm.NETHER)).isGiant());
        assertTrue(!GalaxyLayout.arrivalPlanet(galaxy(Realm.END)).isGiant());
        Vec3 spawn = GalaxyLayout.arrivalPlanet(galaxy(Realm.OVERWORLD)).center();
        System.out.println("SPAWN GIANT at " + spawn + " landing " + GalaxyLayout.arrivalPlanet(galaxy(Realm.OVERWORLD)).landingSpot());
    }

    @Test
    void generatedLeavesKnowTheirDistanceToATrunk() {
        // Our own trees only grow inside hollow planets now (biome trees grow outside).
        Planet home = new Planet(7L, net.minecraft.world.phys.Vec3.ZERO, 30, io.github.chocodanette.galaxy.gravity.GravityField.Shape.HOLLOW,
                PlanetBiome.of("plains"), 0.0, 1.0);
        int leaves = 0;
        int kept = 0;
        java.util.Map<Long, Planet.TreeBlock> byPos = new java.util.HashMap<>();
        for (Planet.TreeBlock block : home.trees()) {
            byPos.put(net.minecraft.core.BlockPos.asLong(block.x(), block.y(), block.z()), block);
        }
        for (Planet.TreeBlock block : home.trees()) {
            if (block.part() != Trees.Part.LEAVES && block.part() != Trees.Part.LEAVES_ALT) {
                continue;
            }
            leaves++;
            assertTrue(block.distance() >= 1 && block.distance() <= Planet.LEAF_DECAY_DISTANCE);
            if (block.distance() >= Planet.LEAF_DECAY_DISTANCE) {
                kept++;
                continue;
            }
            // Some neighbour is one step closer to a trunk (or is the trunk), as vanilla counts.
            boolean closer = false;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                Planet.TreeBlock next = byPos.get(net.minecraft.core.BlockPos.asLong(block.x() + d.getStepX(),
                        block.y() + d.getStepY(), block.z() + d.getStepZ()));
                if (next != null && (next.part() == Trees.Part.TRUNK ? block.distance() == 1
                        : next.part() != Trees.Part.LIGHT && next.distance() == block.distance() - 1)) {
                    closer = true;
                }
            }
            assertTrue(closer, "leaf distance doesn't add up at " + block);
        }
        System.out.println("LEAVES " + leaves + " kept for good " + kept);
        home.trees().stream().filter(b -> b.part() == Trees.Part.TRUNK && b.up() == net.minecraft.core.Direction.UP)
                .limit(1).forEach(b -> System.out.println("TRUNK at " + b));
        assertTrue(leaves > 100);
        assertTrue(kept < leaves / 20, "too many leaves far from a trunk: " + kept);
    }

    /** Prints where to find shrines and gates, for testing on a server with this seed. */
    @Test
    void printShrines() {
        for (Realm realm : Realm.values()) {
            for (Planet p : planetsOf(galaxy(realm), realm == Realm.OVERWORLD ? 2 : 1)) {
                Shrines.Kind kind = Shrines.of(p);
                if (kind != null) {
                    System.out.println("SHRINE " + realm + " " + kind + " at " + Shrines.platformCenter(p).toShortString());
                }
            }
        }
    }

    @Test
    void verdantPlanetsHaveLakesInTheirValleys() {
        int planets = 0;
        double wetTotal = 0;
        java.util.List<Planet> sample = new java.util.ArrayList<>(planetsOf(galaxy(Realm.OVERWORLD), 1));
        sample.add(GalaxyLayout.arrivalPlanet(galaxy(Realm.OVERWORLD)));
        for (Planet p : sample) {
            if (!p.hasLakes() || p.radius() < 12) {
                continue;
            }
            int wet = 0;
            int all = 0;
            int half = (int) (p.radius() * 0.6);
            for (int dx = -half; dx <= half; dx += 2) {
                for (int dz = -half; dz <= half; dz += 2) {
                    int x = (int) Math.floor(p.center().x) + dx;
                    int z = (int) Math.floor(p.center().z) + dz;
                    int top = p.topY(x, z);
                    if (top == Integer.MIN_VALUE) {
                        continue;
                    }
                    all++;
                    if (p.liquidAt(x, top + 1, z)) {
                        wet++;
                    }
                }
            }
            if (all > 0) {
                planets++;
                wetTotal += (double) wet / all;
                System.out.println("LAKES " + p.center() + " r=" + (int) p.radius() + " bump=" + p.bumpiness() + " wet " + wet + "/" + all);
            }
        }
        double average = wetTotal / planets;
        System.out.println("LAKES average wet share " + average + " over " + planets);
        assertTrue(planets >= 3, "only " + planets + " planets with lakes");
        assertTrue(average > 0.08 && average < 0.45, "lake share " + average);
        Planet home = GalaxyLayout.arrivalPlanet(galaxy(Realm.OVERWORLD));
        assertEquals(GravityField.Shape.ROUNDED_CUBE, home.shape());
        assertTrue(home.hasLakes());
        Vec3 spot = home.landingSpot();
        assertTrue(!home.liquidAt((int) Math.floor(spot.x), (int) Math.floor(spot.y), (int) Math.floor(spot.z)), "spawn in a lake");
    }
}
