package io.github.chocodanette.galaxy.gravity.mixin.client;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * The cracks drawn on a block you are breaking. Vanilla draws them on the block's own model,
 * asked for at position zero (no level), so a block facing its planet got upright cracks: a
 * stair on a planet's side showed stair-shaped cracks pointing the wrong way. Here the model
 * is turned like the block itself, from the block's real position.
 */
@Mixin(LevelRenderer.class)
public abstract class BreakingOverlayMixin {
    @WrapOperation(method = "submitBlockDestroyAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;collectParts(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;Ljava/util/List;)V"))
    private void galaxy$turnedCracks(BlockStateModel model, BlockAndTintGetter level, BlockPos zero, BlockState state,
            RandomSource random, List<BlockStateModelPart> parts, Operation<Void> original,
            @Local(ordinal = 0) BlockPos pos) {
        original.call(model, level, zero, state, random, parts);
        Direction down = TurnedBlockModels.downFor(pos, state);
        if (down != Direction.DOWN && !parts.isEmpty()) {
            TurnedBlockModels.turnAll(parts, down);
        }
    }

    /** A cracked plant is nudged like the plant (see ModelBlockRendererMixin). */
    @WrapOperation(method = "submitBlockDestroyAnimation", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getOffset(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 galaxy$turnedCrackNudge(BlockState state, BlockPos pos, Operation<Vec3> original) {
        return TurnedBlockModels.turnOffset(state, pos, original.call(state, pos));
    }
}
