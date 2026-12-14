package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.culling.Frustum;

/**
 * Safety net: vanilla steps the culling camera back along the view until a cube around it fits
 * in view. With a broken (not a number) camera turn that loop never ends and the game freezes,
 * so skip the step then.
 */
@Mixin(Frustum.class)
public abstract class FrustumMixin {
    @Shadow
    private Vector4f viewVector;
    @Shadow
    private double camX;
    @Shadow
    private double camY;
    @Shadow
    private double camZ;

    @Inject(method = "offsetToFullyIncludeCameraCube", at = @At("HEAD"), cancellable = true)
    private void galaxy$noEndlessLoop(int cubeSize, CallbackInfoReturnable<Frustum> cir) {
        boolean broken = !Double.isFinite(camX) || !Double.isFinite(camY) || !Double.isFinite(camZ)
                || viewVector == null || !Float.isFinite(viewVector.x) || !Float.isFinite(viewVector.y)
                || !Float.isFinite(viewVector.z)
                || viewVector.x * viewVector.x + viewVector.y * viewVector.y + viewVector.z * viewVector.z < 1.0E-6F;
        if (broken) {
            cir.setReturnValue((Frustum) (Object) this);
        }
    }
}
