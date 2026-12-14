package io.github.chocodanette.galaxy.gravity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Jumps along an entity's own "up" on a planet, for mobs whose jump vanilla writes out by hand. */
public final class PlanetJumps {
    private PlanetJumps() {
    }

    /**
     * Jumps with this power along the entity's up when it stands tilted on a planet, keeping
     * its sideways speed. Returns false (do vanilla's jump) when it is upright.
     */
    public static boolean jump(LivingEntity entity, float power) {
        GravityFrame frame = GravityFrames.tilted(entity);
        if (frame == null) {
            return false;
        }
        Vec3 local = frame.toLocal(entity.getDeltaMovement());
        entity.setDeltaMovement(frame.toWorld(new Vec3(local.x, Math.max(power, local.y), local.z)));
        entity.hurtMarked = true;
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(entity);
        return true;
    }
}
