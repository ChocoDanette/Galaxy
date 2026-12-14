package io.github.chocodanette.galaxy.gravity.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The server measures a player's fall from the moves their game reports. Vanilla counts only
 * the drop along world down; on a planet, count the move along the player's own down. A player
 * coming down from space or a charged jump takes no fall until they have touched ground.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerFallMixin {
    @ModifyArg(method = "doCheckFallDamage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;checkFallDamage(DZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V"),
            index = 0)
    private double galaxy$playerFallAlongDown(double ya, @Local(argsOnly = true, ordinal = 0) double xa,
            @Local(argsOnly = true, ordinal = 1) double yaArg, @Local(argsOnly = true, ordinal = 2) double za,
            @Local(argsOnly = true) boolean onGround) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        GravityFrame frame = GravityFrames.of(self);
        if (frame != null && frame.isArriving()) {
            self.resetFallDistance();
            if (onGround) {
                frame.setArriving(false);
            }
            return 0.0;
        }
        GravityFrame tilted = GravityFrames.tilted(self);
        if (tilted != null) {
            Direction down = GravityFrames.boxAxis(tilted).getOpposite();
            return -new Vec3(xa, yaArg, za).dot(Vec3.atLowerCornerOf(down.getNormal()));
        }
        return ya;
    }
}
