package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;
import io.github.chocodanette.galaxy.gravity.TiltedPlacement;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/** Directions blocks use when placed ("nearest looking direction") follow a tilted player's real view. */
@Mixin(Direction.class)
public abstract class PlacementMixin {
    @Inject(method = "orderedByNearest", at = @At("HEAD"), cancellable = true)
    private static void galaxy$tiltedLook(Entity entity, CallbackInfoReturnable<Direction[]> cir) {
        GravityFrame frame = GravityFrames.tilted(entity);
        if (frame != null) {
            Direction[] world = TiltedPlacement.byLook(entity.getViewVector(1.0F));
            if (TurnedAttach.isPlacing()) {
                // Placing a turned torch or ladder: seen from the block's upright frame.
                for (int i = 0; i < world.length; i++) {
                    world[i] = TurnedAttach.placing(world[i]);
                }
            }
            cir.setReturnValue(world);
        }
    }

    @Inject(method = "getFacingAxis", at = @At("HEAD"), cancellable = true)
    private static void galaxy(Entity entity, Direction.Axis axis, CallbackInfoReturnable<Direction> cir) {
        GravityFrame frame = GravityFrames.tilted(entity);
        if (frame != null && TurnedAttach.isPlacing()) {
            for (Direction d : Direction.orderedByNearest(entity)) {
                if (d.getAxis() == axis) {
                    cir.setReturnValue(d);
                    return;
                }
            }
        }
        if (frame != null) {
            double along = entity.getViewVector(1.0F).get(axis);
            cir.setReturnValue(Direction.fromAxisAndDirection(axis,
                    along >= 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE));
        }
    }
}
