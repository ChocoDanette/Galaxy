package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/**
 * Which vanilla biome each planet is. A planet and the space just around it carry its biome,
 * so the biome's plants grow on it (vanilla's and the ones other mods add to vanilla biomes),
 * grass and leaves get the biome's colors, and F3 shows it. Open space keeps the galaxy's own
 * "space" biome.
 *
 * Every kind of planet has a short list of biomes that fit its blocks; each planet picks one
 * from its seed, so two verdant planets can be a forest and a flower meadow.
 */
public final class PlanetBiomes {
    private PlanetBiomes() {
    }

    /** One biome a kind of planet can be, and how often (out of the list's total weight). */
    record Choice(ResourceKey<Biome> biome, int weight) {
    }

    private static Choice c(ResourceKey<Biome> biome, int weight) {
        return new Choice(biome, weight);
    }

    /** The biomes a kind of planet can be. */
    static List<Choice> choices(PlanetTheme theme) {
        return switch (theme) {
            // Grassy planets: every grassland and forest of the overworld, each with its own trees.
            case VERDANT -> List.of(c(Biomes.PLAINS, 4), c(Biomes.FOREST, 4), c(Biomes.BIRCH_FOREST, 2),
                    c(Biomes.FLOWER_FOREST, 2), c(Biomes.MEADOW, 1), c(Biomes.SUNFLOWER_PLAINS, 1),
                    c(Biomes.DARK_FOREST, 3), c(Biomes.JUNGLE, 3), c(Biomes.SPARSE_JUNGLE, 1), c(Biomes.BAMBOO_JUNGLE, 1),
                    c(Biomes.SAVANNA, 2), c(Biomes.TAIGA, 2), c(Biomes.OLD_GROWTH_PINE_TAIGA, 1),
                    c(Biomes.CHERRY_GROVE, 2), c(Biomes.SWAMP, 2), c(Biomes.PALE_GARDEN, 1));
            case DUNE -> List.of(c(Biomes.DESERT, 1));
            case FROST -> List.of(c(Biomes.SNOWY_PLAINS, 2), c(Biomes.SNOWY_TAIGA, 2), c(Biomes.GROVE, 1));
            case ROCKY -> List.of(c(Biomes.WINDSWEPT_GRAVELLY_HILLS, 1));
            case MOSSY -> List.of(c(Biomes.LUSH_CAVES, 1));
            case CANYON -> List.of(c(Biomes.BADLANDS, 2), c(Biomes.ERODED_BADLANDS, 1), c(Biomes.WOODED_BADLANDS, 1));
            case FUNGAL -> List.of(c(Biomes.MUSHROOM_FIELDS, 1));
            case CRYSTAL -> List.of(c(Biomes.STONY_PEAKS, 1));
            case OCEAN -> List.of(c(Biomes.LUKEWARM_OCEAN, 2), c(Biomes.WARM_OCEAN, 1), c(Biomes.OCEAN, 1),
                    c(Biomes.RIVER, 1));
            case WATER -> List.of(c(Biomes.DEEP_LUKEWARM_OCEAN, 2), c(Biomes.WARM_OCEAN, 1));
            case EMBER, LAVA -> List.of(c(Biomes.BASALT_DELTAS, 1));
            case CRIMSON -> List.of(c(Biomes.CRIMSON_FOREST, 1));
            case WARPED -> List.of(c(Biomes.WARPED_FOREST, 1));
            case SOUL -> List.of(c(Biomes.SOUL_SAND_VALLEY, 1));
            case VOID, CHORUS -> List.of(c(Biomes.END_MIDLANDS, 1));
        };
    }

    /** The biome of the planet everyone starts on: plain grassland, so the spawn stays simple. */
    static final ResourceKey<Biome> ARRIVAL = Biomes.PLAINS;

    /** This planet's biome. */
    public static ResourceKey<Biome> biomeOf(Planet planet, boolean arrival) {
        if (arrival) {
            return ARRIVAL;
        }
        List<Choice> choices = choices(planet.theme());
        int total = 0;
        for (Choice choice : choices) {
            total += choice.weight();
        }
        double roll = Hashing.unit(planet.seed() ^ 0x5B10E5B10E5L, 0, 0, 0) * total;
        for (Choice choice : choices) {
            roll -= choice.weight();
            if (roll < 0) {
                return choice.biome();
            }
        }
        return choices.getLast().biome();
    }

    /** Every biome the planets of a dimension can be. */
    static List<ResourceKey<Biome>> possible(Realm realm) {
        Set<ResourceKey<Biome>> all = new LinkedHashSet<>();
        if (realm == Realm.OVERWORLD) {
            all.add(ARRIVAL);
        }
        for (PlanetTheme theme : PlanetTheme.values()) {
            if (theme.realm() == realm) {
                for (Choice choice : choices(theme)) {
                    all.add(choice.biome());
                }
            }
        }
        return new ArrayList<>(all);
    }
}
