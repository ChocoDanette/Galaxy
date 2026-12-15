package io.github.chocodanette.galaxy.worldgen;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
//? if >=26.3 {
import net.minecraft.world.level.biome.BiomeResolver;
//?}
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The biomes of a galaxy: each planet's own biome on it and in the few blocks of space around
 * it (see {@link PlanetBiome}), the galaxy's "space" biome everywhere else.
 *
 * Vanilla asks a biome source for biomes without the world's seed, which the planets need, so
 * the generator hands it the seed as soon as the world knows it ({@link #setSeed}). Chunks fill
 * their biomes through {@link PlanetChunkGenerator#createBiomes}, which has the seed anyway.
 */
public final class PlanetBiomeSource extends BiomeSource {
    public static final MapCodec<PlanetBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.fieldOf("space").forGetter(source -> source.space),
            Realm.CODEC.optionalFieldOf("realm", Realm.OVERWORLD).forGetter(source -> source.realm),
            RegistryOps.retrieveGetter(Registries.BIOME)
    ).apply(i, i.stable(PlanetBiomeSource::new)));

    /** How far past a planet's ground its biome reaches into space, in blocks. */
    static final double BIOME_MARGIN = 6.0;

    private final Holder<Biome> space;
    private final Realm realm;
    private final HolderGetter<Biome> biomes;
    private final Map<ResourceKey<Biome>, Holder<Biome>> holders = new ConcurrentHashMap<>();
    private volatile @Nullable Galaxy galaxy;

    public PlanetBiomeSource(Holder<Biome> space, Realm realm, HolderGetter<Biome> biomes) {
        this.space = space;
        this.realm = realm;
        this.biomes = biomes;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        // Every biome of the dimension (read when first needed, once the tags are known).
        Stream.Builder<Holder<Biome>> all = Stream.builder();
        all.add(space);
        for (PlanetBiome biome : BiomeCatalog.of(realm)) {
            biomes.get(biome.key()).ifPresent(all::add);
        }
        return all.build();
    }

    /** Tells the source the world's seed, so it can find the planets. */
    void setSeed(long seed) {
        Galaxy known = galaxy;
        if (known == null || known.worldSeed() != seed) {
            galaxy = new Galaxy(seed, realm);
        }
    }

    @Override
    //? if >=26.3 {
    //? if >=26.4 {
    /*public net.minecraft.world.level.biome.NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
    *///?} else {
    public BiomeResolver createResolver(Climate.Sampler sampler) {
    //?}
        return (quartX, quartY, quartZ) -> {
            Galaxy known = galaxy;
            if (known == null) {
                return space;
            }
            int x = QuartPos.toBlock(quartX) + 2;
            int z = QuartPos.toBlock(quartZ) + 2;
            return biomeAt(GalaxyLayout.planetsTouching(known, x, z, x, z), quartX, quartY, quartZ);
        };
    //?} else {
    /*public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        Galaxy known = galaxy;
        if (known == null) {
            return space;
        }
        int x = QuartPos.toBlock(quartX) + 2;
        int z = QuartPos.toBlock(quartZ) + 2;
        return biomeAt(GalaxyLayout.planetsTouching(known, x, z, x, z), quartX, quartY, quartZ);
    *///?}
    }

    /**
     * The biome of one 4x4x4 biome cell, from the planets that may reach it: the planet whose
     * ground is closest, if the cell is on it or just above it, else space.
     */
    Holder<Biome> biomeAt(List<Planet> planets, int quartX, int quartY, int quartZ) {
        double x = QuartPos.toBlock(quartX) + 2.0;
        double y = QuartPos.toBlock(quartY) + 2.0;
        double z = QuartPos.toBlock(quartZ) + 2.0;
        Planet best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Planet planet : planets) {
            Vec3 c = planet.center();
            double reach = planet.extent() + BIOME_MARGIN;
            double dx = Math.abs(x - c.x);
            double dy = Math.abs(y - c.y);
            double dz = Math.abs(z - c.z);
            if (Math.max(dx, Math.max(dy, dz)) > reach) {
                continue;
            }
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = planet;
            }
        }
        if (best == null) {
            return space;
        }
        return biomeOf(best);
    }

    /** A planet's biome, or space if that biome is missing. */
    Holder<Biome> biomeOf(Planet planet) {
        ResourceKey<Biome> key = planet.biome().key();
        Holder<Biome> holder = holders.get(key);
        if (holder == null) {
            // A biome that's missing (removed by a data pack) leaves its planets in space.
            holder = biomes.get(key).<Holder<Biome>>map(h -> h).orElse(space);
            holders.put(key, holder);
        }
        return holder;
    }
}
