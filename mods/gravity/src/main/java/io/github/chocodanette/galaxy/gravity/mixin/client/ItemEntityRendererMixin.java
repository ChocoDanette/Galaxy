package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;


/** Dropped items stand, bob and spin along the planet's "up" (straight, along a block side), so they lie flat on any side. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    /** Half the height of a dropped item's box. */
    @org.spongepowered.asm.mixin.Unique
    private static final float ITEM_HALF = 0.125F;

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"))
    private void galaxy$tiltStart(ItemEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
            CameraRenderState camera, CallbackInfo ci) {
        poseStack.pushPose();
        // The same straight down the item falls along (see EntityMixin): the down of the block
        // it is in, never the slanted pull near an edge, so it lies flat on the face under it.
        Direction down = io.github.chocodanette.galaxy.gravity.client.TiltedEntityRendering.itemDown(state);
        if (down != null && down != Direction.DOWN) {
            // Turned around the middle of the item's box, so it lies on the ground the box rests on.
            Vector3f up = down.getOpposite().step();
            poseStack.translate(0.0F, ITEM_HALF, 0.0F);
            //? if >=26.3 {
            poseStack.rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), up));
            //?} else {
            /*poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), up));
            *///?}
            poseStack.translate(0.0F, -ITEM_HALF, 0.0F);
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("RETURN"))
    private void galaxy$tiltEnd(ItemEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
            CameraRenderState camera, CallbackInfo ci) {
        poseStack.popPose();
    }
}
