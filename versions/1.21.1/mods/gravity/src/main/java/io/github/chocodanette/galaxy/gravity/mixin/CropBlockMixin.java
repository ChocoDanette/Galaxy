package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Crops on a planet's side: the farmland they need is the block toward the planet, and the
 * growth bonus counts the 3x3 farmland and the neighbouring crops on that face.
 */
@Mixin(CropBlock.class)
public abstract class CropBlockMixin {
    @WrapOperation(method = "canSurvive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$soil(BlockPos self, Operation<BlockPos> original, BlockState state, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.below(self, PlanetBlockUp.downFor(level, pos, state), original);
    }

    @WrapOperation(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$below(BlockPos self, Operation<BlockPos> original, BlockState crop, BlockGetter level, BlockPos pos) {
        return PlanetBlockUp.below(self, PlanetBlockUp.downFor(level, pos, crop), original);
    }

    @WrapOperation(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$around(BlockPos self, int x, int y, int z, Operation<BlockPos> original, BlockState crop, BlockGetter level,
            BlockPos pos) {
        Direction down = PlanetBlockUp.downFor(level, pos, crop);
        return down == Direction.DOWN ? original.call(self, x, y, z) : PlanetBlockUp.offset(self, down, x, y, z);
    }

    @WrapOperation(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;north()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$north(BlockPos self, Operation<BlockPos> original, BlockState crop, BlockGetter level, BlockPos pos) {
        Direction down = PlanetBlockUp.downFor(level, pos, crop);
        return down == Direction.DOWN ? original.call(self) : self.relative(PlanetBlockUp.turn(down, Direction.NORTH));
    }

    @WrapOperation(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;south()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$south(BlockPos self, Operation<BlockPos> original, BlockState crop, BlockGetter level, BlockPos pos) {
        Direction down = PlanetBlockUp.downFor(level, pos, crop);
        return down == Direction.DOWN ? original.call(self) : self.relative(PlanetBlockUp.turn(down, Direction.SOUTH));
    }

    @WrapOperation(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;west()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$west(BlockPos self, Operation<BlockPos> original, BlockState crop, BlockGetter level, BlockPos pos) {
        Direction down = PlanetBlockUp.downFor(level, pos, crop);
        return down == Direction.DOWN ? original.call(self) : self.relative(PlanetBlockUp.turn(down, Direction.WEST));
    }

    @WrapOperation(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;east()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$east(BlockPos self, Operation<BlockPos> original, BlockState crop, BlockGetter level, BlockPos pos) {
        Direction down = PlanetBlockUp.downFor(level, pos, crop);
        return down == Direction.DOWN ? original.call(self) : self.relative(PlanetBlockUp.turn(down, Direction.EAST));
    }
}
