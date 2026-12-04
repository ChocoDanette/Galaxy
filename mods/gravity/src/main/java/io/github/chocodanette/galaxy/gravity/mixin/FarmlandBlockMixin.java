package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Farmland on a planet's side, measured from its own tilled side: it dries out when something
 * solid covers that side, and water within 4 blocks along the face keeps it wet.
 */
@Mixin(FarmlandBlock.class)
public abstract class FarmlandBlockMixin {
    private static Direction galaxy$down(BlockGetter level, BlockPos pos) {
        return PlanetBlockUp.downFor(level, pos, level.getBlockState(pos));
    }

    @WrapOperation(method = "canSurvive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$aboveSurvive(BlockPos self, Operation<BlockPos> original, BlockState state, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.above(self, PlanetBlockUp.downFor(level, pos, state), original);
    }

    @WrapOperation(method = "shouldMaintainFarmland", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$aboveCrop(BlockPos self, Operation<BlockPos> original, BlockGetter level, BlockPos pos) {
        return PlanetBlockUp.above(self, galaxy$down(level, pos), original);
    }

    @WrapOperation(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$aboveRain(BlockPos self, Operation<BlockPos> original, BlockState state, ServerLevel level, BlockPos pos,
            RandomSource random) {
        return PlanetBlockUp.above(self, PlanetBlockUp.downFor(level, pos, state), original);
    }

    @WrapOperation(method = "isNearWater", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$waterArea(BlockPos self, int x, int y, int z, Operation<BlockPos> original, LevelReader level, BlockPos pos) {
        Direction down = galaxy$down(level, pos);
        return down == Direction.DOWN ? original.call(self, x, y, z) : PlanetBlockUp.offset(self, down, x, y, z);
    }

    @WrapOperation(method = "updateShape", at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/Direction;UP:Lnet/minecraft/core/Direction;"))
    private Direction galaxy$up(Operation<Direction> original, BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        Direction down = PlanetBlockUp.downFor(level, pos, state);
        return down == Direction.DOWN ? original.call() : down.getOpposite();
    }
}
