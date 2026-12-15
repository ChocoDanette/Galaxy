package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Pushes that vanilla aims at world up, turned to the planet's up for a tilted entity.
 *
 * Knockback from a hit lifts you a little (world up) and shoves you away from the attacker
 * along the world's flat ground. On a planet's side or bottom that "flat ground" points away
 * from the planet, so a hit threw you off into space. Here the lift is along your own up and
 * the shove stays along the ground you stand on.
 */
@Mixin(LivingEntity.class)
public abstract class PlanetPushMixin {
    /** Vanilla's lift from a hit while standing. */
    @Unique
    private static final double GALAXY$KNOCK_LIFT = 0.4;
    /** Vanilla's push up out of water when swimming into a ledge. */
    @Unique
    private static final double GALAXY$CLIMB_OUT = 0.3;

    //? if >=26.2 {
    @Inject(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"),
            cancellable = true)
    private void galaxy$knockbackOnPlanet(double power, double xd, double zd, DamageSource source, float damage,
            boolean comesFromEffect, CallbackInfo ci) {
    //?} else {
    /*// Minecraft 26.1's knockback(DDD) is not told the damage source: the blind push from
    // burning, cactus and the like is caught where hurtServer calls it instead.
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
    private void galaxy$noBlindPushOnPlanet(LivingEntity self, double power, double xd, double zd,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) DamageSource source) {
        if (GravityFrames.tilted(self) != null && source.getEntity() == null && source.getDirectEntity() == null
                && source.getSourcePosition() == null) {
            if (self instanceof net.minecraft.server.level.ServerPlayer player) {
                player.setDeltaMovement(player.getKnownMovement());
            }
            return;
        }
        original.call(self, power, xd, zd);
    }

    @Inject(method = "knockback(DDD)V", at = @At("HEAD"), cancellable = true)
    private void galaxy$knockbackOnPlanet(double power, double xd, double zd, CallbackInfo ci) {
        DamageSource source = null;
    *///?}
        LivingEntity self = (LivingEntity) (Object) this;
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            return;
        }
        ci.cancel();
        if (source != null && source.getEntity() == null && source.getDirectEntity() == null
                && source.getSourcePosition() == null) {
            // Burning, lava, cactus, falling and the like have nothing to push you away from:
            // vanilla shoves you a random way, which on a planet sent you flying off it with
            // every tick of fire damage. Here they only hurt. The server also sends a hurt
            // player its own idea of their motion, which isn't kept up to date for players on a
            // planet, so make it the motion their game last reported.
            if (self instanceof net.minecraft.server.level.ServerPlayer player) {
                player.setDeltaMovement(player.getKnownMovement());
            }
            return;
        }
        LivingKnockBackEvent event = CommonHooks.onLivingKnockBack(self, (float) power, xd, zd);
        if (event.isCanceled()) {
            return;
        }
        power = event.getStrength() * (1.0 - self.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (power <= 0.0) {
            return;
        }
        self.needsSync = true;
        Vec3 up = frame.up();
        // The attacker's direction, laid flat on the ground you stand on.
        Vec3 away = new Vec3(event.getRatioX(), 0.0, event.getRatioZ());
        away = away.subtract(up.scale(away.dot(up)));
        if (away.lengthSqr() < 1.0E-5) {
            Vec3 side = Math.abs(up.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            away = side.cross(up).scale(self.getRandom().nextDouble() - 0.5);
            if (away.lengthSqr() < 1.0E-8) {
                away = side.cross(up);
            }
        }
        away = away.normalize().scale(power);
        Vec3 motion = self.getDeltaMovement();
        double lift = motion.dot(up);
        Vec3 flat = motion.subtract(up.scale(lift));
        double newLift = self.onGround() ? Math.min(GALAXY$KNOCK_LIFT, lift / 2.0 + power) : lift;
        self.setDeltaMovement(flat.scale(0.5).subtract(away).add(up.scale(newLift)));
    }

    /** Swimming into a ledge lifts you out of the water along your up, not world up. */
    @Inject(method = "jumpOutOfFluid", at = @At("HEAD"), cancellable = true)
    private void galaxy$climbOutOnPlanet(double oldY, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            return;
        }
        ci.cancel();
        if (!self.horizontalCollision) {
            return;
        }
        Vec3 up = frame.up();
        Vec3 motion = self.getDeltaMovement();
        // Room for the lift: the box moved along its current motion plus a step up.
        Vec3 probe = motion.subtract(up.scale(motion.dot(up))).add(up.scale(0.6));
        if (self.level().noCollision(self, self.getBoundingBox().move(probe))) {
            self.setDeltaMovement(motion.subtract(up.scale(motion.dot(up))).add(up.scale(GALAXY$CLIMB_OUT)));
        }
    }
}
