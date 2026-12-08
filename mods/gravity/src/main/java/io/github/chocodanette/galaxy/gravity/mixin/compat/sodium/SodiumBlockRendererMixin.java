package io.github.chocodanette.galaxy.gravity.mixin.compat.sodium;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/** With Sodium, a turned plant's random nudge (flowers, grass) is turned with it, as without. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
public abstract class SodiumBlockRendererMixin {
    @WrapOperation(method = "renderModel", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getOffset(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 galaxy$turnedOffset(BlockState state, BlockPos pos, Operation<Vec3> original) {
        return TurnedBlockModels.turnOffset(state, pos, original.call(state, pos));
    }
}
