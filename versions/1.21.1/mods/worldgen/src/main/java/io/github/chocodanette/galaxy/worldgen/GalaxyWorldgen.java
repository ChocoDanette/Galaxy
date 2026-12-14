package io.github.chocodanette.galaxy.worldgen;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Entry point for Galaxy Generation: turns the overworld, the Nether and the End into galaxies,
 * endless space full of planets.
 *
 * The three dimensions are replaced in data/minecraft (their sky, height and the
 * generator to use). The Java side places the planets ({@link GalaxyLayout}), builds their
 * blocks ({@link PlanetChunkGenerator}) and hands each one to the Gravity mod
 * ({@link PlanetGravityLink}).
 */
@Mod(GalaxyWorldgen.MODID)
public final class GalaxyWorldgen {
    public static final String MODID = "galaxy_worldgen";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, MODID);

    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, MODID);

    static {
        CHUNK_GENERATORS.register("planets", () -> PlanetChunkGenerator.CODEC);
        BIOME_SOURCES.register("planets", () -> PlanetBiomeSource.CODEC);
    }

    public GalaxyWorldgen(IEventBus modEventBus, ModContainer modContainer) {
        CHUNK_GENERATORS.register(modEventBus);
        BIOME_SOURCES.register(modEventBus);
        PlanetGravityLink.register();
        GalaxyCommands.register();
        GalaxyPortals.register();
        SpawnPlanet.register();
        PlanetLight.register();
        SaplingTrees.register();
        SpaceBeds.register();
        // Every biome of each dimension can be a planet (modded ones too): read them once the
        // server knows its biomes and tags, before any planet is built.
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) ->
                BiomeCatalog.load(event.getServer().registryAccess().lookupOrThrow(Registries.BIOME)));
        LOGGER.info("Galaxy Generation loaded");
    }
}
