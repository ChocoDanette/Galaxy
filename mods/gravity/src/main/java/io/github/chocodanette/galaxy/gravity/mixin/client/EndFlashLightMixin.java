package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.EndFlashState;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;

import io.github.chocodanette.galaxy.gravity.Space;

/**
 * The End's purple flashes light the world through sky light. In a galaxy, space light
 * reaches the sides and undersides of planets only where the server lit them, and the game
 * relights blocks you change the vanilla way (from above only), so a flash lit some faces and
 * left others dark. In space the flash still shows in the sky, but no longer lights blocks:
 * every face keeps the same End light.
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class EndFlashLightMixin {
    @WrapOperation(method = "extract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;endFlashState()Lnet/minecraft/client/renderer/EndFlashState;"))
    private EndFlashState galaxy$noFlashLightInSpace(ClientLevel level, Operation<EndFlashState> original) {
        return Space.isSpace(level) ? null : original.call(level);
    }
}
