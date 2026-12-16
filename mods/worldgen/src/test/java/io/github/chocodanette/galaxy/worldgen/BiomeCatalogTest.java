package io.github.chocodanette.galaxy.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Planets are real biomes: every biome of a dimension shows up, each with the right kind of planet. */
class BiomeCatalogTest {
    private static final Galaxy GALAXY = Galaxy.overworld(1234L);

    @Test
    void everyKindHasBiomes() {
        for (PlanetKind kind : PlanetKind.values()) {
            List<PlanetBiome> biomes = BiomeCatalog.ofKind(kind);
            assertFalse(biomes.isEmpty(), kind + " has no biome");
            for (PlanetBiome biome : biomes) {
                assertEquals(kind, biome.kind());
                assertEquals(kind.realm(), biome.kind().realm());
            }
        }
        assertEquals(PlanetKind.OCEAN, PlanetBiome.of("river").kind());
        assertEquals(PlanetKind.DEEP_OCEAN, PlanetBiome.of("deep_ocean").kind());
        assertTrue(PlanetBiome.of("desert").is(PlanetBiome.DRY));
        assertTrue(PlanetBiome.of("badlands").is(PlanetBiome.ROCKY));
    }

    @Test
    void planetsShowManyBiomes() {
        Set<PlanetBiome> seen = new HashSet<>();
        for (Planet planet : GalaxyLayout.allCells(GALAXY).stream().flatMap(List::stream).toList()) {
            assertEquals(Realm.OVERWORLD, planet.kind().realm());
            assertTrue(BiomeCatalog.of(Realm.OVERWORLD).stream().anyMatch(b -> b.key().equals(planet.biome().key())),
                    planet.biome() + " is not an overworld biome");
            seen.add(planet.biome().as(planet.biome().kind()));
        }
        assertTrue(seen.size() >= 25, "only " + seen.size() + " biomes: " + seen);
    }

    @Test
    void spawnPlanetIsPlains() {
        Planet home = GalaxyLayout.arrivalPlanet(GALAXY);
        assertEquals(PlanetBiome.plains(), home.biome());
    }

    @Test
    void pickIsStable() {
        Sector sector = Sector.at(GALAXY, 3000, -2000);
        for (int i = 0; i < 50; i++) {
            double roll = i / 50.0;
            assertEquals(BiomeCatalog.pick(PlanetKind.LAND, sector, roll), BiomeCatalog.pick(PlanetKind.LAND, sector, roll));
        }
    }
}
