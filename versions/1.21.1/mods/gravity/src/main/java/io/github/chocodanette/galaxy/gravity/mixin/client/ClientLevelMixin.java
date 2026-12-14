package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.multiplayer.ClientLevel;

import io.github.chocodanette.galaxy.gravity.Space;

/**
 * Vanilla shades block faces by world direction: tops bright, bottoms dark. On a planet there
 * is no up, so in space every face gets the same shade and planets look the same all around.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    // 1.21.1: block sides are shaded by ClientLevel.getShade (26.x: cardinalLighting).
    @Inject(method = {"getShade(Lnet/minecraft/core/Direction;Z)F", "getShade(FFFZ)F"}, at = @At("HEAD"), cancellable = true)
    private void galaxy$evenLightInSpace(CallbackInfoReturnable<Float> cir) {
        if (Space.isSpace((ClientLevel) (Object) this)) {
            cir.setReturnValue(0.9F);
        }
    }
}
