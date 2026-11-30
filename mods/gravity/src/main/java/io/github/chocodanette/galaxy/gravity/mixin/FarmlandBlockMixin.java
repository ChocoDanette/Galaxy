package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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

    @Redirect(method = "canSurvive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$aboveSurvive(BlockPos self, BlockState state, LevelReader level, BlockPos pos) {
        return self.relative(PlanetBlockUp.downFor(level, pos, state).getOpposite());
    }

    @Redirect(method = "shouldMaintainFarmland", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$aboveCrop(BlockPos self, BlockGetter level, BlockPos pos) {
        return self.relative(galaxy$down(level, pos).getOpposite());
    }

    @Redirect(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$aboveRain(BlockPos self, BlockState state, ServerLevel level, BlockPos pos,
            RandomSource random) {
        return self.relative(PlanetBlockUp.downFor(level, pos, state).getOpposite());
    }

    @Redirect(method = "isNearWater", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$waterArea(BlockPos self, int x, int y, int z, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.offset(self, galaxy$down(level, pos), x, y, z);
    }

    @Redirect(method = "updateShape", at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/Direction;UP:Lnet/minecraft/core/Direction;"))
    private Direction galaxy$up(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return PlanetBlockUp.downFor(level, pos, state).getOpposite();
    }
}
