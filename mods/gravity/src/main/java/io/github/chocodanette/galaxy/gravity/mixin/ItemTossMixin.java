package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Throwing or dropping an item on a planet's side or underside. Vanilla lets the item go just
 * below your eyes along world up and throws it along world "forward" and world up. Here it
 * leaves your hand along your own up and flies where you look, like on a planet's top.
 */
@Mixin(Player.class)
public abstract class ItemTossMixin {
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("RETURN"))
    private void galaxy$tossAlongFrame(ItemStack itemStack, boolean randomly, boolean thrownFromHand,
            CallbackInfoReturnable<ItemEntity> cir) {
        ItemEntity item = cir.getReturnValue();
        LivingEntity self = (LivingEntity) (Object) this;
        GravityFrame frame = GravityFrames.of(self);
        if (item == null || frame == null || !(frame.isTilted() || frame.hasViewTilt())) {
            return;
        }
        Vec3 hand = self.getEyePosition().subtract(frame.up().scale(0.3));
        item.setPos(hand.x, hand.y, hand.z);
        Vec3 local = item.getDeltaMovement();
        if (randomly) {
            item.setDeltaMovement(frame.toWorld(local));
        } else {
            org.joml.Vector3f v = frame.viewRotation(1.0F).transform(
                    new org.joml.Vector3f((float) local.x, (float) local.y, (float) local.z));
            item.setDeltaMovement(new Vec3(v.x, v.y, v.z));
        }
    }
}
