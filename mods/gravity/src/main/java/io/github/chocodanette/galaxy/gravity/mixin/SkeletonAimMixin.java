package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;
import io.github.chocodanette.galaxy.gravity.GravityMath;
import io.github.chocodanette.galaxy.gravity.GravityWorld;

/**
 * Skeletons (and strays, and the like) aim along planet gravity. Vanilla aims at a third of
 * the target's height along world Y and lifts the shot along world Y to make up for the
 * arrow's drop. On a planet the target stands along its own "up" and the arrow drops toward
 * the planet, so shots went over, under or beside their target, most of all underground.
 */
@Mixin(AbstractSkeleton.class)
public abstract class SkeletonAimMixin {
    @WrapOperation(method = "performRangedAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;shoot(DDDFF)V"))
    private void galaxy$aimAlongPlanet(AbstractArrow arrow,
            double xd, double yd, double zd, float power, float uncertainty, Operation<Void> original,
            @Local(argsOnly = true) LivingEntity target) {
        GravityWorld world = GravityFrames.worldFor(arrow);
        if (world.fields().isEmpty()) {
            original.call(arrow, xd, yd, zd, power, uncertainty);
            return;
        }
        // A third of the way up the target's body, along its own up.
        GravityFrame targetFrame = GravityFrames.tilted(target);
        Vec3 targetUp = targetFrame == null ? new Vec3(0, 1, 0) : Vec3.atLowerCornerOf(GravityFrames.boxAxis(targetFrame).getNormal());
        Vec3 aim = target.position().add(targetUp.scale(target.getBbHeight() / 3.0)).subtract(arrow.position());
        // Lift the shot against the arrow's own fall, by a fifth of the distance across it.
        Vec3 arrowUp = GravityMath.downDirection(world, arrow.position()).scale(-1);
        Vec3 across = aim.subtract(arrowUp.scale(aim.dot(arrowUp)));
        Vec3 shot = aim.add(arrowUp.scale(across.length() * 0.2));
        original.call(arrow, shot.x, shot.y, shot.z, power, uncertainty);
    }
}
