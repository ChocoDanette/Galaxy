package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.entity.animal.Animal;

import io.github.chocodanette.galaxy.gravity.PlanetSpawning;

/** Farm animals spawn on grass on every side of a planet, not only where grass is under them in world y. */
@Mixin(Animal.class)
public abstract class SpawnRulesAnimalMixin {
    @WrapOperation(method = "checkAnimalSpawnRules", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$planetBelow(BlockPos pos, Operation<BlockPos> original, @Local(argsOnly = true) LevelAccessor level) {
        return PlanetSpawning.below(level, pos);
    }
}
