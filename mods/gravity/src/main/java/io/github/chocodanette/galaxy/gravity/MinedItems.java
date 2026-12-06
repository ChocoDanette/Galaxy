package io.github.chocodanette.galaxy.gravity;

import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import org.jspecify.annotations.Nullable;

/**
 * Items from a block someone broke fall along that person's own down, not the planet's down
 * where the block was. Deep in a mine your down stays what it was when you went in, while the
 * planet's down can point sideways there, which sent the drops flying off along the tunnel.
 * Loot from mobs a player killed falls along the mob's own down. Drops nobody caused (explosions, mobs, blocks
 * that pop off) keep the planet's down.
 *
 * The direction is kept on the item (saved, and sent to players so their game moves it the
 * same way).
 */
public final class MinedItems {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, GalaxyGravity.MODID);

    /** The down the item falls along, as a direction's 3D data value; -1 means the planet's. */
    public static final Supplier<AttachmentType<Byte>> DOWN = ATTACHMENTS.register("mined_down",
            () -> AttachmentType.builder(() -> (byte) -1)
                    .serialize(Codec.BYTE.fieldOf("down"), down -> down >= 0)
                    .sync(ByteBufCodecs.BYTE)
                    .build());

    private MinedItems() {
    }

    static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(MinedItems::onDrops);
        NeoForge.EVENT_BUS.addListener(MinedItems::onMobDrops);
    }

    /**
     * Loot from a mob a player killed falls along the mob's own down, onto the ground it stood
     * on: a mob deep in a mine keeps its own down there, which may not be the planet's. (It
     * used to follow the killer's down, which threw the loot off the planet whenever the mob
     * stood on another side than the player, as Endermen often do on small Nether planets.)
     */
    private static void onMobDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        GravityFrame frame = GravityFrames.of(victim);
        if (frame == null || frame.isFree() || GravityFrames.worldFor(victim).fields().isEmpty()) {
            return;
        }
        Direction down = GravityFrames.boxAxis(frame).getOpposite();
        for (ItemEntity item : event.getDrops()) {
            item.setData(DOWN.get(), (byte) down.get3DDataValue());
        }
    }

    private static void onDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof LivingEntity breaker)) {
            return;
        }
        GravityFrame frame = GravityFrames.of(breaker);
        if (frame == null || GravityFrames.worldFor(breaker).fields().isEmpty()) {
            return;
        }
        Direction down = GravityFrames.boxAxis(frame).getOpposite();
        for (ItemEntity item : event.getDrops()) {
            item.setData(DOWN.get(), (byte) down.get3DDataValue());
        }
    }

    /** The down a mined item falls along, or null for the planet's own. */
    public static @Nullable Direction downOf(Entity entity) {
        if (!(entity instanceof ItemEntity)) {
            return null;
        }
        Byte down = entity.getExistingDataOrNull(DOWN.get());
        return down == null || down < 0 ? null : Direction.from3DDataValue(down);
    }
}
