package io.github.chocodanette.galaxy.worldgen.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.level.levelgen.structure.Structure;

import io.github.chocodanette.galaxy.worldgen.Galaxy;
import io.github.chocodanette.galaxy.worldgen.GalaxyPortals;

/** In the overworld galaxy there are no strongholds: thrown eyes of ender fly toward the nearest End gate. */
@Mixin(EnderEyeItem.class)
public abstract class EnderEyeItemMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;findNearestMapStructure(Lnet/minecraft/tags/TagKey;Lnet/minecraft/core/BlockPos;IZ)Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$towardGate(ServerLevel level, TagKey<Structure> tag, BlockPos from, int radius,
            boolean unexplored, Operation<BlockPos> original) {
        if (Galaxy.of(level) != null) {
            return GalaxyPortals.nearestGate(level, from);
        }
        return original.call(level, tag, from, radius, unexplored);
    }
}
