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
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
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
            Realm.CODEC.optionalFieldOf("realm", Realm.OVERWORLD).forGetter(generator -> generator.realm)
    ).apply(i, i.stable(PlanetChunkGenerator::new)));

    private final Holder<Biome> biome;
    private final Realm realm;

    public PlanetChunkGenerator(Holder<Biome> biome, Realm realm) {
        super(new FixedBiomeSource(biome));
        this.biome = biome;
        this.realm = realm;
    }

    /** Which dimension's galaxy this generator builds (its kinds of planets and their layout). */
    public Realm realm() {
        return realm;
    }

    private Galaxy galaxy(RandomState randomState) {
        return new Galaxy(randomState.seed(), realm);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState,
            StructureManager structureManager, BiomeManager biomeManager,
            @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
        ChunkPos pos = chunk.getPos();
        int minX = pos.getMinBlockX();
        int minZ = pos.getMinBlockZ();
        int maxX = pos.getMaxBlockX();
        int maxZ = pos.getMaxBlockZ();
        int bottom = Math.max(chunk.getMinY(), GalaxyLayout.MIN_Y);
        int top = Math.min(chunk.getMaxY(), GalaxyLayout.MAX_Y);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        List<Planet> planets = GalaxyLayout.planetsTouching(galaxy(randomState), minX, minZ, maxX, maxZ);
        for (Planet planet : planets) {
            Vec3 c = planet.center();
            double extent = planet.extent() + 1.0;
            int x0 = Math.max(minX, (int) Math.floor(c.x - extent));
            int x1 = Math.min(maxX, (int) Math.floor(c.x + extent));
            int z0 = Math.max(minZ, (int) Math.floor(c.z - extent));
            int z1 = Math.min(maxZ, (int) Math.floor(c.z + extent));
            int y0 = Math.max(bottom, (int) Math.floor(c.y - extent));
            int y1 = Math.min(top, (int) Math.floor(c.y + extent));
            PlanetTheme theme = planet.theme();
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    for (int y = y0; y <= y1; y++) {
                        Block lakeLiquid = planet.lakeLiquidAt(x, y, z);
                        if (lakeLiquid != null) {
                            chunk.setBlockState(cursor.set(x, y, z), lakeLiquid.defaultBlockState());
                            continue;
                        }
                        if (planet.overLakeAt(x, y, z)) {
                            continue;
                        }
                        Material material = planet.materialAt(x, y, z);
                        if (material != null) {
                            chunk.setBlockState(cursor.set(x, y, z), theme.block(material).defaultBlockState());
                            continue;
                        }
                        if (planet.liquidAt(x, y, z)) {
                            chunk.setBlockState(cursor.set(x, y, z), planet.liquidBlock().defaultBlockState());
                            continue;
                        }
                        Planet.PlantSpot plant = planet.plantAt(x, y, z);
                        if (plant != null) {
                            // Vanilla plants; the Gravity mod turns them to grow out of the planet.
                            Block block = theme.plant(plant.bloom());
                            chunk.setBlockState(cursor.set(x, y, z), block.defaultBlockState());
                            continue;
                        }
                        Direction lichen = planet.lichenAt(x, y, z);
                        if (lichen != null) {
                            chunk.setBlockState(cursor.set(x, y, z), Blocks.GLOW_LICHEN.defaultBlockState()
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
                chunk.setBlockState(cursor, treeState(tree));
            }
        }
        // Launch Blooms last: they're tall and must stay whole, so they replace anything but the planet itself.
        for (Planet planet : planets) {
            Blooms.bloom(galaxy(randomState), planet).ifPresent(bloom -> {
                for (Blooms.Block block : bloom.blocks()) {
                    BlockPos p = block.pos();
                    if (p.getX() < minX || p.getX() > maxX || p.getZ() < minZ || p.getZ() > maxZ
                            || p.getY() < bottom || p.getY() > top
                            || planet.materialAt(p.getX(), p.getY(), p.getZ()) != null) {
                        continue;
                    }
                    BlockState state = PlanetBlocks.bloomBlock(block.part()).defaultBlockState();
                    if (state.hasProperty(RotatedPillarBlock.AXIS)) {
                        state = state.setValue(RotatedPillarBlock.AXIS, block.up().getAxis());
                    }
                    chunk.setBlockState(cursor.set(p.getX(), p.getY(), p.getZ()), state);
                }
            });
        }
        return CompletableFuture.completedFuture(chunk);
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
        // Plants, caves and trees are all built with the ground in buildTerrain. Shrines need
        // block entities (spawners, chests) and mobs, so they're built here, once the ground is in.
        Shrines.decorate(level, chunk);
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {
        PlanetMobs.spawnHerds(worldGenRegion, new Galaxy(worldGenRegion.getSeed(), realm));
    }

    /**
     * The mobs that may spawn at a spot: the list of the planet it's on (see {@link PlanetMobs}).
     * Open space has none.
     */
    @Override
    public WeightedList<MobSpawnSettings.SpawnerData> getMobsAt(Level level, StructureManager structureManager,
            MobCategory category, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return WeightedList.of();
        }
        Planet planet = PlanetMobs.planetAt(new Galaxy(server.getSeed(), realm), pos);
        return planet == null ? WeightedList.of() : PlanetMobs.mobsFor(planet.theme(), category);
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
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heightAccessor, RandomState randomState) {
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
        BlockState[] column = new BlockState[heightAccessor.getHeight()];
        Arrays.fill(column, Blocks.AIR.defaultBlockState());
        List<Planet> planets = GalaxyLayout.planetsTouching(galaxy(randomState), x, z, x, z);
        for (Planet planet : planets) {
            for (int i = 0; i < column.length; i++) {
                Material material = planet.materialAt(x, minY + i, z);
                if (material != null) {
                    column[i] = planet.theme().block(material).defaultBlockState();
                }
            }
        }
        return new NoiseColumn(minY, column);
    }

    @Override
    public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos, SamplerContext samplerContext) {
        Sector sector = Sector.at(galaxy(randomState), feetPos.getX(), feetPos.getZ());
        result.add("Galaxy sector: " + sector.x() + ", " + sector.z() + " (common: " + GalaxyCommands.describe(sector) + ")");
    }
}
