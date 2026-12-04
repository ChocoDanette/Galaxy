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

    /**
     * The dust that trickles from sand and gravel with open space under them: "under" is the
     * block's own down, so a planet's underside doesn't drizzle dust everywhere, and the dust
     * comes out of the side facing the open space.
     */
    @org.spongepowered.asm.mixin.injection.Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
    private void galaxy$dustTowardPlanet(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
            RandomSource random, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        GravityWorld world = PlanetFluids.worldOf(level);
        if (world == null) {
            return;
        }
        net.minecraft.core.Direction down = PlanetFluids.downAt(world, pos);
        if (down == net.minecraft.core.Direction.DOWN) {
            return;
        }
        ci.cancel();
        if (random.nextInt(16) != 0 || !FallingBlock.isFree(level.getBlockState(pos.relative(down)))) {
            return;
        }
        // A random spot on the block's face toward its down, just outside it (vanilla: 0.05 below).
        float[] spot = PlanetFluids.turn(down, (float) random.nextDouble() - 0.5F, -0.55F, (float) random.nextDouble() - 0.5F);
        level.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.FALLING_DUST, state),
                pos.getX() + 0.5 + spot[0], pos.getY() + 0.5 + spot[1], pos.getZ() + 0.5 + spot[2], 0.0, 0.0, 0.0);
    }
}
