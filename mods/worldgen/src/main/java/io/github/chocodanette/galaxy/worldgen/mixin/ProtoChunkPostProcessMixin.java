package io.github.chocodanette.galaxy.worldgen.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ProtoChunk;

import io.github.chocodanette.galaxy.worldgen.TurnedGenLevel;

/**
 * A few vanilla features mark the blocks they place for a later shape update with
 * {@code level.getChunk(pos).markPosForPostProcessing(pos)}. On a planet's side the level is a
 * turned view, so that position is a turned one: it's turned back into the real world here.
 */
@Mixin(ProtoChunk.class)
public abstract class ProtoChunkPostProcessMixin {
    //? if >=26.2 {
    @Inject(method = "markPosForPostProcessing", at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "markPosForPostprocessing", at = @At("HEAD"), cancellable = true)
    *///?}
    private void galaxy$turnPostProcess(BlockPos pos, CallbackInfo ci) {
        if (TurnedGenLevel.markTurnedPostProcess(pos)) {
            ci.cancel();
        }
    }
}
