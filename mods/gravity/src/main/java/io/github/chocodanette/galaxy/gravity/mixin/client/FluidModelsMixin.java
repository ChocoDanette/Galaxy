package io.github.chocodanette.galaxy.gravity.mixin.client;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.world.level.material.Fluid;

import io.github.chocodanette.galaxy.gravity.client.TurnedFluidRenderer;

/** Every liquid model, vanilla and modded, gets the turned renderer ({@link TurnedFluidRenderer}). */
@Mixin(FluidStateModelSet.class)
public abstract class FluidModelsMixin {
    @ModifyReturnValue(method = "bake", at = @At("RETURN"))
    private static Map<Fluid, FluidModel> galaxy$turnedLiquids(Map<Fluid, FluidModel> models) {
        return TurnedFluidRenderer.wrapAll(models);
    }
}
