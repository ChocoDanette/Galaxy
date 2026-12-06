package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.level.Level;

import io.github.chocodanette.galaxy.gravity.Space;

/**
 * No weather in space: rain and thunder levels stay at zero in galaxy dimensions. Vanilla's
 * weather cycle kept running in the overworld galaxy, and rain or a storm dims sky light and
 * hides the stars, so planets went darker and brighter again every so often, like a day cycle.
 * (It also rained along world down, and lightning could strike.)
 */
@Mixin(Level.class)
public abstract class SpaceWeatherMixin {
    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void galaxy$noRain(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (Space.isSpace((Level) (Object) this)) {
            cir.setReturnValue(0.0F);
        }
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
    private void galaxy$noThunder(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (Space.isSpace((Level) (Object) this)) {
            cir.setReturnValue(0.0F);
        }
    }
}
