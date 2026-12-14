package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.entity.animal.armadillo.Armadillo;

import io.github.chocodanette.galaxy.gravity.PlanetSpawning;

/** Armadillos find their red sand or terracotta toward the planet. */
@Mixin(Armadillo.class)
public abstract class SpawnRulesArmadilloMixin {
    @WrapOperation(method = "checkArmadilloSpawnRules", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$planetBelow(BlockPos pos, Operation<BlockPos> original, @Local(argsOnly = true) LevelAccessor level) {
        return PlanetSpawning.below(level, pos);
    }
}
