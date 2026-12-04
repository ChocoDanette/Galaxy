package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.client.TiltedEntityRendering;

/**
 * Name tags above tilted players and mobs sit above their heads (along their own up) but face
 * the camera straight, like on a planet's top, instead of leaning with the body.
 */
@Mixin(EntityRenderer.class)
public abstract class NameTagMixin {
    @WrapOperation(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitNameTag(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/phys/Vec3;ILnet/minecraft/network/chat/Component;ZILnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void galaxy$straightTag(SubmitNodeCollector collector, PoseStack poseStack, Vec3 attachment, int offset,
            Component name, boolean seeThrough, int lightCoords, CameraRenderState camera, Operation<Void> original) {
        Quaternionf straight = TiltedEntityRendering.nameTagCamera(camera.orientation);
        if (straight == null) {
            original.call(collector, poseStack, attachment, offset, name, seeThrough, lightCoords, camera);
            return;
        }
        Quaternionf keep = new Quaternionf(camera.orientation);
        camera.orientation.set(straight);
        try {
            original.call(collector, poseStack, attachment, offset, name, seeThrough, lightCoords, camera);
        } finally {
            camera.orientation.set(keep);
        }
    }
}
