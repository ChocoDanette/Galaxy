package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.phys.Vec3;

/** Reads one of an entity's moves this tick (Entity.Movement is protected). Minecraft 26.4. */
@Mixin(targets = "net.minecraft.world.entity.Entity$Movement")
public interface EntityMovementAccess {
    @Accessor("from")
    Vec3 galaxy$from();

    @Accessor("to")
    Vec3 galaxy$to();
}
