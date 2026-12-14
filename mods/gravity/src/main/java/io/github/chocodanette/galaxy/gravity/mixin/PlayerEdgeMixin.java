package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Crouching keeps you from walking off an edge. Vanilla checks for ground under you along
 * world down, so on a planet's side it saw "an edge" everywhere and stopped any move across
 * the side: also the charged jump, which you start while still crouching, so the launch
 * never left the ground there. Here the check is made along your own down, and a charged
 * jump is never held back.
 */
@Mixin(Player.class)
public abstract class PlayerEdgeMixin {
    /** How far down counts as "still ground" (vanilla uses the step height, 0.6). */
    @Unique
    private static final double GALAXY$DROP = 0.6;
    /** Vanilla steps back by this much at a time. */
    @Unique
    private static final double GALAXY$STEP = 0.05;

    @Inject(method = "maybeBackOffFromEdge", at = @At("HEAD"), cancellable = true)
    private void galaxy$edgeAlongDown(Vec3 delta, MoverType moverType, CallbackInfoReturnable<Vec3> cir) {
        Player self = (Player) (Object) this;
        GravityFrame any = GravityFrames.of(self);
        if (any != null && any.isLaunched()) {
            cir.setReturnValue(delta);
            return;
        }
        GravityFrame frame = GravityFrames.tilted(self);
        if (frame == null) {
            return;
        }
        Direction up = GravityFrames.boxAxis(frame);
        Vec3 upVec = Vec3.atLowerCornerOf(up.getNormal());
        if (self.getAbilities().flying || delta.dot(upVec) > 0.0
                || moverType != MoverType.SELF && moverType != MoverType.PLAYER
                || !self.isShiftKeyDown()
                || !(self.onGround() || self.fallDistance < GALAXY$DROP
                        && !galaxy$canFall(self, up, 0.0, 0.0, GALAXY$DROP - self.fallDistance))) {
            cir.setReturnValue(delta);
            return;
        }
        Direction.Axis axisA = up.getAxis() == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
        Direction.Axis axisB = up.getAxis() == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
        double a = delta.get(axisA);
        double b = delta.get(axisB);
        double stepA = Math.signum(a) * GALAXY$STEP;
        double stepB = Math.signum(b) * GALAXY$STEP;
        while (a != 0.0 && galaxy$canFall(self, up, a, 0.0, GALAXY$DROP)) {
            if (Math.abs(a) <= GALAXY$STEP) {
                a = 0.0;
                break;
            }
            a -= stepA;
        }
        while (b != 0.0 && galaxy$canFall(self, up, 0.0, b, GALAXY$DROP)) {
            if (Math.abs(b) <= GALAXY$STEP) {
                b = 0.0;
                break;
            }
            b -= stepB;
        }
        while (a != 0.0 && b != 0.0 && galaxy$canFall(self, up, a, b, GALAXY$DROP)) {
            a = Math.abs(a) <= GALAXY$STEP ? 0.0 : a - stepA;
            b = Math.abs(b) <= GALAXY$STEP ? 0.0 : b - stepB;
        }
        double[] out = {delta.x, delta.y, delta.z};
        out[axisA.ordinal()] = a;
        out[axisB.ordinal()] = b;
        cir.setReturnValue(new Vec3(out[0], out[1], out[2]));
    }

    /** True when the slab just under the feet (along {@code up}'s opposite), moved sideways by a and b, is empty. */
    @Unique
    private static boolean galaxy$canFall(Player self, Direction up, double a, double b, double depth) {
        AABB box = self.getBoundingBox();
        Direction.Axis axis = up.getAxis();
        Direction.Axis axisA = axis == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
        Direction.Axis axisB = axis == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
        double[] min = {box.minX, box.minY, box.minZ};
        double[] max = {box.maxX, box.maxY, box.maxZ};
        min[axisA.ordinal()] += 1.0E-7 + a;
        max[axisA.ordinal()] += -1.0E-7 + a;
        min[axisB.ordinal()] += 1.0E-7 + b;
        max[axisB.ordinal()] += -1.0E-7 + b;
        int i = axis.ordinal();
        if (up.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            double feet = min[i];
            min[i] = feet - depth - 1.0E-7;
            max[i] = feet;
        } else {
            double feet = max[i];
            min[i] = feet;
            max[i] = feet + depth + 1.0E-7;
        }
        return self.level().noCollision(self, new AABB(min[0], min[1], min[2], max[0], max[1], max[2]));
    }
}
