package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/** Snowballs, eggs, pearls and potions start at the thrower's eyes (see {@link ShooterEyesMixin}). */
@Mixin(ThrowableItemProjectile.class)
public abstract class ThrownEyesMixin {
    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("RETURN"))
    private void galaxy$fromEyes(EntityType<?> type, LivingEntity owner, Level level, ItemStack item, CallbackInfo ci) {
        GravityFrames.startAtEyes((ThrowableItemProjectile) (Object) this, owner);
    }
}
