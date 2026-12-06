package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.ChorusPlantBlock;

import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/**
 * Chorus plants grow out of any side of an End planet. Chorus blocks face their planet
 * ({@code faces_planet}); while a turned chorus block's code runs (a flower growing, or the
 * world generator growing a whole plant on a planet's side, see {@link TurnedAttach#enter}),
 * every step to a neighbor (up, down, north...) follows the plant's own frame, so the plant
 * grows away from its ground and its connections are worked out the same way they are drawn.
 */
@Mixin({ChorusFlowerBlock.class, ChorusPlantBlock.class})
public abstract class ChorusTurnMixin {
    @Unique
    private static BlockPos galaxy$step(BlockPos pos, Direction direction, int steps, Operation<BlockPos> original, Object... args) {
        return TurnedAttach.runningDown() == null ? original.call(args) : TurnedAttach.relative(pos, direction, steps);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$above(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.UP, 1, original, pos);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$below(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.DOWN, 1, original, pos);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above(I)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$aboveN(BlockPos pos, int steps, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.UP, steps, original, pos, steps);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below(I)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$belowN(BlockPos pos, int steps, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.DOWN, steps, original, pos, steps);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;north()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$north(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.NORTH, 1, original, pos);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;south()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$south(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.SOUTH, 1, original, pos);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;east()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$east(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.EAST, 1, original, pos);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;west()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$west(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.WEST, 1, original, pos);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$relative(BlockPos pos, Direction direction, Operation<BlockPos> original) {
        return galaxy$step(pos, direction, 1, original, pos, direction);
    }
}
