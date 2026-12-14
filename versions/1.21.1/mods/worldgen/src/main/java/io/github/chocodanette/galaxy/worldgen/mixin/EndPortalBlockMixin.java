package io.github.chocodanette.galaxy.worldgen.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.portal.DimensionTransition;

import io.github.chocodanette.galaxy.worldgen.GalaxyPortals;

/** An End portal leads to the End galaxy's arrival planet, not to an obsidian platform in space. */
@Mixin(EndPortalBlock.class)
public abstract class EndPortalBlockMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void galaxy$toArrivalPlanet(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos,
            CallbackInfoReturnable<DimensionTransition> cir) {
        DimensionTransition arrival = GalaxyPortals.endArrival(currentLevel);
        if (arrival != null) {
            cir.setReturnValue(arrival);
        }
    }
}
