package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Sheep grazing on every face of a planet. Vanilla looks for grass at world "below" the
 * sheep's block. Here "below" follows the sheep's own feet, so it finds the grass block it
 * stands on and turns it into dirt, like vanilla.
 */
@Mixin(EatBlockGoal.class)
public abstract class EatBlockGoalMixin {
    @Shadow
    @Final
    private Mob mob;

    @Redirect(method = {"canUse", "tick"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Mob;blockPosition()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$feet(Mob mob) {
        return GravityFrames.feetBlock(mob);
    }

    @Redirect(method = {"canUse", "tick"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$below(BlockPos pos) {
        GravityFrame frame = GravityFrames.tilted(mob);
        Direction down = frame == null ? Direction.DOWN : GravityFrames.boxAxis(frame).getOpposite();
        return pos.relative(down);
    }
}
