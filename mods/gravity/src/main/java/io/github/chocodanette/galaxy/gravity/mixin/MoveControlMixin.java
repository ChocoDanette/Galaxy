package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * A mob walking to a spot turns and jumps in its own frame. Vanilla works out the turn from
 * world X and Z and the jump from world Y, which on a planet's side points the wrong way.
 */
@Mixin(MoveControl.class)
public abstract class MoveControlMixin {
    /** Height a tilted mob climbs without jumping (see LivingEntityMixin and EntityMixin). */
    private static final double GALAXY$STEP = 1.0;

    @Shadow
    @Final
    protected Mob mob;
    @Shadow
    protected double wantedX;
    @Shadow
    protected double wantedY;
    @Shadow
    protected double wantedZ;
    @Shadow
    protected double speedModifier;
    @Shadow
    protected MoveControl.Operation operation;

    @Shadow
    protected abstract float rotlerp(float a, float b, float max);

    @Shadow
    protected float strafeForwards;
    @Shadow
    protected float strafeRight;

    /**
     * Strafing (skeletons circling while they shoot) checks the ground in the mob's own frame.
     * Vanilla tests the spot beside it along world X and Z at its world height; on a planet's
     * side or underground that spot is rock or air, so the mob gave up strafing and only ran
     * straight ahead.
     */
    private void galaxy$strafe(GravityFrame frame) {
        float speed = (float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
        float forward = strafeForwards;
        float right = strafeRight;
        float dist = Math.max(1.0F, Mth.sqrt(forward * forward + right * right));
        float scale = speed / dist;
        float sin = Mth.sin(mob.getYRot() * Mth.DEG_TO_RAD);
        float cos = Mth.cos(mob.getYRot() * Mth.DEG_TO_RAD);
        double lx = forward * scale * cos - right * scale * sin;
        double lz = right * scale * cos + forward * scale * sin;
        Vec3 up = Vec3.atLowerCornerOf(GravityFrames.boxAxis(frame).getNormal());
        Vec3 spot = mob.position().add(up.scale(0.5)).add(frame.toWorld(new Vec3(lx, 0.0, lz)));
        net.minecraft.core.BlockPos cell = net.minecraft.core.BlockPos.containing(spot);
        net.minecraft.core.BlockPos ground = cell.relative(GravityFrames.boxAxis(frame).getOpposite());
        var level = mob.level();
        boolean walkable = level.getBlockState(cell).getCollisionShape(level, cell).isEmpty()
                && !level.getBlockState(ground).getCollisionShape(level, ground).isEmpty();
        if (!walkable) {
            strafeForwards = 1.0F;
            strafeRight = 0.0F;
        }
        mob.setSpeed(speed);
        mob.setZza(strafeForwards);
        mob.setXxa(strafeRight);
        operation = MoveControl.Operation.WAIT;
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void galaxy$tick(CallbackInfo ci) {
        if (operation != MoveControl.Operation.MOVE_TO && operation != MoveControl.Operation.STRAFE) {
            return;
        }
        GravityFrame frame = GravityFrames.tilted(mob);
        if (frame == null) {
            return;
        }
        if (operation == MoveControl.Operation.STRAFE) {
            ci.cancel();
            galaxy$strafe(frame);
            return;
        }
        ci.cancel();
        operation = MoveControl.Operation.WAIT;
        Vec3 local = frame.toLocal(new Vec3(wantedX - mob.getX(), wantedY - mob.getY(), wantedZ - mob.getZ()));
        if (local.lengthSqr() < 2.5000003E-7F) {
            mob.setZza(0.0F);
            return;
        }
        double flatSqr = local.x * local.x + local.z * local.z;
        if (flatSqr > 1.0E-6) {
            float yaw = (float) (Mth.atan2(local.z, local.x) * Mth.RAD_TO_DEG) - 90.0F;
            mob.setYRot(rotlerp(mob.getYRot(), yaw, 90.0F));
        }
        mob.setSpeed((float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        if (local.y > GALAXY$STEP && flatSqr < Math.max(1.0F, mob.getBbWidth())) {
            mob.getJumpControl().jump();
            operation = MoveControl.Operation.JUMPING;
        }
    }
}
