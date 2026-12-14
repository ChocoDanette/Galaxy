package io.github.chocodanette.galaxy.gravity;

import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Gives the down a planet pulled a thing (item, arrow...) along this tick (see EntityMixin). */
public interface ItemPull {
    @Nullable Vec3 galaxy$pullDown();
}
