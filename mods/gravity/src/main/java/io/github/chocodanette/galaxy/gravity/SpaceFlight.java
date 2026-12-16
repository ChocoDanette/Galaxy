package io.github.chocodanette.galaxy.gravity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Creative and spectator flight. No planet ever pulls a flying player. Inside a planet's range
 * (and in its caves) your down is the same as when walking there: it follows the planet, and
 * stays put underground, so flying around a planet or through a cave works like walking.
 * Out in open space, outside every range, flight is free: your frame follows your view, so
 * you can turn any way you like, loops included. Flying into a range turns you back toward
 * that planet. The same free view applies while drifting
 * between planets, outside every planet's range (see {@link #isDrifting}).
 *
 * The flying player's own game decides the frame and tells the server, which passes it on to
 * everyone who can see them.
 */
public final class SpaceFlight {
    private SpaceFlight() {
    }

    /**
     * True when this player is free-flying: flying (creative or spectator) in open space,
     * outside every planet's range. Inside a range (and in caves) flight keeps the same down
     * as walking there, so moving around a planet works like walking on it.
     */
    public static boolean isFreeFlying(Entity entity) {
        return entity instanceof Player player && player.getAbilities().flying
                && GravityFrames.inOpenSpace(player, GravityFrames.worldFor(player));
    }

    /** True when this player is flying (creative or spectator): no planet pulls them. */
    public static boolean isFlying(Entity entity) {
        return entity instanceof Player player && player.getAbilities().flying;
    }

    /**
     * True when this player drifts between planets (outside every range, not flying): the
     * view is free there too, so looking up or down turns the whole body, loops included.
     */
    public static boolean isDrifting(Entity entity) {
        return entity instanceof Player player && !player.getAbilities().flying && !player.isPassenger()
                && GravityFrames.inOpenSpace(player, GravityFrames.worldFor(player));
    }

    /** True when the player's own game turns their frame (free flight or drifting). */
    public static boolean hasFreeView(Entity entity) {
        return isFreeFlying(entity) || isDrifting(entity);
    }

    /** True when the entity's frame is currently held by free flight. */
    public static boolean holdsFrame(Entity entity) {
        GravityFrame frame = GravityFrames.of(entity);
        return frame != null && frame.isFree();
    }

    /** On the server: a flying player reports their frame. */
    static void onFromPlayer(ServerPlayer player, FlightFramePayload payload) {
        boolean allowed = payload.free() && hasFreeView(player);
        GravityFrame frame = player.getData(GravityFrames.FRAME);
        if (allowed) {
            frame.snapTo(payload.rotation());
        }
        frame.setFree(allowed);
        PacketDistributor.sendToPlayersTrackingEntity(player,
                new FlightFrameUpdatePayload(player.getId(), allowed, frame.currentRotation()));
    }

    /** On a player's game: another player's frame while they free-fly. */
    static void onFromServer(Level level, FlightFrameUpdatePayload payload) {
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(payload.entityId());
        if (entity instanceof Player player && !player.isLocalPlayer()) {
            GravityFrame frame = player.getData(GravityFrames.FRAME);
            if (payload.free()) {
                frame.snapTo(payload.rotation());
            }
            frame.setFree(payload.free());
        }
    }
}
