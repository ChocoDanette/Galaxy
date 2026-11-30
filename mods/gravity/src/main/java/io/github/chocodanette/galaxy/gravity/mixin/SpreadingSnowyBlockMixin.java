package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Grass and mycelium on a planet's side: they live while their planet-facing top is
 * uncovered, and spread over the dirt around them on that face.
 */
@Mixin(SpreadingSnowyBlock.class)
public abstract class SpreadingSnowyBlockMixin {
    @Redirect(method = "canStayAlive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$aboveAlive(BlockPos self, BlockState state, LevelReader level, BlockPos pos) {
        return self.relative(PlanetBlockUp.downFor(level, pos, state).getOpposite());
    }

    @Redirect(method = "canStayAlive", at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/Direction;UP:Lnet/minecraft/core/Direction;"))
    private static Direction galaxy$upAlive(BlockState state, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.downFor(level, pos, state).getOpposite();
    }

    @Redirect(method = "canPropagate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$abovePropagate(BlockPos self, BlockState state, LevelReader level, BlockPos pos) {
        return self.relative(PlanetBlockUp.downFor(level, pos, state).getOpposite());
    }

    @Redirect(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$aboveTick(BlockPos self, BlockState state, ServerLevel level, BlockPos pos,
            RandomSource random) {
        return self.relative(PlanetBlockUp.downFor(level, self, state).getOpposite());
    }

    @Redirect(method = "randomTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$spread(BlockPos self, int x, int y, int z, BlockState state, ServerLevel level,
            BlockPos pos, RandomSource random) {
        return PlanetBlockUp.offset(self, PlanetBlockUp.downFor(level, pos, state), x, y, z);
    }
}
