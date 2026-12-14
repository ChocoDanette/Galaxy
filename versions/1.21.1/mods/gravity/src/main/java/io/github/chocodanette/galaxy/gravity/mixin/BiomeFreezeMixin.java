package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;

import io.github.chocodanette.galaxy.gravity.Space;

/**
 * Water never turns to ice by itself in space. Vanilla cools the air the higher you go above
 * sea level, and the galaxy is so tall that open water up there slowly froze over.
 */
@Mixin(Biome.class)
public abstract class BiomeFreezeMixin {
    @Inject(method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void galaxy$noIceInSpace(LevelReader level, BlockPos pos, boolean checkNeighbors,
            CallbackInfoReturnable<Boolean> cir) {
        if (level instanceof Level real && Space.isSpace(real)) {
            cir.setReturnValue(false);
        }
    }
}
