package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import io.github.chocodanette.galaxy.core.compat.SavedDataType;

/**
 * Which nether portal leads to which, saved with the world.
 *
 * Vanilla finds the portal at the other end by looking near the matching spot (the position
 * divided or multiplied by 8). In a galaxy the portal at the other end is built on the
 * nearest planet instead, which can be far from that spot, so the way back looked somewhere
 * else, found nothing and built yet another portal. Every trip now remembers the pair of
 * portals it joined, both ways, and later trips through either one go to the other while it
 * still stands.
 */
public final class PortalLinks extends SavedData {
    /** One end of a link: a dimension and the bottom corner block of a portal there. */
    public record End(ResourceKey<Level> dimension, BlockPos corner) {
        static final Codec<End> CODEC = RecordCodecBuilder.create(i -> i.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(End::dimension),
                BlockPos.CODEC.fieldOf("corner").forGetter(End::corner)
        ).apply(i, End::new));
    }

    record Link(End from, End to) {
        static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                End.CODEC.fieldOf("from").forGetter(Link::from),
                End.CODEC.fieldOf("to").forGetter(Link::to)
        ).apply(i, Link::new));
    }

    public static final Codec<PortalLinks> CODEC = Link.CODEC.listOf()
            .xmap(PortalLinks::new, data -> data.links);

    public static final SavedDataType<PortalLinks> TYPE = new SavedDataType<>(
            ResourceLocation.fromNamespaceAndPath(GalaxyWorldgen.MODID, "portal_links"), PortalLinks::new, CODEC);

    @Override
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return TYPE.save(this, tag, registries);
    }

    /** The most links kept; the oldest go first (each portal pair takes two). */
    private static final int MAX_LINKS = 4096;

    private final List<Link> links;

    public PortalLinks() {
        this(List.of());
    }

    private PortalLinks(List<Link> links) {
        this.links = new ArrayList<>(links);
    }

    /** The links of the whole server (kept with the overworld). */
    public static PortalLinks get(MinecraftServer server) {
        return TYPE.get(server.overworld().getDataStorage());
    }

    /**
     * The portal block a trip through this portal should come out at, if this portal was
     * joined to one that still stands.
     */
    public Optional<BlockPos> destination(ServerLevel from, BlockPos portalBlock, ServerLevel to) {
        End start = new End(from.dimension(), corner(from, portalBlock));
        for (int i = links.size() - 1; i >= 0; i--) {
            Link link = links.get(i);
            if (link.from().equals(start) && link.to().dimension().equals(to.dimension())) {
                BlockPos target = link.to().corner();
                if (isPortal(to.getBlockState(target))) {
                    return Optional.of(target);
                }
            }
        }
        return Optional.empty();
    }

    /** Remembers that these two portals lead to each other (both ways). */
    public void link(ServerLevel from, BlockPos fromBlock, ServerLevel to, BlockPos toBlock) {
        if (!isPortal(from.getBlockState(fromBlock)) || !isPortal(to.getBlockState(toBlock))) {
            return;
        }
        End a = new End(from.dimension(), corner(from, fromBlock));
        End b = new End(to.dimension(), corner(to, toBlock));
        // A portal leads to one portal only: forget its older links first.
        links.removeIf(link -> link.from().equals(a) || link.from().equals(b));
        links.add(new Link(a, b));
        links.add(new Link(b, a));
        while (links.size() > MAX_LINKS) {
            links.remove(0);
        }
        setDirty();
    }

    private static boolean isPortal(BlockState state) {
        return state.is(Blocks.NETHER_PORTAL);
    }

    /**
     * The same block for any block of a portal: the lowest one, then the one farthest toward
     * negative x or z along the portal. Walks along portal blocks only.
     */
    static BlockPos corner(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!isPortal(state)) {
            return pos.immutable();
        }
        Direction.Axis axis = state.getOptionalValue(BlockStateProperties.HORIZONTAL_AXIS).orElse(Direction.Axis.X);
        Direction back = Direction.get(Direction.AxisDirection.NEGATIVE, axis);
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int i = 0; i < 23 && isPortal(level.getBlockState(cursor.below())); i++) {
            cursor.move(Direction.DOWN);
        }
        for (int i = 0; i < 23 && isPortal(level.getBlockState(cursor.relative(back))); i++) {
            cursor.move(back);
        }
        return cursor.immutable();
    }
}
