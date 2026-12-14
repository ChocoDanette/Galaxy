package io.github.chocodanette.galaxy.core.compat;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Minecraft 1.21.1 port helpers: small stand-ins for game methods that only exist in
 * Minecraft 26.x, so the rest of the code can stay close to the 26.x version.
 */
public final class Compat {
    private Compat() {
    }

    /** io.github.chocodanette.galaxy.core.compat.Compat.VEC3_STREAM_CODEC from 26.x: three doubles. */
    public static final StreamCodec<ByteBuf, Vec3> VEC3_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x,
            ByteBufCodecs.DOUBLE, Vec3::y,
            ByteBufCodecs.DOUBLE, Vec3::z,
            Vec3::new);

    /**
     * Entity.isLocalInstanceAuthoritative() from 26.x: true where this side moves the entity.
     * Clients move their own player (and what it rides); the server moves everything else.
     */
    public static boolean isLocalInstanceAuthoritative(Entity entity) {
        if (entity.level().isClientSide()) {
            return entity.isControlledByLocalInstance();
        }
        return !(entity instanceof Player) && !(entity.getControllingPassenger() instanceof Player);
    }
}
