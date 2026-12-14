package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Grass and mycelium on a planet's side: they live while their planet-facing top is
 * uncovered, and spread over the dirt around them on that face.
 */
@Mixin(SpreadingSnowyDirtBlock.class)
public abstract class SpreadingSnowyBlockMixin {
    @WrapOperation(method = "canBeGrass", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$aboveAlive(BlockPos self, Operation<BlockPos> original, BlockState state, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.above(self, PlanetBlockUp.downFor(level, pos, state), original);
    }

    @WrapOperation(method = "canBeGrass", at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/Direction;UP:Lnet/minecraft/core/Direction;"))
    private static Direction galaxy$upAlive(Operation<Direction> original, BlockState state, LevelReader level, BlockPos pos) {
        Direction down = PlanetBlockUp.downFor(level, pos, state);
        return down == Direction.DOWN ? original.call() : down.getOpposite();
    }

    @WrapOperation(method = "canPropagate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$abovePropagate(BlockPos self, Operation<BlockPos> original, BlockState state, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.above(self, PlanetBlockUp.downFor(level, pos, state), original);
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$aboveTick(BlockPos self, Operation<BlockPos> original, BlockState state, ServerLevel level, BlockPos pos,
            RandomSource random) {
        return PlanetBlockUp.above(self, PlanetBlockUp.downFor(level, self, state), original);
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$spread(BlockPos self, int x, int y, int z, Operation<BlockPos> original, BlockState state, ServerLevel level,
            BlockPos pos, RandomSource random) {
        Direction down = PlanetBlockUp.downFor(level, pos, state);
        return down == Direction.DOWN ? original.call(self, x, y, z) : PlanetBlockUp.offset(self, down, x, y, z);
    }
}
