package io.github.chocodanette.galaxy.worldgen.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.portal.PortalForcer;

import io.github.chocodanette.galaxy.worldgen.Galaxy;
import io.github.chocodanette.galaxy.worldgen.GalaxyPortals;

/**
 * In a galaxy, a new nether portal is built on top of the nearest planet, not in the empty
 * space matching the portal you came through.
 */
@Mixin(PortalForcer.class)
public abstract class PortalForcerMixin {
    @Shadow
    @Final
    protected ServerLevel level;

    @ModifyVariable(method = "createPortal", at = @At("HEAD"), argsOnly = true)
    private BlockPos galaxy$onPlanet(BlockPos origin) {
        return GalaxyPortals.portalOrigin(level, origin);
    }

    /**
     * When there's no room on the planet, vanilla builds a small obsidian platform at least at
     * height 70. In a galaxy it stays at the planet's height instead.
     */
    @ModifyConstant(method = "createPortal", constant = @Constant(intValue = 70))
    private int galaxy$platformAtPlanet(int lowest) {
        return Galaxy.of(level) != null ? Integer.MIN_VALUE : lowest;
    }
}
