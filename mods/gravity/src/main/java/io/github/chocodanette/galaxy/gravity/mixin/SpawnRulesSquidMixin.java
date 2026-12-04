package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.level.LevelAccessor;

import io.github.chocodanette.galaxy.gravity.PlanetSpawning;

/**
 * Squid and dolphins spawn in planet seas, like fish ({@link SpawnRulesWaterMixin}).
 * sea level, which means nothing on a world of planets. On a planet any water with water on
 * both sides along the planet's up and down will do.
 */
@Mixin(AgeableWaterCreature.class)
public abstract class SpawnRulesSquidMixin {
    @Inject(method = "checkSurfaceAgeableWaterCreatureSpawnRules", at = @At("HEAD"), cancellable = true)
    private static void galaxy$planetSea(EntityType<? extends AgeableWaterCreature> type, LevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        if (PlanetSpawning.worldOf(level) != null) {
            cir.setReturnValue(level.getFluidState(PlanetSpawning.below(level, pos)).is(FluidTags.WATER)
                    && level.getFluidState(PlanetSpawning.above(level, pos)).is(FluidTags.WATER));
        }
    }
}
