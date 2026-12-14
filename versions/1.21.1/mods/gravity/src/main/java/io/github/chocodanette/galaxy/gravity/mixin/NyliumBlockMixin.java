package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.NyliumBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Crimson and warped nylium on a planet's side: it stays nylium while its planet-facing top is
 * uncovered, instead of turning back into netherrack because of the block beside it.
 */
@Mixin(NyliumBlock.class)
public abstract class NyliumBlockMixin {
    @WrapOperation(method = "canBeNylium", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$above(BlockPos self, Operation<BlockPos> original, BlockState state, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.above(self, PlanetBlockUp.downFor(level, pos, state), original);
    }

    @WrapOperation(method = "canBeNylium", at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/Direction;UP:Lnet/minecraft/core/Direction;"))
    private static Direction galaxy$up(Operation<Direction> original, BlockState state, LevelReader level, BlockPos pos) {
        Direction down = PlanetBlockUp.downFor(level, pos, state);
        return down == Direction.DOWN ? original.call() : down.getOpposite();
    }
}
