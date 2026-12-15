package io.github.chocodanette.galaxy.worldgen;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
//? if <26.4 {
import net.minecraft.world.level.biome.BiomeManager;
//?}
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelTickAccess;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.level.entity.EntityTypeTest;

import io.github.chocodanette.galaxy.gravity.BlockFacings;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * The world being generated, turned so that one side of one planet faces up. Vanilla's
 * features (flowers, grass, sugar cane, trees, and the plants other mods add) only know how
 * to grow "up" from the ground under them; run through this view, they grow out of a planet's
 * side or underside the same way.
 *
 * Positions are turned around the planet's center: the block "above" the ground here is the
 * block out from that side of the planet in the real world. The heightmaps vanilla features
 * use to find the ground are worked out on the fly, along that side's "up", for this planet
 * only. Blocks are written to the real world:
 * <ul>
 * <li>blocks with an "up" of their own that the Gravity mod can turn (plants, crops, cocoa,
 *     doors) keep their state, and the Gravity mod is told which way their down is,</li>
 * <li>logs, vines, mushroom blocks and other blocks that can already face any way get their
 *     directions turned.</li>
 * </ul>
 * Nothing is written outside this planet's surroundings or the chunks the game lets this
 * step write to.
 */
public final class TurnedGenLevel implements WorldGenLevel {
    /** How far from the planet's ground features may write, in blocks (tall trees). */
    private static final int MARGIN = 32;

    private final WorldGenRegion region;
    private final Planet planet;
    private final Holder<Biome> biome;
    private final Direction up;
    private final Direction down;
    private final BlockPos origin;
    private final int territory;
    private final @Nullable BlockPos clearing;
    private final Long2IntOpenHashMap heights = new Long2IntOpenHashMap();

    /** The view vanilla features are placing through on this thread right now, if any. */
    private static final ThreadLocal<@Nullable TurnedGenLevel> PLACING = new ThreadLocal<>();
    /** Set while this view itself writes to the real world, whose positions are already real. */
    private boolean writingReal;

    /**
     * @param clearing the spot where players land on this planet, kept free of features; null
     *                 when this view doesn't look at the planet's top
     */
    TurnedGenLevel(WorldGenRegion region, Planet planet, Holder<Biome> biome, Direction up, @Nullable BlockPos clearing) {
        this.region = region;
        this.biome = biome;
        this.planet = planet;
        this.up = up;
        this.down = up.getOpposite();
        Vec3 c = planet.center();
        this.origin = BlockPos.containing(c.x, c.y, c.z);
        this.territory = (int) Math.ceil(planet.extent()) + MARGIN;
        this.clearing = clearing;
        heights.defaultReturnValue(Integer.MIN_VALUE);
    }

    // ---------------------------------------------------------------- turning

    /** A position of the view, in the real world. */
    BlockPos real(BlockPos pos) {
        return down == Direction.DOWN ? pos : PlanetFluids.turnAround(down, origin, pos);
    }

    /** A real position, in the view. */
    BlockPos local(BlockPos pos) {
        return local(down, origin, pos);
    }

    /** A real position, in a view whose down is {@code down}, turned around {@code origin}. */
    static BlockPos local(Direction down, BlockPos origin, BlockPos pos) {
        if (down == Direction.DOWN) {
            return pos;
        }
        int[] d = PlanetBlockUp.unturnOffset(down, pos.getX() - origin.getX(), pos.getY() - origin.getY(),
                pos.getZ() - origin.getZ());
        return origin.offset(d[0], d[1], d[2]);
    }

    private Vec3 real(Vec3 pos) {
        if (down == Direction.DOWN) {
            return pos;
        }
        float[] d = PlanetFluids.turn(down, (float) (pos.x - origin.getX()), (float) (pos.y - origin.getY()),
                (float) (pos.z - origin.getZ()));
        return new Vec3(origin.getX() + d[0], origin.getY() + d[1], origin.getZ() + d[2]);
    }

