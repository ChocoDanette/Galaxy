package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;
import io.github.chocodanette.galaxy.gravity.Launch;

/**
 * Air and ground movement, friction and jumping in the entity's own frame. Vanilla applies
 * friction to world X and Z and gravity to world Y, which only works when "down" is world down.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    private Vec3 handleRelativeFrictionAndCalculateMovement(Vec3 input, float friction) {
        throw new AssertionError();
    }

    //? if >=26.2 {
    @Shadow
    private static float computeModifiedFriction(float friction, float modifier) {
        throw new AssertionError();
    }
    //?}

    @Shadow
    public abstract double getAttributeValue(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute);

    @Shadow
    public abstract boolean shouldDiscardFriction();

    @Shadow
    protected abstract double getEffectiveGravity();

    @Shadow
    protected abstract float getJumpPower();

    @Unique
    private LivingEntity galaxy$self() {
        return (LivingEntity) (Object) this;
    }

    @Inject(method = "travelInAir", at = @At("HEAD"), cancellable = true)
    private void galaxy$travelInAir(Vec3 input, CallbackInfo ci) {
        LivingEntity self = galaxy$self();
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            GravityFrame any = GravityFrames.of(self);
            if (any == null || !any.isLaunched()) {
                return;
            }
            // Upright but flying after a charged jump: still use the low drag below.
            frame = any;
        }
        ci.cancel();

        // The block under the feet, along the local "down".
        BlockPos below = BlockPos.containing(self.position().subtract(frame.up().scale(0.5)));
        float blockFriction = self.onGround()
                ? self.level().getBlockState(below).getFriction(self.level(), below, self)
                : 1.0F;
        //? if >=26.2 {
        if (self.onGround()) {
            blockFriction = computeModifiedFriction(blockFriction, (float) getAttributeValue(Attributes.FRICTION_MODIFIER));
        }
        //?}

        // World-space movement after walking input and collisions. Planet gravity is added
        // separately by GravityApplier; vanilla gravity only applies when no planet cancels it.
        Vec3 movement = handleRelativeFrictionAndCalculateMovement(input, blockFriction)
                .subtract(0, getEffectiveGravity(), 0);
        if (shouldDiscardFriction()) {
            self.setDeltaMovement(movement);
            return;
        }

        //? if <26.2 {
        /*// Minecraft 26.1 has no friction or air drag attributes: use its fixed values.
        float friction = blockFriction * 0.91F;
        float verticalFriction = self instanceof net.minecraft.world.entity.animal.FlyingAnimal ? friction : 0.98F;
        *///?} else {
        float airDragModifier = (float) getAttributeValue(Attributes.AIR_DRAG_MODIFIER);
        float airDrag = computeModifiedFriction(0.91F, airDragModifier);
        float friction = blockFriction * airDrag;
        float verticalFriction = computeModifiedFriction(0.98F, airDragModifier);
        //?}
        if (frame.isLaunched()) {
            // After a charged jump the air barely slows you, so you can coast between planets.
            self.setDeltaMovement(movement.scale(Launch.DRAG));
            return;
        }
        Vec3 local = frame.toLocal(movement);
        self.setDeltaMovement(frame.toWorld(new Vec3(local.x * friction, local.y * verticalFriction, local.z * friction)));
    }

    /**
     * After crouching on a planet, a jump becomes a hop or a launch toward where you look
     * (see {@link Launch}). Returns true when it did.
     */
    @Unique
    private static boolean galaxy$chargedJump(LivingEntity self) {
        GravityFrame frame = GravityFrames.of(self);
        if (frame == null || frame.isFree()) {
            return false;
        }
        Launch.Kind kind = Launch.kindFor(frame.chargeTicks());
        if (kind == Launch.Kind.NONE) {
            return false;
        }
        Vec3 direction = Launch.direction(self.getViewVector(1.0F), frame.up());
        self.setDeltaMovement(direction.scale(Launch.speedFor(kind)));
        frame.setLaunched(true);
        frame.updateCharge(false);
        self.needsSync = true;
        if (self.level().isClientSide()) {
            self.playSound(kind == Launch.Kind.LAUNCH
                    ? net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_LAUNCH
                    : net.minecraft.sounds.SoundEvents.BREEZE_JUMP, 1.0F, 1.0F);
        }
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(self);
        return true;
    }

    /**
     * Vanilla step-up lifts you along world "up". On the top of a planet it is allowed one full
     * block (for players only with Auto-Jump on, see {@link GravityFrames#BIG_STEP}). When the hitbox lies on its side, vanilla stepping is off and EntityMixin steps
     * along the box's own axis instead.
     */
    @Inject(method = "maxUpStep", at = @At("RETURN"), cancellable = true)
    private void galaxy$planetStep(CallbackInfoReturnable<Float> cir) {
        GravityFrame frame = GravityFrames.tilted(galaxy$self());
        if (frame != null) {
            boolean bigStep = GravityFrames.BIG_STEP.test(galaxy$self());
            cir.setReturnValue(GravityFrames.boxAxis(frame) == Direction.UP
                    ? (bigStep ? Math.max(cir.getReturnValueF(), 1.0F) : cir.getReturnValueF())
                    : 0.0F);
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void galaxy$jump(CallbackInfo ci) {
        LivingEntity self = galaxy$self();
        if (galaxy$chargedJump(self)) {
            ci.cancel();
            return;
        }
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            return;
        }
        ci.cancel();
        float jumpPower = getJumpPower();
        if (jumpPower <= 1.0E-5F) {
            return;
        }
        Vec3 local = frame.toLocal(self.getDeltaMovement());
        local = new Vec3(local.x, Math.max(jumpPower, local.y), local.z);
        if (self.isSprinting()) {
            float angle = self.getYRot() * Mth.DEG_TO_RAD;
            local = local.add(-Mth.sin(angle) * 0.2, 0.0, Mth.cos(angle) * 0.2);
        }
        self.setDeltaMovement(frame.toWorld(local));
        self.needsSync = true;
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(self);
    }
}
