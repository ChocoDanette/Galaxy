package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * "Are my eyes under water?" checked at your real eyes on a planet. Vanilla looks straight
 * above your feet along world up, which on a planet's side or bottom is not where your head
 * is (on the bottom it is inside the ground). That check decides swimming (sprinting under
 * water), losing breath, the underwater view and more.
 */
@Mixin(EntityFluidInteraction.class)
public abstract class FluidEyesMixin {
    @org.spongepowered.asm.mixin.Unique
    private static final String UPDATE =
            //? if >=26.3 {
            "update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Z";
            //?} else {
            /*"update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)V";
            *///?}

    @WrapOperation(method = UPDATE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBlockX()I"))
    private int galaxy$eyeBlockX(Entity entity, Operation<Integer> original) {
        return galaxy$tilted(entity) ? Mth.floor(entity.getEyePosition().x) : original.call(entity);
    }

    @WrapOperation(method = UPDATE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getEyeY()D"))
    private double galaxy$eyeY(Entity entity, Operation<Double> original) {
        return galaxy$tilted(entity) ? entity.getEyePosition().y : original.call(entity);
    }

    @WrapOperation(method = UPDATE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBlockZ()I"))
    private int galaxy$eyeBlockZ(Entity entity, Operation<Integer> original) {
        return galaxy$tilted(entity) ? Mth.floor(entity.getEyePosition().z) : original.call(entity);
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean galaxy$tilted(Entity entity) {
        return GravityFrames.tilted(entity) != null;
    }
}
