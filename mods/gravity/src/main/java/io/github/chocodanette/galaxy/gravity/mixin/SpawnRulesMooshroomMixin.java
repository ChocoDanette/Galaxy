package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.entity.animal.cow.MushroomCow;

import io.github.chocodanette.galaxy.gravity.PlanetSpawning;

/** Mooshrooms find their mycelium toward the planet. */
@Mixin(MushroomCow.class)
public abstract class SpawnRulesMooshroomMixin {
    @WrapOperation(method = "checkMushroomSpawnRules", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$planetBelow(BlockPos pos, Operation<BlockPos> original, @Local(argsOnly = true) LevelAccessor level) {
        return PlanetSpawning.below(level, pos);
    }
}
