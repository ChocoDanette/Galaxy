package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;

import io.github.chocodanette.galaxy.gravity.PlanetSpawning;

/**
 * Bats in planet caves. Vanilla keeps them under the world's surface height (world y), which
 * on planets is either everywhere or nowhere. On a planet, "under the surface" means out of
 * direct space light; the rest is vanilla's rule.
 */
@Mixin(Bat.class)
public abstract class SpawnRulesBatMixin {
    @Inject(method = "checkBatSpawnRules", at = @At("HEAD"), cancellable = true)
    private static void galaxy$planetCave(EntityType<? extends Bat> type, LevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        if (PlanetSpawning.worldOf(level) == null) {
            return;
        }
        if (level.getBrightness(LightLayer.SKY, pos) >= 15 || random.nextBoolean()
                || level.getMaxLocalRawBrightness(pos) > random.nextInt(4)
                || !level.getBlockState(PlanetSpawning.below(level, pos)).is(BlockTags.BATS_SPAWNABLE_ON)) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(Mob.checkMobSpawnRules(type, level, reason, pos, random));
    }
}