    private boolean inTerritory(BlockPos real) {
        return Math.abs(real.getX() - origin.getX()) <= territory && Math.abs(real.getY() - origin.getY()) <= territory
                && Math.abs(real.getZ() - origin.getZ()) <= territory;
    }

    /**
     * Whether a real block can be looked at: only in the chunks this step may also write to,
     * since vanilla warns about (or refuses) reads further out. Further blocks look like air.
     */
    private boolean readable(BlockPos real) {
        return inTerritory(real) && !region.isOutsideBuildHeight(real) && withinWriteZone(real);
    }

    /** A state as seen in the view, turned into the real world (null if it can't face that way). */
    private @Nullable BlockState toReal(BlockState state) {
        if (down == Direction.DOWN || state.isAir() || PlanetBlockUp.canTurn(state)) {
            return state;
        }
        return turnState(state, true);
    }

    /** A real state, as seen in the view. */
    private BlockState toLocal(BlockState state) {
        if (down == Direction.DOWN || state.isAir() || PlanetBlockUp.canTurn(state)) {
            return state;
        }
        BlockState turned = turnState(state, false);
        return turned != null ? turned : state;
    }

    private Direction turn(Direction direction, boolean toReal) {
        return toReal ? PlanetBlockUp.turn(down, direction) : PlanetBlockUp.unturn(down, direction);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private @Nullable BlockState turnState(BlockState state, boolean toReal) {
        BlockState result = state;
        BooleanProperty[] sides = new BooleanProperty[6];
        boolean anySide = false;
        for (Property<?> property : state.getProperties()) {
            if (property.getValueClass() == Direction.class) {
                Direction turned = turn((Direction) state.getValue(property), toReal);
                if (!property.getPossibleValues().contains(turned)) {
                    return null;
                }
                result = result.setValue((Property) property, turned);
            } else if (property.getValueClass() == Direction.Axis.class) {
                Direction.Axis axis = (Direction.Axis) state.getValue(property);
                Direction.Axis turned = turn(Direction.get(Direction.AxisDirection.POSITIVE, axis), toReal).getAxis();
                if (!property.getPossibleValues().contains(turned)) {
                    return null;
                }
                result = result.setValue((Property) property, turned);
            } else if (property instanceof BooleanProperty bool) {
                Direction side = Direction.byName(property.getName());
                if (side != null) {
                    sides[side.ordinal()] = bool;
                    anySide = true;
                }
            }
        }
        if (anySide) {
            // Blocks that cling to or connect on several sides (vines, mushroom blocks, chorus).
            for (Direction side : Direction.values()) {
                BooleanProperty from = sides[side.ordinal()];
                if (from == null) {
                    continue;
                }
                BooleanProperty to = sides[turn(side, toReal).ordinal()];
                boolean value = state.getValue(from);
                if (to == null) {
                    if (value) {
                        return null;
                    }
                    continue;
                }
                result = result.setValue(to, value);
            }
        }
        return result;
    }

    /** Runs vanilla feature placement through this view. */
    void placing(Runnable placement) {
        PLACING.set(this);
        try {
            placement.run();
        } finally {
            PLACING.remove();
        }
    }

    /**
     * Turns a feature's {@code markPosForPostProcessing} into the real world, if a feature is
     * placing through a view on this thread. Returns false if the position was already real.
     */
    public static boolean markTurnedPostProcess(BlockPos pos) {
        TurnedGenLevel view = PLACING.get();
        if (view == null || view.writingReal) {
            return false;
        }
        BlockPos real = view.real(pos);
        if (view.writable(real)) {
            view.writingReal = true;
            try {
                //? if >=26.2 {
                view.region.getChunk(real).markPosForPostProcessing(real);
                //?} else {
                /*view.region.getChunk(real).markPosForPostprocessing(real);
                *///?}
            } finally {
                view.writingReal = false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- blocks

    @Override
    public BlockState getBlockState(BlockPos pos) {
        BlockPos real = real(pos);
        if (!readable(real)) {
            return Blocks.AIR.defaultBlockState();
        }
        return toLocal(region.getBlockState(real));
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        BlockPos real = real(pos);
        if (!readable(real)) {
            return Fluids.EMPTY.defaultFluidState();
        }
        return region.getFluidState(real);
    }

    @Override
    public boolean isStateAtPosition(BlockPos pos, Predicate<BlockState> predicate) {
        return predicate.test(getBlockState(pos));
    }

    @Override
    public boolean isFluidAtPosition(BlockPos pos, Predicate<FluidState> predicate) {
        return predicate.test(getFluidState(pos));
    }

    @Override
    public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
        BlockPos real = real(pos);
        return readable(real) ? region.getBlockEntity(real) : null;
    }

    private boolean writable(BlockPos real) {
        if (!inTerritory(real) || !withinWriteZone(real) || region.isOutsideBuildHeight(real)) {
            return false;
        }
        if (clearing != null && Math.abs(real.getX() - clearing.getX()) <= Planet.LANDING_CLEARING
                && Math.abs(real.getZ() - clearing.getZ()) <= Planet.LANDING_CLEARING
                && real.getY() >= clearing.getY() - 1) {
            // Where players land stays clear, as with the planets' own trees.
            return false;
        }
        return true;
    }

    @Override
    public boolean ensureCanWrite(BlockPos pos) {
        return writable(real(pos));
    }

    @Override
    public boolean setBlock(BlockPos pos, BlockState state, @Block.UpdateFlags int updateFlags, int updateLimit) {
        BlockPos real = real(pos);
        if (!writable(real)) {
            return false;
        }
        BlockState turned = toReal(state);
        if (turned == null) {
            return false;
        }
        writingReal = true;
        try {
            if (!region.setBlock(real, turned, updateFlags, updateLimit)) {
                return false;
            }
        } finally {
            writingReal = false;
        }
        if (!turned.isAir() && PlanetBlockUp.canTurn(turned)
                && (down != Direction.DOWN || planet.upAt(real.getX(), real.getY(), real.getZ()) != Direction.UP)) {
            // The block grew along this side's up: tell the Gravity mod, which turns it to match.
            BlockFacings.setGenerated(region.getChunk(real), real, down);
        }
        return true;
    }

    @Override
    public boolean removeBlock(BlockPos pos, boolean movedByPiston) {
        BlockPos real = real(pos);
        return writable(real) && region.removeBlock(real, movedByPiston);
    }

    @Override
    public boolean destroyBlock(BlockPos pos, boolean dropResources, @Nullable Entity breaker, int updateLimit) {
        BlockPos real = real(pos);
        return writable(real) && region.destroyBlock(real, dropResources, breaker, updateLimit);
    }

    // ---------------------------------------------------------------- heights

    /**
     * The first free block above the ground of a column of the view, searched from just
     * outside this planet down to its middle. A column whose ground faces another way (the
     * planet's edge seen from this side) or that misses the planet has no ground: the height
     * is then below the planet, where nothing grows.
     */
    @Override
    public int getHeight(Heightmap.Types type, int x, int z) {
        long key = ((long) x << 36) ^ ((long) (z & 0xFFFFFFF) << 4) ^ type.ordinal();
        int cached = heights.get(key);
        if (cached != Integer.MIN_VALUE) {
            return cached;
        }
        int found = noGround();
        Predicate<BlockState> solid = type.isOpaque();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = origin.getY() + territory; y >= origin.getY(); y--) {
            if (solid.test(getBlockState(cursor.set(x, y, z)))) {
                BlockPos spot = real(cursor.set(x, y + 1, z));
                if (planet.upAt(spot.getX(), spot.getY(), spot.getZ()) == up) {
                    found = y + 1;
                }
                break;
            }
        }
        heights.put(key, found);
        return found;
    }

    private int noGround() {
        return origin.getY() - territory - 8;
    }

    // ---------------------------------------------------------------- biomes

    /**
     * The planet's biome, everywhere in the view: the view only reaches the planet and the
     * space just around it, which carries its biome (see {@link PlanetBiomeSource}).
     */
    @Override
    public Holder<Biome> getBiome(BlockPos pos) {
        return biome;
    }

    @Override
    //? if >=26.4 {
    /*public Holder<Biome> getBiome(int x, int y, int z) {
        return biome;
    }

    @Override
    public Holder<Biome> getUncachedBiome(int x, int y, int z) {
        return biome;
    *///?} else {
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ) {
        return getBiome(new BlockPos(QuartPos.toBlock(quartX), QuartPos.toBlock(quartY), QuartPos.toBlock(quartZ)));
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(int quartX, int quartY, int quartZ) {
        return getNoiseBiome(quartX, quartY, quartZ);
    }

    @Override
    public BiomeManager getBiomeManager() {
        return region.getBiomeManager();
    //?}
    }

    // ---------------------------------------------------------------- chunks

    private BlockPos realChunkCenter(int chunkX, int chunkZ) {
        return real(new BlockPos(SectionPos.sectionToBlockCoord(chunkX, 8), origin.getY(), SectionPos.sectionToBlockCoord(chunkZ, 8)));
    }

    /** Like vanilla's world generation regions: any chunk of the region, whatever its status. */
    @Override
    public ChunkAccess getChunk(int chunkX, int chunkZ) {
        return getChunk(chunkX, chunkZ, ChunkStatus.EMPTY, true);
    }

    @Override
    public @Nullable ChunkAccess getChunk(int chunkX, int chunkZ, ChunkStatus targetStatus, boolean loadOrGenerate) {
        BlockPos real = realChunkCenter(chunkX, chunkZ);
        if (!withinWriteZone(real)) {
            real = new BlockPos(region.getCenter().getMiddleBlockX(), real.getY(), region.getCenter().getMiddleBlockZ());
        }
        return region.getChunk(SectionPos.blockToSectionCoord(real.getX()), SectionPos.blockToSectionCoord(real.getZ()));
    }

    @Override
    public boolean hasChunk(int chunkX, int chunkZ) {
        return withinWriteZone(realChunkCenter(chunkX, chunkZ));
    }

    @Override
    public ChunkSource getChunkSource() {
        return region.getChunkSource();
    }

    // ---------------------------------------------------------------- ticks

    private <T> LevelTickAccess<T> turnedTicks(LevelTickAccess<T> ticks) {
        return new LevelTickAccess<>() {
            @Override
            public boolean willTickThisTick(BlockPos pos, T type) {
                BlockPos real = real(pos);
                return readable(real) && ticks.willTickThisTick(real, type);
            }

            @Override
            public void schedule(ScheduledTick<T> tick) {
                BlockPos real = real(tick.pos());
                if (writable(real)) {
                    ticks.schedule(new ScheduledTick<>(tick.type(), real, tick.triggerTick(), tick.priority(), tick.subTickOrder()));
                }
            }

            @Override
            public boolean hasScheduledTick(BlockPos pos, T type) {
                BlockPos real = real(pos);
                return readable(real) && ticks.hasScheduledTick(real, type);
            }

            @Override
            public int count() {
                return ticks.count();
            }
        };
    }

    @Override
    public LevelTickAccess<Block> getBlockTicks() {
        return turnedTicks(region.getBlockTicks());
    }

    @Override
    public LevelTickAccess<Fluid> getFluidTicks() {
        return turnedTicks(region.getFluidTicks());
    }

    // ---------------------------------------------------------------- entities

    @Override
    public boolean addFreshEntity(Entity entity) {
        Vec3 pos = real(entity.position());
        if (!writable(BlockPos.containing(pos))) {
            return false;
        }
        entity.setPos(pos);
        return region.addFreshEntity(entity);
    }

    @Override
    public <T extends Entity> List<T> getEntities(EntityTypeTest<Entity, T> type, AABB bb, Predicate<? super T> selector) {
        return List.of();
    }

    @Override
    public List<Entity> getEntities(@Nullable Entity except, AABB bb, @Nullable Predicate<? super Entity> selector) {
        return List.of();
    }

    @Override
    public List<? extends Player> players() {
        return List.of();
    }

    @Override
    public @Nullable Player getNearestPlayer(double x, double y, double z, double maxDist, @Nullable Predicate<Entity> predicate) {
        return null;
    }

    // ---------------------------------------------------------------- passed on unchanged

    @Override
    public long getSeed() {
        return region.getSeed();
    }

    @Override
    public void setCurrentlyGenerating(@Nullable Supplier<String> currentlyGenerating) {
        region.setCurrentlyGenerating(currentlyGenerating);
    }

    @Override
    public ServerLevel getLevel() {
        return region.getLevel();
    }

    @Override
    public DifficultyInstance getCurrentDifficultyAt(BlockPos pos) {
        return region.getCurrentDifficultyAt(real(pos));
    }

    @Override
    public long nextSubTickCount() {
        return region.nextSubTickCount();
    }

    @Override
    public LevelData getLevelData() {
        return region.getLevelData();
    }

    @Override
    public @Nullable MinecraftServer getServer() {
        return region.getServer();
    }

    @Override
    public RandomSource getRandom() {
        return region.getRandom();
    }

    @Override
    public void playSound(@Nullable Entity except, BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch) {
    }

    @Override
    public void addParticle(ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd) {
    }

    @Override
    public void levelEvent(@Nullable Entity source, int type, BlockPos pos, int data) {
    }

    @Override
    public void gameEvent(Holder<GameEvent> gameEvent, Vec3 position, GameEvent.Context context) {
    }

    @Override
    public RegistryAccess registryAccess() {
        return region.registryAccess();
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return region.enabledFeatures();
    }

    @Override
    public WorldBorder getWorldBorder() {
        return region.getWorldBorder();
    }

    @Override
    public boolean isClientSide() {
        return false;
    }

    @Override
    public int getSkyDarken() {
        return region.getSkyDarken();
    }

    @Override
    public int getSeaLevel() {
        // Vanilla cools biomes high above sea level (snow on mountain tops). A planet's ground is
        // all at "sea level", so a plains planet never gets snow and a snowy one always does.
        return Integer.MAX_VALUE / 4;
    }

    @Override
    public DimensionType dimensionType() {
        return region.dimensionType();
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return region.getLightEngine();
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        BlockPos real = real(pos);
        return readable(real) ? region.getBrightness(layer, real) : 0;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int darkening) {
        BlockPos real = real(pos);
        return readable(real) ? region.getRawBrightness(real, darkening) : 0;
    }

    @Override
    public boolean canSeeSky(BlockPos pos) {
        BlockPos real = real(pos);
        return readable(real) && region.canSeeSky(real);
    }

    @Override
    public int getMinY() {
        return region.getMinY();
    }

    @Override
    public int getHeight() {
        return region.getHeight();
    }

    @Override
    public EnvironmentAttributeReader environmentAttributes() {
        return region.environmentAttributes();
    }

    /** May the region write here (without logging)? */
    private boolean withinWriteZone(BlockPos pos) {
        //? if >=26.2 {
        return region.isWithinWriteZone(pos);
        //?} else {
        /*// Minecraft 26.1 has no WorldGenRegion.isWithinWriteZone: the same test by hand.
        net.minecraft.world.level.ChunkPos center = region.getCenter();
        int radius = region.generatingStep.blockStateWriteRadius();
        return Math.abs(center.x() - net.minecraft.core.SectionPos.blockToSectionCoord(pos.getX())) <= radius
                && Math.abs(center.z() - net.minecraft.core.SectionPos.blockToSectionCoord(pos.getZ())) <= radius;
        *///?}
    }
}
