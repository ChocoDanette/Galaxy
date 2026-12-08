package io.github.chocodanette.galaxy.gravity.mixin.compat.sodium;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * Sodium's own hidden-face check compares a block's side with its neighbor's. Next to a turned
 * block those sides aren't where Sodium thinks, which left holes or hidden faces; use the same
 * rule as with vanilla rendering ({@link TurnedBlockModels#turnedSideVisible}).
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap = false)
public abstract class SodiumBlockCullingMixin {
    @Shadow
    protected BlockAndTintGetter level;

    @Shadow
    protected BlockState state;

    @Shadow
    protected BlockPos pos;

    @Inject(method = "shouldDrawSide", require = 0, at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedCulling(Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (level == null || state == null || pos == null) {
            return;
        }
        BlockState neighbor = level.getBlockState(pos.relative(direction));
        Boolean visible = TurnedBlockModels.turnedSideVisible(pos, state, neighbor, direction);
        if (visible != null) {
            cir.setReturnValue(visible);
        }
    }
}
