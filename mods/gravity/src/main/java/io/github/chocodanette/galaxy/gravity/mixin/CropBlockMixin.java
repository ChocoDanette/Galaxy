package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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
    @Redirect(method = "canSurvive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$soil(BlockPos self, BlockState state, LevelReader level, BlockPos pos) {
        return self.relative(PlanetBlockUp.downFor(level, pos, state));
    }

    @Redirect(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$below(BlockPos self, BlockState crop, BlockGetter level, BlockPos pos) {
        return self.relative(PlanetBlockUp.downFor(level, pos, crop));
    }

    @Redirect(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$around(BlockPos self, int x, int y, int z, BlockState crop, BlockGetter level,
            BlockPos pos) {
        return PlanetBlockUp.offset(self, PlanetBlockUp.downFor(level, pos, crop), x, y, z);
    }

    @Redirect(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;north()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$north(BlockPos self, BlockState crop, BlockGetter level, BlockPos pos) {
        return self.relative(PlanetBlockUp.turn(PlanetBlockUp.downFor(level, pos, crop), Direction.NORTH));
    }

    @Redirect(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;south()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$south(BlockPos self, BlockState crop, BlockGetter level, BlockPos pos) {
        return self.relative(PlanetBlockUp.turn(PlanetBlockUp.downFor(level, pos, crop), Direction.SOUTH));
    }

    @Redirect(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;west()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$west(BlockPos self, BlockState crop, BlockGetter level, BlockPos pos) {
        return self.relative(PlanetBlockUp.turn(PlanetBlockUp.downFor(level, pos, crop), Direction.WEST));
    }

    @Redirect(method = "getGrowthSpeed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;east()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$east(BlockPos self, BlockState crop, BlockGetter level, BlockPos pos) {
        return self.relative(PlanetBlockUp.turn(PlanetBlockUp.downFor(level, pos, crop), Direction.EAST));
    }
}
