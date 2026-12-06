package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Picking up items on planets reaches 1 block around you in every direction, on every face
 * (vanilla reaches half a block along world Y only, which on a planet's side or underside
 * is sideways or the wrong way).
 */
@Mixin(Player.class)
public abstract class PlayerPickupMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/AABB;inflate(DDD)Lnet/minecraft/world/phys/AABB;"))
    private AABB galaxy$pickupArea(AABB box, double x, double y, double z, Operation<AABB> original) {
        Player self = (Player) (Object) this;
        if (GravityFrames.worldFor(self).fields().isEmpty()) {
            return original.call(box, x, y, z);
        }
        // On planets, reach as far along your up as along the ground (1 block, not half a
        // block), so items at your feet stay in reach whichever way the server thinks your body
        // stands: some players couldn't pick up items on some faces (Lucas, 0.7.2).
        return box.inflate(x, Math.max(x, y), z);
    }
}
