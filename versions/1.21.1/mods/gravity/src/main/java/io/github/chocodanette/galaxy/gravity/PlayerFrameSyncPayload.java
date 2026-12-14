package io.github.chocodanette.galaxy.gravity;

import java.util.Optional;

import org.joml.Quaternionf;

import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server to a player: "this is which way your gravity points". Both sides work out a player's
 * gravity on their own, and almost always agree. When they don't (deep in a tunnel close to
 * another side of the planet, for one), the player's game falls one way while the server
 * expects another, and the server keeps sending the player back: an endless fall in mid-air.
 * When that happens a few times in a row, the server sends its gravity and the player's game
 * takes it, so both agree again.
 */
public record PlayerFrameSyncPayload(Quaternionf rotation, int stepUp, Optional<Vec3> keptUp) implements CustomPacketPayload {
    public static final Type<PlayerFrameSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(GalaxyGravity.MODID, "player_frame_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerFrameSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.QUATERNIONF.map(Quaternionf::new, q -> q), PlayerFrameSyncPayload::rotation,
            ByteBufCodecs.VAR_INT, PlayerFrameSyncPayload::stepUp,
            ByteBufCodecs.optional(io.github.chocodanette.galaxy.core.compat.Compat.VEC3_STREAM_CODEC), PlayerFrameSyncPayload::keptUp,
            PlayerFrameSyncPayload::new);

    /** Sent-backs in a row before the server hands over its gravity. */
    public static final int SENT_BACK_LIMIT = 4;

    @Override
    public Type<PlayerFrameSyncPayload> type() {
        return TYPE;
    }

    /** On the server: sends this player their gravity as the server has it. */
    public static void send(ServerPlayer player) {
        GravityFrame frame = player.getData(GravityFrames.FRAME);
        if (frame.isFree()) {
            return;
        }
        Direction step = frame.stepUp();
        PacketDistributor.sendToPlayer(player, new PlayerFrameSyncPayload(frame.currentRotation(),
                step == null ? -1 : step.get3DDataValue(), Optional.ofNullable(frame.keptUp())));
    }

    /** On the player's game: take the server's gravity. */
    static void onFromServer(Player player, PlayerFrameSyncPayload payload) {
        if (player == null) {
            return;
        }
        GravityFrame frame = player.getData(GravityFrames.FRAME);
        if (frame.isFree()) {
            return;
        }
        Direction before = GravityFrames.boxAxis(frame);
        frame.snapTo(payload.rotation());
        frame.setStepUp(payload.stepUp() < 0 ? null : Direction.from3DDataValue(payload.stepUp()));
        frame.setKeptUp(payload.keptUp().orElse(null));
        frame.updateKeptInAir(false);
        GravityFrames.afterTurn(player, before);
    }
}
