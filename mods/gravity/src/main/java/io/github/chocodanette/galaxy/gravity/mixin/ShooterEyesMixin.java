package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Arrows (from skeletons, pillagers or your own bow) start at the shooter's eyes. Vanilla puts
 * them at the shooter's feet X and Z with the eyes' height on world Y, so on a planet's side
 * a skeleton's arrows came out a body length away from it, beside its hitbox. Thrown items
 * get the same fix in {@link ThrownEyesMixin}.
 */
@Mixin(AbstractArrow.class)
public abstract class ShooterEyesMixin {
    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("RETURN"))
    private void galaxy$fromEyes(EntityType<?> type, LivingEntity owner, Level level, ItemStack pickup,
            ItemStack weapon, CallbackInfo ci) {
        GravityFrames.startAtEyes((AbstractArrow) (Object) this, owner);
    }
}
