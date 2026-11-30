package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import io.github.chocodanette.galaxy.gravity.BlockFacings;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * A turned block forgets its turn once something that doesn't face its planet takes its place
 * (broken, eaten down to dirt, pushed away by a piston). Grass tilled into farmland keeps it.
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkFacingMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void galaxy$forgetTurn(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
        LevelChunk self = (LevelChunk) (Object) this;
        if (cir.getReturnValue() == null || !BlockFacings.hasAny(self) || state.is(PlanetBlockUp.FACES_PLANET)) {
            return;
        }
        if (BlockFacings.get(self.getLevel(), pos) != null) {
            BlockFacings.set(self.getLevel(), pos, null);
        }
    }
}
