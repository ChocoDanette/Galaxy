package io.github.chocodanette.galaxy.gravity.mixin.client;

import java.util.Map;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.neoforged.neoforge.client.extensions.common.ClientExtensionsManager;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidType;

import io.github.chocodanette.galaxy.gravity.client.TurnedFluidExtensions;

/** Every liquid, vanilla and modded, gets the turned drawing hook ({@link TurnedFluidExtensions}). */
@Mixin(value = ClientExtensionsManager.class, remap = false)
public abstract class FluidExtensionsMixin {
    @Shadow
    @Final
    static Map<FluidType, IClientFluidTypeExtensions> FLUID_TYPE_EXTENSIONS;

    @Inject(method = "init", at = @At("TAIL"))
    private static void galaxy$turnedLiquids(CallbackInfo ci) {
        FLUID_TYPE_EXTENSIONS.replaceAll((type, extensions) -> TurnedFluidExtensions.wrap(extensions));
    }
}
