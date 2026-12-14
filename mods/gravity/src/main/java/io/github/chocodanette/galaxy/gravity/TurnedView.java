package io.github.chocodanette.galaxy.gravity;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The world around one turned block, turned so that the block's own "down" looks like world
 * down. A block on a planet's side runs its vanilla rules ("is there ground below me", "which
 * neighbor changed", "can I connect to the fence beside me") through this view, so they work
 * as they would upright. Positions are turned around the block; everything else is passed on.
 *
 * Neighbors seen through the view are the real blocks. Their shapes and sturdy faces are turned
 * into the view by {@code BlockShapeMixin} and {@code TurnedAttachMixin}, so a slab beside a
 * turned torch still holds it on the right side.
 */
public final class TurnedView implements LevelReader {
    private final LevelReader level;
    private final BlockPos origin;
    private final Direction down;

    public TurnedView(LevelReader level, BlockPos origin, Direction down) {
        this.level = level;
        this.origin = origin.immutable();
        this.down = down;
    }

    /** The real world behind the view. */
    public LevelReader level() {
        return level;
    }

    /** The view's "down" in the real world. */
    public Direction down() {
        return down;
    }

    /** A position in the view, in the real world. */
    public BlockPos real(BlockPos pos) {
        return PlanetFluids.turnAround(down, origin, pos);
    }

    /** A real position, in the view. */
    public BlockPos local(BlockPos pos) {
        int[] d = PlanetBlockUp.unturnOffset(down, pos.getX() - origin.getX(), pos.getY() - origin.getY(),
                pos.getZ() - origin.getZ());
        return origin.offset(d[0], d[1], d[2]);
    }

    /** A direction in the view, in the real world. */
    public Direction real(Direction direction) {
        return PlanetBlockUp.turn(down, direction);
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return level.getBlockState(real(pos));
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return level.getFluidState(real(pos));
    }

    @Override
    public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
        return level.getBlockEntity(real(pos));
    }

    @Override
    public @Nullable ChunkAccess getChunk(int chunkX, int chunkZ, ChunkStatus status, boolean loadOrGenerate) {
        return level.getChunk(chunkX, chunkZ, status, loadOrGenerate);
    }

    @Override
    public boolean hasChunk(int chunkX, int chunkZ) {
        return level.hasChunk(chunkX, chunkZ);
    }

    @Override
    public boolean hasChunkAt(BlockPos pos) {
        return level.hasChunkAt(real(pos));
    }

    @Override
    public int getHeight(Heightmap.Types type, int x, int z) {
        return level.getHeight(type, x, z);
    }

    @Override
    public int getSkyDarken() {
        return level.getSkyDarken();
    }

    @Override
    public BiomeManager getBiomeManager() {
        return level.getBiomeManager();
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(int quartX, int quartY, int quartZ) {
        return level.getUncachedNoiseBiome(quartX, quartY, quartZ);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ) {
        return level.getNoiseBiome(quartX, quartY, quartZ);
    }

    @Override
    public boolean isClientSide() {
        return level.isClientSide();
    }

    @Override
    public int getSeaLevel() {
        return level.getSeaLevel();
    }

    @Override
    public DimensionType dimensionType() {
        return level.dimensionType();
    }

    @Override
    public RegistryAccess registryAccess() {
        return level.registryAccess();
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return level.enabledFeatures();
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return level.getLightEngine();
    }

    @Override
    public int getRawBrightness(BlockPos pos, int darkening) {
        return level.getRawBrightness(real(pos), darkening);
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        return level.getBrightness(layer, real(pos));
    }

    @Override
    public boolean canSeeSky(BlockPos pos) {
        return level.canSeeSky(real(pos));
    }

    @Override
    public int getMaxLocalRawBrightness(BlockPos pos) {
        return level.getMaxLocalRawBrightness(real(pos));
    }

    @Override
    public int getHeight() {
        return level.getHeight();
    }

    @Override
    public float getShade(Direction direction, boolean shade) {
        return level.getShade(real(direction), shade);
    }

    @Override
    public int getBlockTint(BlockPos pos, net.minecraft.world.level.ColorResolver resolver) {
        return level.getBlockTint(real(pos), resolver);
    }

    @Override
    public int getMinBuildHeight() {
        return level.getMinBuildHeight();
    }

    @Override
    public WorldBorder getWorldBorder() {
        return level.getWorldBorder();
    }

    @Override
    public List<VoxelShape> getEntityCollisions(@Nullable Entity source, AABB testArea) {
        return List.of();
    }

    /**
     * This view as a LevelAccessor, for 1.21.1 code that wants one (a block's updateShape, the
     * nether portal frame finder). Methods this view has go to the view. Anything else (such as
     * scheduling a tick) goes to the real level, with positions and sides turned to the real world.
     */
    public net.minecraft.world.level.LevelAccessor asAccessor() {
        return (net.minecraft.world.level.LevelAccessor) java.lang.reflect.Proxy.newProxyInstance(
                TurnedView.class.getClassLoader(), new Class<?>[] {net.minecraft.world.level.LevelAccessor.class},
                (proxy, method, args) -> {
                    try {
                        java.lang.reflect.Method own = TurnedView.class.getMethod(method.getName(), method.getParameterTypes());
                        return own.invoke(this, args);
                    } catch (NoSuchMethodException missing) {
                        if (level instanceof net.minecraft.world.level.LevelAccessor real) {
                            Object[] turned = args == null ? null : args.clone();
                            if (turned != null) {
                                for (int i = 0; i < turned.length; i++) {
                                    if (turned[i] instanceof BlockPos pos) {
                                        turned[i] = real(pos);
                                    } else if (turned[i] instanceof Direction direction) {
                                        turned[i] = real(direction);
                                    }
                                }
                            }
                            return method.invoke(real, turned);
                        }
                        if (method.isDefault()) {
                            return java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, args);
                        }
                        throw new UnsupportedOperationException("TurnedView can't " + method.getName());
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
