package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

import io.github.chocodanette.galaxy.gravity.ItemPull;

/**
 * Items lying on a planet's side slow down, rest and bounce along their own down. Vanilla
 * does all of it along world axes: on a side it took the world-up part of the item's
 * movement for "falling", flipped it upward each tick it touched the ground, and only slowed
 * world x and z, so items crept off toward world up.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    /** The planet's down for this item, or null when it falls along world down (vanilla's own rules). */
    @Unique
    private @Nullable Vec3 galaxy$down() {
        Vec3 down = ((ItemPull) this).galaxy$pullDown();
        return down == null || down.y < -0.99 ? null : down;
    }

    /** Speed along the ground it lies on (vanilla: world x and z). */
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;horizontalDistanceSqr()D"))
    private double galaxy$flatSpeed(Vec3 movement, Operation<Double> original) {
        Vec3 down = galaxy$down();
        if (down == null) {
            return original.call(movement);
        }
        Vec3 flat = movement.subtract(down.scale(movement.dot(down)));
        return flat.lengthSqr();
    }

    /**
     * Air drag and ground friction ({@code multiply(friction, drag, friction)}), and the small
     * bounce when it hits the ground ({@code multiply(1, -0.5, 1)}), along the item's down.
     */
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 galaxy$alongDown(Vec3 movement, double x, double y, double z, Operation<Vec3> original) {
        Vec3 down = galaxy$down();
        if (down == null) {
            return original.call(movement, x, y, z);
        }
        ItemEntity self = (ItemEntity) (Object) this;
        double into = movement.dot(down);
        if (x == 1.0 && y == -0.5 && z == 1.0) {
            // Bounce: only when moving into the ground, flip that part to half its speed.
            return into > 0.0 ? movement.subtract(down.scale(1.5 * into)) : movement;
        }
        double drag = y;
        double friction = drag;
        if (self.onGround()) {
            BlockPos under = BlockPos.containing(self.position().add(down.scale(0.5)));
            friction *= self.level().getBlockState(under).getFriction(self.level(), under, self);
        }
        Vec3 along = down.scale(into);
        return movement.subtract(along).scale(friction).add(along.scale(drag));
    }
}
