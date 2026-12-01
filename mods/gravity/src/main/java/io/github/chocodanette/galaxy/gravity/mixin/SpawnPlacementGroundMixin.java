package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;

import io.github.chocodanette.galaxy.gravity.PlanetSpawning;

/**
 * Vanilla's "on the ground" spawn check (used by nearly every land mob): solid ground under
 * the spot, room at the spot and above it. On a planet "under" and "above" follow the planet.
 */
@Mixin(targets = "net.minecraft.world.entity.SpawnPlacementTypes$1")
public abstract class SpawnPlacementGroundMixin {
    @WrapOperation(method = "isSpawnPositionOk", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$planetBelow(BlockPos pos, Operation<BlockPos> original, @Local(argsOnly = true) LevelReader level) {
        return PlanetSpawning.below(level, pos);
    }

    @WrapOperation(method = "isSpawnPositionOk", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$planetAbove(BlockPos pos, Operation<BlockPos> original, @Local(argsOnly = true) LevelReader level) {
        return PlanetSpawning.above(level, pos);
    }
}
