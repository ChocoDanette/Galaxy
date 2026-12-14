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
@Mixin(net.minecraft.world.entity.monster.EnderMan.class)
public abstract class LookingAtMeMixin {
    // 1.21.1: the check lives in EnderMan.isLookingAtMe(Player), with one gaze point (its eyes).
    @Inject(method = "isLookingAtMe", at = @At("HEAD"), cancellable = true)
    private void galaxy$lookingAlongUp(net.minecraft.world.entity.player.Player viewer, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        GravityFrame selfFrame = GravityFrames.tilted(self);
        if (selfFrame == null && GravityFrames.tilted(viewer) == null) {
            return;
        }
        if (net.neoforged.neoforge.common.CommonHooks.shouldSuppressEnderManAnger((net.minecraft.world.entity.monster.EnderMan) self,
                viewer, viewer.getInventory().armor.get(3))) {
            cir.setReturnValue(false);
            return;
        }
        Vec3 up = selfFrame == null ? new Vec3(0.0, 1.0, 0.0) : Vec3.atLowerCornerOf(GravityFrames.boxAxis(selfFrame).getNormal());
        Vec3 look = viewer.getViewVector(1.0F).normalize();
        Vec3 eyes = viewer.getEyePosition();
        Vec3 spot = self.position().add(up.scale(self.getEyeHeight()));
        Vec3 dir = spot.subtract(eyes);
        double dist = dir.length();
        if (dist < 1.0E-6 || dist > 128.0) {
            cir.setReturnValue(false);
            return;
        }
        double dot = look.dot(dir.scale(1.0 / dist));
        cir.setReturnValue(dot > 1.0 - 0.025 / dist
                && self.level().clip(new ClipContext(eyes, spot, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType()
                        == net.minecraft.world.phys.HitResult.Type.MISS);
    }
}
