package io.github.chocodanette.galaxy.gravity;

import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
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
 * Loot from mobs a player killed does the same. Drops nobody caused (explosions, mobs, blocks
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
     * Loot from a mob a player killed falls along the player's down too, like mined blocks:
     * a mob deep in a mine keeps its own down there, which may not be the planet's.
     */
    private static void onMobDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        GravityFrame victimFrame = GravityFrames.tilted(victim);
        if (victimFrame != null) {
            // Vanilla drops loot at the mob's feet, with a little hop along world up. On a
            // planet's side the feet touch the ground sideways, so half the item sat inside the
            // ground, and an item inside blocks moves through them: it fell right through the
            // planet and came out on the far side. Start it just above the feet, along the
            // mob's own up, and hop the same way.
            Direction up = GravityFrames.boxAxis(victimFrame);
            for (ItemEntity item : event.getDrops()) {
                Vec3 center = victim.position().add(up.getUnitVec3().scale(ITEM_LIFT));
                item.setPos(center.subtract(0.0, item.getBbHeight() / 2.0, 0.0));
                item.setDeltaMovement(turnToDown(item.getDeltaMovement(), up.getOpposite()));
            }
        }
        if (!(event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player killer)) {
            return;
        }
        GravityFrame frame = GravityFrames.of(killer);
        if (frame == null || GravityFrames.worldFor(killer).fields().isEmpty()) {
            return;
        }
        Direction down = GravityFrames.boxAxis(frame).getOpposite();
        for (ItemEntity item : event.getDrops()) {
            item.setData(DOWN.get(), (byte) down.get3DDataValue());
        }
    }

    /** How far above a dead mob's feet (along its up) its loot starts: clear of the ground under it. */
    private static final double ITEM_LIFT = 0.25;

    /**
     * A movement meant for world down (vanilla's little hop up, its sideways spread) turned to
     * go the same way around another down.
     */
    public static Vec3 turnToDown(Vec3 movement, Direction down) {
        if (down == Direction.DOWN) {
            return movement;
        }
        org.joml.Vector3f turned = new org.joml.Quaternionf()
                .rotationTo(new org.joml.Vector3f(0, -1, 0), down.getUnitVec3f())
                .transform(new org.joml.Vector3f((float) movement.x, (float) movement.y, (float) movement.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    private static void onDrops(BlockDropsEvent event) {
        GravityWorld world = PlanetFluids.worldOf(event.getLevel());
        if (world == null || world.fields().isEmpty()) {
            return;
        }
        Direction down = null;
        if (event.getBreaker() instanceof LivingEntity breaker && GravityFrames.of(breaker) != null) {
            down = GravityFrames.boxAxis(GravityFrames.of(breaker)).getOpposite();
            for (ItemEntity item : event.getDrops()) {
                item.setData(DOWN.get(), (byte) down.get3DDataValue());
            }
        }
        if (down == null) {
            down = PlanetFluids.downAt(world, event.getPos());
        }
        // Vanilla gives drops a little hop along world up. Hop along the way they will fall
        // instead: on a planet's side the hop sent them drifting off sideways.
        for (ItemEntity item : event.getDrops()) {
            item.setDeltaMovement(turnToDown(item.getDeltaMovement(), down));
        }
    }

    /**
     * Past the planet's ground by more than this (blocks), an item falls the planet's way again
     * (the same margin players get when they leave a mine).
     */
    public static final double KEEP_DOWN_OUTSIDE = 1.0;

    /** The item falls along the planet's own down from now on. */
    public static void release(Entity entity) {
        if (!entity.level().isClientSide() && entity.hasData(DOWN.get())) {
            entity.setData(DOWN.get(), (byte) -1);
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
