package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/**
 * While a turned block's block entity ticks, "the block above" and "the block below" follow
 * that block's own up, whoever asks (see {@link TurnedAttach#enterBlockEntity}). That is how a
 * Farmer's Delight cooking pot on a planet's side finds the stove under it, or any modded
 * block that looks under or over itself. Outside such a tick nothing changes.
 */
@Mixin(BlockPos.class)
public abstract class BlockPosTurnMixin {
    @Inject(method = "above()Lnet/minecraft/core/BlockPos;", at = @At("HEAD"), cancellable = true)
    private void galaxy$above(CallbackInfoReturnable<BlockPos> cir) {
        galaxy$step(Direction.UP, 1, cir);
    }

    @Inject(method = "above(I)Lnet/minecraft/core/BlockPos;", at = @At("HEAD"), cancellable = true)
    private void galaxy$aboveN(int steps, CallbackInfoReturnable<BlockPos> cir) {
        galaxy$step(Direction.UP, steps, cir);
    }

    @Inject(method = "below()Lnet/minecraft/core/BlockPos;", at = @At("HEAD"), cancellable = true)
    private void galaxy$below(CallbackInfoReturnable<BlockPos> cir) {
        galaxy$step(Direction.DOWN, 1, cir);
    }

    @Inject(method = "below(I)Lnet/minecraft/core/BlockPos;", at = @At("HEAD"), cancellable = true)
    private void galaxy$belowN(int steps, CallbackInfoReturnable<BlockPos> cir) {
        galaxy$step(Direction.DOWN, steps, cir);
    }

    @org.spongepowered.asm.mixin.Unique
    private void galaxy$step(Direction upright, int steps, CallbackInfoReturnable<BlockPos> cir) {
        BlockPos turned = TurnedAttach.everywhereStep((BlockPos) (Object) this, upright, steps);
        if (turned != null) {
            cir.setReturnValue(turned);
        }
    }
}
