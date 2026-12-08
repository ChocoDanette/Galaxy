package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlantNudges;

/** A turned plant's random nudge is picked in its own upright frame (see {@link PlantNudges}). */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class PlantNudgeMixin {
    @Shadow
    protected abstract BlockState asState();

    @Shadow
    public abstract boolean hasOffsetFunction();

    @ModifyVariable(method = "getOffset", at = @At("HEAD"), argsOnly = true)
    private BlockPos galaxy$uprightNudge(BlockPos pos) {
        return hasOffsetFunction() ? PlantNudges.key(asState(), pos) : pos;
    }
}
