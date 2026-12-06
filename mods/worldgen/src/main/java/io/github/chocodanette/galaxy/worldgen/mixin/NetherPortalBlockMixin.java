package io.github.chocodanette.galaxy.worldgen.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.portal.PortalForcer;

import io.github.chocodanette.galaxy.worldgen.Galaxy;
import io.github.chocodanette.galaxy.worldgen.GalaxyPortals;
import io.github.chocodanette.galaxy.worldgen.PortalLinks;

/**
 * Nether portals lead back to the portal they came from (see {@link PortalLinks}): a portal
 * that was used before goes to the portal it was joined to, and every trip remembers the pair.
 * In a galaxy, before building a new portal, it also looks for one already standing on the
 * planet the new one would be built on.
 */
@Mixin(NetherPortalBlock.class)
public abstract class NetherPortalBlockMixin {
    @WrapOperation(method = "getExitPortal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/portal/PortalForcer;findClosestPortalPosition(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/level/border/WorldBorder;)Ljava/util/Optional;"))
    private Optional<BlockPos> galaxy$linkedPortal(PortalForcer forcer, BlockPos approximateExitPos, boolean toNether,
            WorldBorder border, Operation<Optional<BlockPos>> original, ServerLevel newLevel, Entity entity,
            BlockPos portalEntryPos) {
        if (!(entity.level() instanceof ServerLevel fromLevel)) {
            return original.call(forcer, approximateExitPos, toNether, border);
        }
        PortalLinks links = PortalLinks.get(newLevel.getServer());
        Optional<BlockPos> linked = links.destination(fromLevel, portalEntryPos, newLevel);
        if (linked.isPresent()) {
            return linked;
        }
        Optional<BlockPos> found = original.call(forcer, approximateExitPos, toNether, border);
        if (found.isEmpty() && Galaxy.of(newLevel) != null) {
            // The new portal would go on the nearest planet: use one already there instead.
            BlockPos onPlanet = GalaxyPortals.portalOrigin(newLevel, approximateExitPos);
            found = original.call(forcer, onPlanet, toNether, border);
        }
        found.ifPresent(pos -> links.link(fromLevel, portalEntryPos, newLevel, pos));
        return found;
    }

    @WrapOperation(method = "getExitPortal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/portal/PortalForcer;createPortal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction$Axis;)Ljava/util/Optional;"))
    private Optional<BlockUtil.FoundRectangle> galaxy$linkNewPortal(PortalForcer forcer, BlockPos origin,
            net.minecraft.core.Direction.Axis axis, Operation<Optional<BlockUtil.FoundRectangle>> original,
            ServerLevel newLevel, Entity entity, BlockPos portalEntryPos) {
        Optional<BlockUtil.FoundRectangle> created = original.call(forcer, origin, axis);
        if (created.isPresent() && entity.level() instanceof ServerLevel fromLevel) {
            PortalLinks.get(newLevel.getServer()).link(fromLevel, portalEntryPos, newLevel, created.get().minCorner);
        }
        return created;
    }
}
