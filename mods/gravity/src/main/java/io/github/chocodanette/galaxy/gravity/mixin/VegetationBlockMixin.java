package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Plants tagged {@code galaxy_gravity:faces_planet} (crops, short grass, flowers) stand on
 * the block toward the planet, so they can grow on every face of it.
 */
@Mixin(VegetationBlock.class)
public abstract class VegetationBlockMixin {
    @WrapOperation(method = "canSurvive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$soil(BlockPos self, Operation<BlockPos> original, BlockState state, LevelReader level, BlockPos pos) {
        return PlanetBlockUp.below(self, PlanetBlockUp.downFor(level, pos, state), original);
    }
}
