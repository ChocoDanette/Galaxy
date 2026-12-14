package io.github.chocodanette.galaxy.gravity.mixin.client;

import io.github.chocodanette.galaxy.gravity.client.SpaceSky;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Space keeps its black sky even near a planet whose biome has a blue one (planets are vanilla
 * biomes, so their plants and colors match). The fog blends toward this color too, so it stays dark.
 */
@Mixin(ClientLevel.class)
public abstract class SpaceSkyColorMixin {
    @Inject(method = "getSkyColor", at = @At("HEAD"), cancellable = true)
    private void galaxy$blackSpaceSky(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (SpaceSky.isShowing((ClientLevel) (Object) this)) {
            cir.setReturnValue(Vec3.ZERO);
        }
    }
}
