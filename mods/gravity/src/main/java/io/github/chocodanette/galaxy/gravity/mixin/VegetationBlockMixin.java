package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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
    @Redirect(method = "canSurvive", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$soil(BlockPos self, BlockState state, LevelReader level, BlockPos pos) {
        return self.relative(PlanetBlockUp.downFor(level, pos, state));
    }
}
