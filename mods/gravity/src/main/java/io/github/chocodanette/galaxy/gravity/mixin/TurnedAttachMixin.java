package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/**
 * A turned torch, ladder, lantern, button or lever ({@link TurnedAttach}) holds on to the block
 * it is turned toward, and pops off when that block goes, like upright ones do.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class TurnedAttachMixin {
    @Shadow
    protected abstract BlockState asState();

    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedSurvive(LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        Boolean turned = TurnedAttach.canSurvive(asState(), level, pos);
        if (turned != null) {
            cir.setReturnValue(turned);
        }
    }

    /** Vanilla compares the changed neighbor's side with the block's own sides: use the block's upright frame. */
    @ModifyVariable(method = "updateShape", at = @At("HEAD"), argsOnly = true)
    private Direction galaxy$turnedNeighbor(Direction directionToNeighbour, LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos) {
        BlockState state = asState();
        if (!state.is(PlanetBlockUp.TURNS_ON_PLANETS)) {
            return directionToNeighbour;
        }
        Direction down = PlanetBlockUp.downFor(level, pos, state);
        return down == Direction.DOWN ? directionToNeighbour : PlanetBlockUp.unturn(down, directionToNeighbour);
    }
}
