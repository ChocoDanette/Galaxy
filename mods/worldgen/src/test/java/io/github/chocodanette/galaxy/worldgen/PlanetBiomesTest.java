package io.github.chocodanette.galaxy.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityField;

class PlanetBiomesTest {
    @Test
    void everyKindOfPlanetHasABiomeOfItsOwnDimension() {
        for (PlanetTheme theme : PlanetTheme.values()) {
            assertFalse(PlanetBiomes.choices(theme).isEmpty(), theme + " has no biome");
            for (PlanetBiomes.Choice choice : PlanetBiomes.choices(theme)) {
                assertTrue(PlanetBiomes.possible(theme.realm()).contains(choice.biome()));
                assertTrue(choice.weight() > 0);
            }
        }
    }

    @Test
    void grassyPlanetsComeInManyBiomesAndKeepTheirs() {
        Set<ResourceKey<Biome>> seen = new HashSet<>();
        for (long seed = 0; seed < 400; seed++) {
            Planet planet = new Planet(seed, Vec3.ZERO, 12, GravityField.Shape.ROUNDED_CUBE, PlanetTheme.VERDANT, 0.05, 1.0);
            ResourceKey<Biome> biome = PlanetBiomes.biomeOf(planet, false);
            assertEquals(biome, PlanetBiomes.biomeOf(planet, false), "a planet's biome must not change");
            seen.add(biome);
        }
        assertTrue(seen.contains(Biomes.JUNGLE) && seen.contains(Biomes.DARK_FOREST) && seen.contains(Biomes.CHERRY_GROVE),
                "expected jungle, dark forest and cherry planets, got " + seen);
        assertEquals(PlanetBiomes.choices(PlanetTheme.VERDANT).size(), seen.size());
    }

    @Test
    void theSpawnPlanetIsPlains() {
        Planet home = GalaxyLayout.arrivalPlanet(Galaxy.overworld(1234L));
        assertEquals(Biomes.PLAINS, PlanetBiomes.biomeOf(home, true));
    }
}
