package io.github.chocodanette.galaxy.gravity.mixin;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.TiltedPlacement;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/** "The way you face" for placed blocks (chests, furnaces, stairs) follows a tilted player's view. */
@Mixin(UseOnContext.class)
public abstract class UseOnContextMixin {
    @Shadow
    @Final
    private @Nullable Player player;

    /** While a turned torch or ladder is placed, the clicked side is seen from its upright frame. */
    @Inject(method = "getClickedFace", at = @At("RETURN"), cancellable = true)
    private void galaxy$turnedClickedFace(CallbackInfoReturnable<Direction> cir) {
        if (TurnedAttach.isPlacing()) {
            cir.setReturnValue(TurnedAttach.placing(cir.getReturnValue()));
        }
    }

    /**
     * While a turned block is placed, where on the clicked block you clicked is seen from its
     * upright frame too (slabs and stairs pick top or bottom by it, doors pick their hinge).
     */
    @Inject(method = "getClickLocation", at = @At("RETURN"), cancellable = true)
    private void galaxy$turnedClickLocation(CallbackInfoReturnable<Vec3> cir) {
        Direction down = TurnedAttach.placingDown();
        if (down == null || !((Object) this instanceof BlockPlaceContext place)) {
            return;
        }
        Vec3 center = Vec3.atCenterOf(place.getClickedPos());
        Vec3 offset = cir.getReturnValue().subtract(center);
        float[] local = PlanetBlockUp.reframe(Direction.DOWN, down, (float) offset.x, (float) offset.y, (float) offset.z);
        cir.setReturnValue(center.add(local[0], local[1], local[2]));
    }

    @Inject(method = "getHorizontalDirection", at = @At("HEAD"), cancellable = true)
    private void galaxy$tiltedFacing(CallbackInfoReturnable<Direction> cir) {
        if (player == null) {
            return;
        }
        UseOnContext self = (UseOnContext) (Object) this;
        if (self instanceof BlockPlaceContext place
                && place.getItemInHand().getItem() instanceof BlockItem item) {
            // A block that faces its planet: "the way you face" in the block's own upright frame,
            // so a furnace's front ends up toward you on any side of the planet.
            BlockState placed = item.getBlock().defaultBlockState();
            Direction down = PlanetBlockUp.downFor(place.getLevel(), place.getClickedPos(), placed);
            if (down != Direction.DOWN) {
                Vec3 view = player.getViewVector(1.0F);
                Direction best = null;
                double bestDot = -Double.MAX_VALUE;
                for (Direction d : Direction.values()) {
                    double dot = view.dot(Vec3.atLowerCornerOf(d.getNormal()));
                    if (d.getAxis() != down.getAxis() && dot > bestDot) {
                        bestDot = dot;
                        best = d;
                    }
                }
                cir.setReturnValue(PlanetBlockUp.unturn(down, best));
                return;
            }
        }
        GravityFrame frame = GravityFrames.tilted(player);
        if (frame != null) {
            cir.setReturnValue(TiltedPlacement.horizontal(player.getViewVector(1.0F), GravityFrames.boxAxis(frame)));
        }
    }
}
