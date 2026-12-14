package io.github.chocodanette.galaxy.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/**
 * The biome a planet is, and what that means for its shape: a real biome of the dimension
 * (vanilla's or another mod's), so the planet gets that biome's blocks, plants, ores and mobs.
 *
 * @param key    the biome
 * @param kind   the planet's ground and water (land, sea, deep ocean, lava sea, End)
 * @param traits what the biome is like ({@link #DRY}, {@link #ROCKY}...), read from its tags
 */
public record PlanetBiome(ResourceKey<Biome> key, PlanetKind kind, int traits) {
    /** No rain: deserts, savannas, badlands and the Nether. Lava lakes instead of ponds. */
    public static final int DRY = 1;
    /** Mountains, hills and badlands: sometimes an obsidian heart. */
    public static final int ROCKY = 2;
    /** An underground biome (lush caves, dripstone caves...): rarer as a planet. */
    public static final int CAVE = 4;
    /** A rare biome (mushroom fields...): rarer as a planet too. */
    public static final int RARE = 8;

    public boolean is(int trait) {
        return (traits & trait) != 0;
    }

    /** How often this biome is picked among the biomes of its kind. */
    int weight() {
        return is(CAVE) || is(RARE) ? 1 : 4;
    }

    /** The same biome as a planet of another kind (a lava sea over a Nether biome). */
    PlanetBiome as(PlanetKind newKind) {
        return newKind == kind ? this : new PlanetBiome(key, newKind, traits);
    }

    /** The biome's id without the "minecraft:" part, as players type it. */
    public String name() {
        ResourceLocation id = key.location();
        return id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) ? id.getPath() : id.toString();
    }

    @Override
    public String toString() {
        return name();
    }

    static ResourceKey<Biome> vanilla(String name) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace(name));
    }

    /** A vanilla biome as {@link BiomeCatalog} knows it, for tests and the planets' fixed choices. */
    public static PlanetBiome of(String name) {
        return BiomeCatalog.find(vanilla(name));
    }

    // Biomes the tests and the fixed planets use.
    public static PlanetBiome plains() {
        return of("plains");
    }
}
