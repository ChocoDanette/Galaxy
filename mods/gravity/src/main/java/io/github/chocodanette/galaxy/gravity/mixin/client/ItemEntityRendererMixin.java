package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.core.Direction;


/** Dropped items stand, bob and spin along the planet's "up" (straight, along a block side), so they lie flat on any side. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    /** Half the height of a dropped item's box. */
    @org.spongepowered.asm.mixin.Unique
    private static final float ITEM_HALF = 0.125F;

    @Inject(method = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"))
    private void galaxy$tiltStart(ItemEntity item, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
            int light, CallbackInfo ci) {
        poseStack.pushPose();
        // The same straight down the item falls along (see EntityMixin): the down of the block
        // it is in, never the slanted pull near an edge, so it lies flat on the face under it.
        Direction down = io.github.chocodanette.galaxy.gravity.client.TiltedEntityRendering.itemDownOf(item);
        if (down != null && down != Direction.DOWN) {
            // Turned around the middle of the item's box, so it lies on the ground the box rests on.
            Vector3f up = down.getOpposite().step();
            poseStack.translate(0.0F, ITEM_HALF, 0.0F);
            poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), up));
            poseStack.translate(0.0F, -ITEM_HALF, 0.0F);
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"))
    private void galaxy$tiltEnd(ItemEntity item, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
            int light, CallbackInfo ci) {
        poseStack.popPose();
    }
}
