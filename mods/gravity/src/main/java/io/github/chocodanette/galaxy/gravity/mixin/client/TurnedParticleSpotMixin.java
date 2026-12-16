package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.particles.ParticleOptions;

import io.github.chocodanette.galaxy.gravity.client.TurnedAnimate;

/** Particles made by a turned block's {@code animateTick} are placed turned (see {@link TurnedAnimate}). */
@Mixin(LevelRenderer.class)
public abstract class TurnedParticleSpotMixin {
    @WrapMethod(method = "addParticleInternal(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDDDD)Lnet/minecraft/client/particle/Particle;")
    private Particle galaxy$turnedParticleSpot(ParticleOptions particle, boolean force, boolean decreased,
            double x, double y, double z, double xd, double yd, double zd, Operation<Particle> original) {
        double[] spot = TurnedAnimate.spot(x, y, z);
        if (spot != null) {
            x = spot[0];
            y = spot[1];
            z = spot[2];
        }
        return original.call(particle, force, decreased, x, y, z, xd, yd, zd);
    }
}
