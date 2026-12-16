package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Vanilla nudges your own player sideways out of any block that overlaps a column around its
 * feet, assuming "up" is world up. On a planet's side or underside the planet itself fills
 * those columns, so the player was pushed off the surface every tick and kept falling back.
 * The nudge is skipped while tilted.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "moveTowardsClosestSpace", at = @At("HEAD"), cancellable = true)
    private void galaxy$noSidewaysPushWhileTilted(double x, double z, CallbackInfo ci) {
        if (GravityFrames.tilted((LocalPlayer) (Object) this) != null) {
            ci.cancel();
        }
    }

    /** Flying up (jump) and down (sneak) go along your own up, not world up. */
    //? if >=26.4 {
    /*// Minecraft 26.4: the flying push is addDeltaMovement(0, y, 0).
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;addDeltaMovement(DDD)V"))
    private void galaxy$flyAlongLocalUp(LocalPlayer self, double xd, double yd, double zd, Operation<Void> original) {
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            original.call(self, xd, yd, zd);
            return;
        }
        Vec3 push = frame.up().scale(yd);
        original.call(self, xd + push.x, push.y, zd + push.z);
    *///?} else {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void galaxy$flyAlongLocalUp(LocalPlayer self, Vec3 movement, Operation<Void> original) {
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            original.call(self, movement);
            return;
        }
        double vertical = movement.y - self.getDeltaMovement().y;
        original.call(self, self.getDeltaMovement().add(frame.up().scale(vertical)));
    //?}
    }
}
