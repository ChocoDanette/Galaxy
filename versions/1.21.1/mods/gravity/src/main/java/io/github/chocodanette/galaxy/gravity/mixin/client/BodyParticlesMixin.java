package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TrackingEmitter;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Critical hit stars (and the other bursts that follow a mob, like the totem's) puff out
 * around the middle of the mob's hitbox. Vanilla measures that middle up world Y from the
 * feet, so on a planet's side the stars appeared a body length beside the mob. Here the burst
 * is spread over the real hitbox, which stands along the mob's up, and drifts up along it.
 */
@Mixin(TrackingEmitter.class)
public abstract class BodyParticlesMixin {
    @Shadow
    @Final
    private Entity entity;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V"))
    private void galaxy$aroundTheBody(ClientLevel level, ParticleOptions type, boolean force, double x, double y, double z,
            double xa, double ya, double za, Operation<Void> original) {
        GravityFrame frame = GravityFrames.tilted(entity);
        if (frame == null) {
            original.call(level, type, force, x, y, z, xa, ya, za);
            return;
        }
        // Vanilla's spread: a quarter of the body each way, and a small push up.
        double spreadY = ya - 0.2;
        AABB box = entity.getBoundingBox();
        Vec3 center = box.getCenter();
        Vec3 up = frame.up();
        original.call(level, type, force,
                center.x + xa / 4.0 * box.getXsize(),
                center.y + spreadY / 4.0 * box.getYsize(),
                center.z + za / 4.0 * box.getZsize(),
                xa + up.x * 0.2, spreadY + up.y * 0.2, za + up.z * 0.2);
    }
}
