package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetSaplings;

/** A sapling on a planet's side grows its tree along its own up (see {@link PlanetSaplings}). */
@Mixin(SaplingBlock.class)
public abstract class SaplingGrowthMixin {
    @Inject(method = "advanceTree", at = @At("HEAD"), cancellable = true)
    private void galaxy$growTurned(ServerLevel level, BlockPos pos, BlockState state, RandomSource random, CallbackInfo ci) {
        if (state.getValue(SaplingBlock.STAGE) != 0 && PlanetSaplings.growTurned(level, pos, state, random)) {
            ci.cancel();
        }
    }
}
