package io.github.chocodanette.galaxy.gravity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import org.jspecify.annotations.Nullable;

/**
 * Which way a player turned a block when placing it, for blocks that face their planet
 * ({@link PlanetBlockUp#FACES_PLANET}). Like a log, the side you click decides: grass put on
 * a wall grows out of the wall. Blocks nobody turned aren't listed and keep facing the planet.
 *
 * Each chunk keeps its own small list (a NeoForge chunk attachment), saved with the chunk and
 * sent to players with it, so everyone sees the same thing. A block only keeps its entry while
 * it is a block that faces its planet; breaking it, or a piston moving it, forgets the turn.
 */
public final class BlockFacings {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, GalaxyGravity.MODID);

    private record Entry(long pos, byte down) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("pos").forGetter(Entry::pos),
                Codec.BYTE.fieldOf("down").forGetter(Entry::down)).apply(i, Entry::new));
    }

    private static final Codec<Map<Long, Byte>> CODEC = Entry.CODEC.listOf().xmap(
            list -> {
                Map<Long, Byte> map = new HashMap<>();
                for (Entry entry : list) {
                    map.put(entry.pos(), entry.down());
                }
                return Map.copyOf(map);
            },
            map -> {
                List<Entry> list = new java.util.ArrayList<>();
                map.forEach((pos, down) -> list.add(new Entry(pos, down)));
                return list;
            });

    private static final StreamCodec<ByteBuf, Map<Long, Byte>> STREAM_CODEC =
            ByteBufCodecs.<ByteBuf, Long, Byte, HashMap<Long, Byte>>map(HashMap::new, ByteBufCodecs.VAR_LONG,
                    ByteBufCodecs.BYTE).map(Map::copyOf, HashMap::new);

    /** Turned blocks of a chunk: block position (as a long) to the "down" the player chose. */
    public static final Supplier<AttachmentType<Map<Long, Byte>>> FACINGS = ATTACHMENTS.register("block_facings",
            () -> AttachmentType.<Map<Long, Byte>>builder(() -> Map.of())
                    .serialize(CODEC.fieldOf("facings"), map -> !map.isEmpty())
                    .sync(new AttachmentSyncHandler<>() {
                        @Override
                        public void write(RegistryFriendlyByteBuf buf, Map<Long, Byte> facings, boolean initialSync) {
                            STREAM_CODEC.encode(buf, facings);
                        }

                        @Override
                        public Map<Long, Byte> read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf,
                                @Nullable Map<Long, Byte> previous) {
                            Map<Long, Byte> facings = STREAM_CODEC.decode(buf);
                            redrawChanges(previous == null ? Map.of() : previous, facings);
                            return facings;
                        }
                    })
                    .build());

    /** Redraws a block whose turn changed; the player's side sets it (servers draw nothing). */
    public static Consumer<BlockPos> redraw = pos -> {
    };

    private static void redrawChanges(Map<Long, Byte> before, Map<Long, Byte> after) {
        for (Map.Entry<Long, Byte> entry : after.entrySet()) {
            if (!entry.getValue().equals(before.get(entry.getKey()))) {
                redraw.accept(BlockPos.of(entry.getKey()));
            }
        }
        for (Long key : before.keySet()) {
            if (!after.containsKey(key)) {
                redraw.accept(BlockPos.of(key));
            }
        }
    }

    private BlockFacings() {
    }

    static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    /** The down a player chose for the block here, or null when it follows its planet. */
    public static @Nullable Direction get(@Nullable Level level, BlockPos pos) {
        if (level == null) {
            return null;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) {
            return null;
        }
        Map<Long, Byte> facings = chunk.getExistingDataOrNull(FACINGS.get());
        if (facings == null || facings.isEmpty()) {
            return null;
        }
        Byte down = facings.get(pos.asLong());
        return down == null ? null : Direction.from3DDataValue(down);
    }

    /** Remembers the down chosen for the block here (null forgets it), and tells players. */
    public static void set(Level level, BlockPos pos, @Nullable Direction down) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) {
            return;
        }
        Map<Long, Byte> facings = chunk.getExistingDataOrNull(FACINGS.get());
        long key = pos.asLong();
        Byte old = facings == null ? null : facings.get(key);
        Byte wanted = down == null ? null : (byte) down.get3DDataValue();
        if (java.util.Objects.equals(old, wanted)) {
            return;
        }
        Map<Long, Byte> changed = facings == null ? new HashMap<>() : new HashMap<>(facings);
        if (wanted == null) {
            changed.remove(key);
        } else {
            changed.put(key, wanted);
        }
        chunk.setData(FACINGS.get(), Map.copyOf(changed));
        chunk.markUnsaved();
        if (!level.isClientSide()) {
            chunk.syncData(FACINGS.get());
        }
    }

    /**
     * Remembers the down of a block that world generation put on a planet's side, in a chunk
     * that is still being generated. Nothing is sent: players get the list with the chunk.
     */
    public static void setGenerated(net.minecraft.world.level.chunk.ChunkAccess chunk, BlockPos pos, Direction down) {
        Map<Long, Byte> facings = chunk.getExistingDataOrNull(FACINGS.get());
        Map<Long, Byte> changed = facings == null ? new HashMap<>() : new HashMap<>(facings);
        changed.put(pos.asLong(), (byte) down.get3DDataValue());
        chunk.setData(FACINGS.get(), Map.copyOf(changed));
    }

    /** Whether any block of this chunk is turned (a quick check before looking closer). */
    public static boolean hasAny(LevelChunk chunk) {
        Map<Long, Byte> facings = chunk.getExistingDataOrNull(FACINGS.get());
        return facings != null && !facings.isEmpty();
    }
}
