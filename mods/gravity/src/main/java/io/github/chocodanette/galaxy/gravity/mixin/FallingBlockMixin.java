package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * Sand and gravel on a planet only fall when there is space toward the planet, not toward
 * world down. "Toward the planet" is the block's own down, the same one water uses there
 * ({@link PlanetFluids#downAt}), and the one a falling block follows until it lands
 * (EntityMixin), so a block that lands always stays put.
 */
@Mixin(FallingBlock.class)
public abstract class FallingBlockMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$towardPlanet(BlockPos pos, Operation<BlockPos> original, BlockState state, ServerLevel level, BlockPos tickPos, RandomSource random) {
        GravityWorld world = PlanetFluids.worldOf(level);
        if (world == null) {
            return original.call(pos);
        }
        return PlanetBlockUp.below(pos, PlanetFluids.downAt(world, pos), original);
    }
}
