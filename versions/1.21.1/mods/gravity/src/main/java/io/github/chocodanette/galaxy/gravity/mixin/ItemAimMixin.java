package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Buckets, bottles, boats and lily pads aim where you really look on a planet. Vanilla aims
 * them from your yaw and pitch as if you stood upright, so on the side of a planet they hit
 * some other block (or nothing) instead of the one in your crosshair.
 */
@Mixin(Item.class)
public abstract class ItemAimMixin {
    @Inject(method = "getPlayerPOVHitResult", at = @At("HEAD"), cancellable = true)
    private static void galaxy$aimAlongView(Level level, Player player, ClipContext.Fluid fluid,
            CallbackInfoReturnable<BlockHitResult> cir) {
        if (GravityFrames.tilted(player) == null) {
            return;
        }
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
        cir.setReturnValue(level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, fluid, player)));
    }
}
