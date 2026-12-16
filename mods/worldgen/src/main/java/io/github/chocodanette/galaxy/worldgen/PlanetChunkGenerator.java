package io.github.chocodanette.galaxy.worldgen;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
//? if >=26.4 {
/*import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
*///?} else {
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
//?}
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
//? if >=26.3 {
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
//?}
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Builds a galaxy (the overworld, the Nether or the End, see {@link Realm}): empty space, plus the blocks of every planet that
 * {@link GalaxyLayout} places. Each chunk only asks which planets reach into it, so chunks
 * can be built in any order and always join up.
 */
public final class PlanetChunkGenerator extends ChunkGenerator {
    public static final MapCodec<PlanetChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.fieldOf("biome").forGetter(generator -> generator.biome),
            Realm.CODEC.optionalFieldOf("realm", Realm.OVERWORLD).forGetter(generator -> generator.realm),
            RegistryOps.retrieveGetter(Registries.BIOME),
            RegistryOps.retrieveGetter(Registries.NOISE_SETTINGS),
            RegistryOps.retrieveGetter(Registries.NOISE)
    ).apply(i, i.stable(PlanetChunkGenerator::new)));

    /** The galaxy's biome for open space. */
    private final Holder<Biome> biome;
    private final Realm realm;
    private final PlanetBiomeSource biomes;
    private final HolderGetter<NoiseGeneratorSettings> noiseSettings;
    //? if >=26.3 {
    private final HolderGetter<NormalNoise> noises;
    //?} else {
    /*private final HolderGetter<NormalNoise.NoiseParameters> noises;
    *///?}
    private volatile @Nullable PlanetGround ground;
    private volatile long groundSeed;
    //? if <26.3 {
    /*// 26.2: the world seed, kept for getMobsAt (which gets no level there).
    private volatile long worldSeed;
    *///?}

    public PlanetChunkGenerator(Holder<Biome> biome, Realm realm, HolderGetter<Biome> biomeGetter,
            //? if >=26.3 {
            HolderGetter<NoiseGeneratorSettings> noiseSettings, HolderGetter<NormalNoise> noises) {
            //?} else {
            /*HolderGetter<NoiseGeneratorSettings> noiseSettings, HolderGetter<NormalNoise.NoiseParameters> noises) {
            *///?}
        this(new PlanetBiomeSource(biome, realm, biomeGetter), biome, realm, noiseSettings, noises);
    }

    private PlanetChunkGenerator(PlanetBiomeSource biomes, Holder<Biome> biome, Realm realm,
            //? if >=26.3 {
            HolderGetter<NoiseGeneratorSettings> noiseSettings, HolderGetter<NormalNoise> noises) {
            //?} else {
            /*HolderGetter<NoiseGeneratorSettings> noiseSettings, HolderGetter<NormalNoise.NoiseParameters> noises) {
            *///?}
        super(biomes);
        this.biomes = biomes;
        this.biome = biome;
        this.realm = realm;
        this.noiseSettings = noiseSettings;
        this.noises = noises;
    }

    /** The rules for the blocks of this galaxy's planets (see {@link PlanetGround}), for a world seed. */
    PlanetGround ground(long seed) {
        PlanetGround known = ground;
        if (known == null || groundSeed != seed) {
            synchronized (this) {
                known = ground;
                if (known == null || groundSeed != seed) {
                    known = PlanetGround.create(realm, noiseSettings, noises, seed, this);
                    groundSeed = seed;
                    ground = known;
                }
            }
        }
        return known;
    }

    /**
     * No vanilla structures (villages, strongholds, end cities): they're built for flat ground,
     * not planets. Also the first moment the world's seed is known, so the biomes get it here.
     */
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSets, RandomState randomState,
            long legacyLevelSeed) {
        biomes.setSeed(WorldSeed.of(randomState));
        ground(WorldSeed.of(randomState));
        //? if >=26.3 {
        return ChunkGeneratorStructureState.createForFlat(randomState, legacyLevelSeed, getOrigin(randomState), biomes,
        //?} else {
        /*worldSeed = WorldSeed.of(randomState);
        return ChunkGeneratorStructureState.createForFlat(randomState, legacyLevelSeed, biomes,
        *///?}
                java.util.stream.Stream.empty());
    }

    /** Each planet gets its own biome, the space around it the galaxy's (see {@link PlanetBiomeSource}). */
    //? if >=26.4 {
    /*// Minecraft 26.4: chunks first fill 4x4x4 "noise" biomes, then vanilla's createBiomes turns
    // them into per-block biomes (the same blur the old BiomeManager did when reading them).
    @Override
    public CompletableFuture<ChunkAccess> createNoiseBiomes(RandomState randomState, Blender blender,
            ProtoChunk chunk, PalettedContainerFactory containerFactory) {
    *///?} else {
    @Override
    public CompletableFuture<ChunkAccess> createBiomes(RandomState randomState, Blender blender,
            StructureManager structureManager, ChunkAccess chunk) {
    //?}
        biomes.setSeed(WorldSeed.of(randomState));
        ChunkPos pos = chunk.getPos();
        List<Planet> planets = GalaxyLayout.planetsTouching(galaxy(randomState), pos.getMinBlockX(), pos.getMinBlockZ(),
                pos.getMaxBlockX(), pos.getMaxBlockZ());
        //? if >=26.4 {
        /*chunk.fillNoiseBiomesFromNoise(containerFactory,
                (quartX, quartY, quartZ) -> biomes.biomeAt(planets, quartX, quartY, quartZ));
        *///?} else if >=26.3 {
        chunk.fillBiomesFromNoise((quartX, quartY, quartZ) -> biomes.biomeAt(planets, quartX, quartY, quartZ));
        //?} else {
        /*chunk.fillBiomesFromNoise((quartX, quartY, quartZ, sampler) -> biomes.biomeAt(planets, quartX, quartY, quartZ),
                randomState.sampler());
        *///?}
        return CompletableFuture.completedFuture(chunk);
    }

    /** Which dimension's galaxy this generator builds (its kinds of planets and their layout). */
    public Realm realm() {
        return realm;
    }

    private Galaxy galaxy(RandomState randomState) {
        return new Galaxy(WorldSeed.of(randomState), realm);
    }

    private Galaxy galaxy(long worldSeed) {
        return new Galaxy(worldSeed, realm);
    }

    /** The biomes of this galaxy. */
    public PlanetBiomeSource planetBiomes() {
        return biomes;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    //? if <26.3 {
    /*// 26.2: the ground is built in fillFromNoise (26.3: buildTerrain, which also took over
    // the surface and carver steps; here those two do nothing).
    *///?}
    @Override
    //? if >=26.3 {
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
            //? if >=26.4 {
            /*StructureManager structureManager,
            *///?} else {
            StructureManager structureManager, BiomeManager biomeManager,
            //?}
            @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
    //?} else {
    /*public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) {
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager,
            StructureManager structureManager, ChunkAccess chunk) {
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
            StructureManager structureManager, ChunkAccess chunk) {
    *///?}
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX();
        int minZ = pos.getMinBlockZ();
        int maxX = pos.getMaxBlockX();
        int maxZ = pos.getMaxBlockZ();
        int bottom = Math.max(chunk.getMinY(), GalaxyLayout.MIN_Y);
        int top = Math.min(chunk.getMaxY(), GalaxyLayout.MAX_Y);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        List<Planet> planets = GalaxyLayout.planetsTouching(galaxy(randomState), minX, minZ, maxX, maxZ);
        PlanetGround rules = ground(WorldSeed.of(randomState));
        PlanetGround.Column column = rules.column();
        Planet.Ground info = new Planet.Ground();
        for (Planet planet : planets) {
            Vec3 c = planet.center();
            double extent = planet.extent() + 1.0;
            int x0 = Math.max(minX, (int) Math.floor(c.x - extent));
            int x1 = Math.min(maxX, (int) Math.floor(c.x + extent));
            int z0 = Math.max(minZ, (int) Math.floor(c.z - extent));
            int z1 = Math.min(maxZ, (int) Math.floor(c.z + extent));
            int y0 = Math.max(bottom, (int) Math.floor(c.y - extent));
            int y1 = Math.min(top, (int) Math.floor(c.y + extent));
            Holder<Biome> planetBiome = biomes.biomeOf(planet);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    for (int y = y0; y <= y1; y++) {
                        Material material = planet.materialAt(x, y, z, info);
                        if (material != null) {
                            put(chunk, x, y, z, blockOf(rules, column, planet, planetBiome, x, y, z, material, info));
                            continue;
                        }
                        if (planet.liquidAt(x, y, z)) {
                            put(chunk, x, y, z, planet.liquidBlock().defaultBlockState());
                            continue;
                        }
                        Planet.PlantSpot plant = planet.plantAt(x, y, z);
                        if (plant != null) {
                            // Grass and cornflowers inside hollow planets, where the biome's plants
                            // don't reach; only on dirt-like ground (not on sand, say).
                            Direction up = plant.up();
                            int bx = x - up.getStepX();
                            int by = y - up.getStepY();
                            int bz = z - up.getStepZ();
                            Material under = planet.materialAt(bx, by, bz, info);
                            if (under != null && blockOf(rules, column, planet, planetBiome, bx, by, bz, under, info)
                                    .is(BlockTags.DIRT)) {
                                Block block = plant.bloom() ? Blocks.CORNFLOWER : Blocks.SHORT_GRASS;
                                put(chunk, x, y, z, block.defaultBlockState());
                            }
                            continue;
                        }
                        Direction lichen = planet.lichenAt(x, y, z);
                        if (lichen != null) {
                            put(chunk, x, y, z, Blocks.GLOW_LICHEN.defaultBlockState()
                                    .setValue(MultifaceBlock.getFaceProperty(lichen), true));
                        }
                    }
                }
            }
        }
        // Trees go in after all the ground, and only into air or plants, so they never cut into a planet.
        for (Planet planet : planets) {
            for (Planet.TreeBlock tree : planet.trees()) {
                if (tree.x() < minX || tree.x() > maxX || tree.z() < minZ || tree.z() > maxZ
                        || tree.y() < bottom || tree.y() > top) {
                    continue;
                }
                cursor.set(tree.x(), tree.y(), tree.z());
                BlockState here = chunk.getBlockState(cursor);
                boolean trunk = tree.part() == Trees.Part.TRUNK;
                if (!here.isAir() && !here.canBeReplaced() && !(trunk && here.is(BlockTags.LEAVES))) {
                    continue;
                }
                put(chunk, tree.x(), tree.y(), tree.z(), treeState(tree));
            }
        }
        // The blocks went straight into the chunk's sections (like vanilla's own terrain), so the
        // two generation heightmaps are worked out once here instead of after every block.
        // (A chunk that got no block keeps no heightmap, as before.)
        if (java.util.Arrays.stream(chunk.getSections()).anyMatch(section -> !section.hasOnlyAir())) {
            Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        }
        return CompletableFuture.completedFuture(chunk);
    }

    /**
     * Puts a block into the chunk being built, straight into its section: nothing else touches
     * the chunk at this step, and its heightmaps are worked out at the end of buildTerrain.
     */
    private static void put(ChunkAccess chunk, int x, int y, int z, BlockState state) {
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state, false);
    }

    /** The block for one layer of a planet: its biome's ground, or one of our own few blocks. */
    private static BlockState blockOf(PlanetGround rules, PlanetGround.Column column, Planet planet,
            Holder<Biome> planetBiome, int x, int y, int z, Material material, Planet.Ground info) {
        return switch (material) {
            case CENTER -> Blocks.BEDROCK.defaultBlockState();
            case HEART -> Blocks.OBSIDIAN.defaultBlockState();
            case GLOW -> Blocks.SHROOMLIGHT.defaultBlockState();
            default -> rules.blockAt(column, planet, planetBiome, x, y, z, info);
        };
    }

    private static BlockState treeState(Planet.TreeBlock tree) {
        BlockState state = tree.style().block(tree.part()).defaultBlockState();
        if (state.hasProperty(RotatedPillarBlock.AXIS)) {
            state = state.setValue(RotatedPillarBlock.AXIS, tree.up().getAxis());
        }
        if (state.hasProperty(LeavesBlock.DISTANCE)) {
            // Leaves decay like vanilla once their trunk is cut. They're placed without block
            // updates, so they get their distance to the trunk straight away. The rare leaf too far
            // from any trunk is kept for good instead of vanishing on the next tick.
            int distance = Math.max(1, Math.min(Planet.LEAF_DECAY_DISTANCE, tree.distance()));
            state = state.setValue(LeavesBlock.DISTANCE, distance);
            if (distance >= Planet.LEAF_DECAY_DISTANCE && state.hasProperty(LeavesBlock.PERSISTENT)) {
                state = state.setValue(LeavesBlock.PERSISTENT, true);
            }
        }
        return state;
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        // Caves and our own trees are built with the ground in buildTerrain. Here each planet
        // gets its biome's ores inside, its biome's plants on every side, then shrines, which
        // need block entities (spawners, chests) and mobs.
        Galaxy galaxy = galaxy(level.getSeed());
        PlanetOres.place(level, chunk, this, galaxy, ground(level.getSeed()));
        PlanetDecoration.decorate(level, chunk, this, galaxy);
        Shrines.decorate(level, chunk);
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {
        PlanetMobs.spawnHerds(worldGenRegion, new Galaxy(worldGenRegion.getSeed(), realm), biomes);
    }

    /**
     * The mobs that may spawn at a spot: those of the biome of the planet it's on (vanilla's and
     * other mods' mobs for that biome). Open space has none.
     */
    @Override
    //? if >=26.3 {
    public WeightedList<MobSpawnSettings.SpawnerData> getMobsAt(Level level, StructureManager structureManager,
    //?} else {
    /*public WeightedList<MobSpawnSettings.SpawnerData> getMobsAt(Holder<Biome> biome, StructureManager structureManager,
    *///?}
            MobCategory category, BlockPos pos) {
        //? if >=26.3 {
        if (!(level instanceof ServerLevel server)) {
            return WeightedList.of();
        }
        Planet planet = PlanetMobs.planetAt(new Galaxy(server.getSeed(), realm), pos);
        //?} else {
        /*Planet planet = PlanetMobs.planetAt(new Galaxy(worldSeed, realm), pos);
        *///?}
        return planet == null ? WeightedList.of() : PlanetMobs.mobsFor(biomes.biomeOf(planet), category);
    }

    @Override
    public int getGenDepth() {
        return GalaxyLayout.MAX_Y - GalaxyLayout.MIN_Y + 1;
    }

    @Override
    public int getSeaLevel() {
        return GalaxyLayout.MIN_Y;
    }

    @Override
    public int getMinY() {
        return GalaxyLayout.MIN_Y;
    }

    @Override
    //? if >=26.4 {
    /*public int getFirstFreeHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
    *///?} else {
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
    //?}
        int highest = heightAccessor.getMinY();
        for (Planet planet : GalaxyLayout.planetsTouching(galaxy(randomState), x, z, x, z)) {
            int top = planet.topY(x, z);
            if (top != Integer.MIN_VALUE) {
                highest = Math.max(highest, top + 1);
            }
        }
        return highest;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heightAccessor, RandomState randomState) {
        int minY = heightAccessor.getMinY();
        //? if >=26.4 {
        /*int height = heightAccessor.getHeight();
        BlockState[] column = new BlockState[height];
        *///?} else {
        BlockState[] column = new BlockState[heightAccessor.getHeight()];
        //?}
        Arrays.fill(column, Blocks.AIR.defaultBlockState());
        List<Planet> planets = GalaxyLayout.planetsTouching(galaxy(randomState), x, z, x, z);
        PlanetGround rules = ground(WorldSeed.of(randomState));
        PlanetGround.Column rulesColumn = rules.column();
        Planet.Ground info = new Planet.Ground();
        for (Planet planet : planets) {
            Holder<Biome> planetBiome = biomes.biomeOf(planet);
            for (int i = 0; i < column.length; i++) {
                Material material = planet.materialAt(x, minY + i, z, info);
                if (material != null) {
                    column[i] = blockOf(rules, rulesColumn, planet, planetBiome, x, minY + i, z, material, info);
                }
            }
        }
        //? if >=26.4 {
        /*// Minecraft 26.4: a base column only knows air, fluid and "solid".
        NoiseColumn result = new NoiseColumn(minY, height);
        for (int i = 0; i < column.length; i++) {
            BlockState state = column[i];
            if (state.isAir()) {
                continue;
            }
            if (state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
                result.setFluid(minY + i, state);
            } else {
                result.setSolid(minY + i);
            }
        }
        return result;
    }

    @Override
    public void addDebugScreenInfo(java.util.function.BiConsumer<String, String> addFact, RandomState randomState, BlockPos feetPos, SamplerContext samplerContext) {
        Sector sector = Sector.at(galaxy(randomState), feetPos.getX(), feetPos.getZ());
        addFact.accept("Galaxy sector", sector.x() + ", " + sector.z() + " (common: " + GalaxyCommands.describe(sector) + ")");
        *///?} else {
        return new NoiseColumn(minY, column);
    }

    @Override
    //? if >=26.3 {
    public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos, SamplerContext samplerContext) {
    //?} else {
    /*public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos) {
    *///?}
        Sector sector = Sector.at(galaxy(randomState), feetPos.getX(), feetPos.getZ());
        result.add("Galaxy sector: " + sector.x() + ", " + sector.z() + " (common: " + GalaxyCommands.describe(sector) + ")");
        //?}
    }
}
