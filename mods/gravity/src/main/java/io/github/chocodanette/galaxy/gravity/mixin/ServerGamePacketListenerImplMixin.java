package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if <26.3 {
/*import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
*///?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;
import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.MoveDebug;
import io.github.chocodanette.galaxy.gravity.PlayerFrameSyncPayload;

/**
 * Server checks on player movement that assume vanilla gravity.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    /**
     * The server kicks players who stay in the air too long ("Flying is not enabled"), measured
     * against world down. In a dimension with planets, floating and coasting between planets is
     * normal, so don't count it there.
     */
    @Inject(method = "getMaximumFlyingTicks", at = @At("HEAD"), cancellable = true)
    private void galaxy$floatingInSpace(Entity entity, CallbackInfoReturnable<Integer> cir) {
        if (galaxy$hasPlanets(entity)) {
            cir.setReturnValue(Integer.MAX_VALUE);
        }
    }

    /**
     * The "moved too quickly" check sends players back (stopping them dead) above about 10
     * blocks a tick. Falling between planets with little drag gets there, so in a dimension
     * with planets skip that speed check, like single player does. Collision checks stay.
     */
    @Inject(method = "shouldCheckPlayerMovement", at = @At("HEAD"), cancellable = true)
    private void galaxy$noSpeedCheckInSpace(boolean isFallFlying, CallbackInfoReturnable<Boolean> cir) {
        if (galaxy$hasPlanets(player)) {
            cir.setReturnValue(false);
        }
    }

    /** Where the player was before this move, to tell which way along their down they moved. */
    @Unique
    private Vec3 galaxy$moveStart = Vec3.ZERO;

    /** Remembers what the player's game last said about standing on ground (for /galaxy debug ground). */
    //? if >=26.3 {
    @Inject(method = "handlePlayerPositionChange", at = @At("HEAD"))
    private void galaxy$rememberMove(double x, double y, double z, float yRot, float xRot, boolean onGround,
            boolean horizontalCollision, CallbackInfo ci) {
        MoveDebug.packet(player, onGround);
    //?} else {
    /*@Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void galaxy$rememberMove(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        MoveDebug.packet(player, packet.isOnGround());
    *///?}
        galaxy$moveStart = player.position();
    }

    /**
     * Vanilla forgets a fall whenever a move goes up in the world (y grows). On a planet's
     * underside, or in a cave below a planet's middle, falling goes up in the world, so every
     * fall there was forgotten: no fall damage. Forget it only when the move goes up along
     * the player's own up.
     */
    //? if >=26.3 {
    @WrapOperation(method = "handlePlayerPositionChange", at = @At(value = "INVOKE",
    //?} else {
    /*@WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
    *///?}
            target = "Lnet/minecraft/server/level/ServerPlayer;resetFallDistance()V"))
    private void galaxy$resetFallAlongUp(ServerPlayer self, Operation<Void> original) {
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame != null) {
            Vec3 up = GravityFrames.boxAxis(frame).getUnitVec3();
            if (self.position().subtract(galaxy$moveStart).dot(up) <= 0.0) {
                return;
            }
        }
        original.call(self);
    }

    /**
     * The server guesses that a player jumped when they leave the ground while moving up in
     * the world (y grows), and then does the jump itself. On a planet's underside or side,
     * stepping off a block can move you up in the world, so the server jumped for you and sent
     * that jump to your game: a hop every time you walked off a block. There, the guess uses
     * the player's own up, and the jump stays on the server (your game already did yours).
     */
    //? if >=26.3 {
    @WrapOperation(method = "handlePlayerPositionChange", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;jumpFromGround()V"))
    private void galaxy$jumpAlongUp(ServerPlayer self, Operation<Void> original, double x, double y, double z,
            float yRot, float xRot, boolean onGround, boolean horizontalCollision) {
    //?} else {
    /*@WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;jumpFromGround()V"))
    private void galaxy$jumpAlongUp(ServerPlayer self, Operation<Void> original, ServerboundMovePlayerPacket packet) {
        double x = packet.getX(self.getX());
        double y = packet.getY(self.getY());
        double z = packet.getZ(self.getZ());
    *///?}
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            original.call(self);
            return;
        }
        Vec3 up = GravityFrames.boxAxis(frame).getUnitVec3();
        if (new Vec3(x, y, z).subtract(self.position()).dot(up) <= 0.0) {
            return;
        }
        boolean marked = self.needsSync;
        original.call(self);
        self.needsSync = marked;
    }

    /** Counts the times the server sent the player back (for /galaxy debug ground). */
    //? if >=26.3 {
    @Inject(method = "handlePlayerPositionChange", at = @At(value = "INVOKE",
    //?} else {
    /*@Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
    *///?}
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;teleport(DDDFF)V"))
    //? if >=26.3 {
    private void galaxy$countCorrection(double x, double y, double z, float yRot, float xRot, boolean onGround,
            boolean horizontalCollision, CallbackInfo ci) {
    //?} else {
    /*private void galaxy$countCorrection(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
    *///?}
        MoveDebug.correction(player);
        // Sent back again and again: the player's game and the server disagree about which way
        // gravity points. Hand the player the server's (see PlayerFrameSyncPayload).
        galaxy$sentBackInARow++;
        if (galaxy$sentBackInARow % PlayerFrameSyncPayload.SENT_BACK_LIMIT == 0 && galaxy$hasPlanets(player)) {
            PlayerFrameSyncPayload.send(player);
        }
    }

    /** Moves in a row the server refused (sent the player back). */
    @Unique
    private int galaxy$sentBackInARow;

    /** A move the server accepted: the two sides agree again. */
    //? if >=26.3 {
    @Inject(method = "handlePlayerPositionChange", at = @At(value = "INVOKE",
    //?} else {
    /*@Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
    *///?}
            target = "Lnet/minecraft/server/level/ServerPlayer;absSnapTo(DDDFF)V"))
    //? if >=26.3 {
    private void galaxy$moveAccepted(double x, double y, double z, float yRot, float xRot, boolean onGround,
            boolean horizontalCollision, CallbackInfo ci) {
    //?} else {
    /*private void galaxy$moveAccepted(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
    *///?}
        galaxy$sentBackInARow = 0;
    }

    private static boolean galaxy$hasPlanets(Entity entity) {
        GravityWorld world = GravityFrames.worldFor(entity);
        return !world.fields().isEmpty() || world.spacePull() > 0;
    }
}
