package io.github.chocodanette.galaxy.worldgen.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import io.github.chocodanette.galaxy.worldgen.WorldSeed;

/**
 * Minecraft 1.21.1: a RandomState doesn't tell its world seed (26.x has RandomState.seed()).
 * Keep it, since every galaxy is laid out from the seed (see {@link WorldSeed}).
 */
@Mixin(RandomState.class)
public abstract class RandomStateSeedMixin implements WorldSeed.Holder {
    @Unique
    private long galaxy$seed;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void galaxy$keepSeed(NoiseGeneratorSettings settings, HolderGetter<NormalNoise.NoiseParameters> noises, long seed,
            CallbackInfo ci) {
        galaxy$seed = seed;
    }

    @Override
    public long galaxy$seed() {
        return galaxy$seed;
    }
}
