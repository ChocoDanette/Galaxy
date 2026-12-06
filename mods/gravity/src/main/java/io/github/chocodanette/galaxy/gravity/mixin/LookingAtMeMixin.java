package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * "Is that player looking at me?" (an Enderman deciding to get angry). Vanilla puts the spot
 * being looked at straight above the mob's feet along world Y, and the player's eyes above
 * theirs, so on a planet's side or underside looking at an Enderman's feet could count as
 * staring into its eyes. Here both are measured along each one's own up.
 */
@Mixin(LivingEntity.class)
public abstract class LookingAtMeMixin {
    @Inject(method = "isLookingAtMe", at = @At("HEAD"), cancellable = true)
    private void galaxy$lookingAlongUp(LivingEntity viewer, double coneSize, boolean adjustForDistance,
            boolean seeThroughTransparentBlocks, double[] gazeHeights, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        GravityFrame selfFrame = GravityFrames.tilted(self);
        if (selfFrame == null && GravityFrames.tilted(viewer) == null) {
            return;
        }
        Vec3 up = selfFrame == null ? new Vec3(0.0, 1.0, 0.0) : GravityFrames.boxAxis(selfFrame).getUnitVec3();
        Vec3 look = viewer.getViewVector(1.0F).normalize();
        Vec3 eyes = viewer.getEyePosition();
        for (double gazeHeight : gazeHeights) {
            Vec3 spot = self.position().add(up.scale(gazeHeight - self.getY()));
            Vec3 dir = spot.subtract(eyes);
            double dist = dir.length();
            if (dist < 1.0E-6) {
                continue;
            }
            double dot = look.dot(dir.scale(1.0 / dist));
            if (dot > 1.0 - coneSize / (adjustForDistance ? dist : 1.0)
                    && viewer.hasLineOfSight(self, seeThroughTransparentBlocks ? ClipContext.Block.VISUAL : ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, gazeHeight)) {
                cir.setReturnValue(true);
                return;
            }
        }
        cir.setReturnValue(false);
    }
}
