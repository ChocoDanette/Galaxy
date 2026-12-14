package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import net.minecraft.world.phys.AABB;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Melee reach on a planet's side: vanilla grows the attack box along world X and Z only, so a
 * mob on a side face couldn't hit someone in front of it along world Y.
 */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "getAttackBoundingBox", at = @At("RETURN"), cancellable = true)
    private void galaxy$attackBox(CallbackInfoReturnable<AABB> cir) {
        double reach = Math.sqrt(2.04F) - 0.6F;
        Mob self = (Mob) (Object) this;
        if (GravityFrames.tilted(self) != null && self.getVehicle() == null) {
            cir.setReturnValue(GravityFrames.inflateAlongFrame(self, self.getBoundingBox(), reach, 0.0));
        }
    }

    /**
     * Turning to face a target (slimes and magma cubes before a hop, skeletons while they
     * shoot) in the mob's own frame. Vanilla measures the turn around world Y, so a mob on a
     * planet's side or upside down in a hollow planet faced the wrong way.
     */
    @Inject(method = "lookAt", at = @At("HEAD"), cancellable = true)
    private void galaxy$lookAtInFrame(Entity target, float yMax, float xMax, CallbackInfo ci) {
        Mob self = (Mob) (Object) this;
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            return;
        }
        ci.cancel();
        Vec3 aim = target.getBoundingBox().getCenter().subtract(self.getEyePosition());
        Vec3 local = frame.toLocal(aim);
        double flat = Math.sqrt(local.x * local.x + local.z * local.z);
        float yaw = (float) (Mth.atan2(local.z, local.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(local.y, flat) * Mth.RAD_TO_DEG);
        self.setXRot(galaxy$approach(self.getXRot(), pitch, xMax));
        self.setYRot(galaxy$approach(self.getYRot(), yaw, yMax));
    }

    private static float galaxy$approach(float from, float to, float max) {
        float diff = Mth.clamp(Mth.wrapDegrees(to - from), -max, max);
        return from + diff;
    }
}
