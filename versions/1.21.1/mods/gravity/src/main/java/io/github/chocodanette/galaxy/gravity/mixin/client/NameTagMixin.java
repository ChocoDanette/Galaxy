package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;

import io.github.chocodanette.galaxy.gravity.client.TiltedEntityRendering;

/**
 * A tilted player's or mob's name tag faces the camera straight, instead of leaning with the
 * entity (see {@link TiltedEntityRendering#nameTagCamera}).
 */
@Mixin(EntityRenderer.class)
public abstract class NameTagMixin {
    @WrapOperation(method = "renderNameTag", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;cameraOrientation()Lorg/joml/Quaternionf;"))
    private Quaternionf galaxy$straightTag(EntityRenderDispatcher dispatcher, Operation<Quaternionf> original) {
        Quaternionf camera = original.call(dispatcher);
        Quaternionf straight = TiltedEntityRendering.nameTagCamera(camera);
        return straight == null ? camera : straight;
    }
}
