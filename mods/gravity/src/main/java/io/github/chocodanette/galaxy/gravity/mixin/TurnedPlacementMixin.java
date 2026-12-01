package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.BlockFacings;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/**
 * Placing a torch, ladder, lantern, button or lever while standing on a planet's side: vanilla
 * picks the block's state in the player's own upright frame (see {@link TurnedAttach}). Wraps
 * the call in {@code place}, so items with their own placement (torches) are covered too.
 */
@Mixin(BlockItem.class)
public abstract class TurnedPlacementMixin {
    @Shadow
    public abstract Block getBlock();

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/BlockItem;getPlacementState(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState galaxy$placeTurned(BlockItem self, BlockPlaceContext context, Operation<BlockState> original) {
        Level level = context.getLevel();
        Direction down = TurnedAttach.downForPlacer(level, context.getPlayer(), getBlock().defaultBlockState());
        if (down == null) {
            return original.call(self, context);
        }
        BlockPos pos = context.getClickedPos();
        Direction before = BlockFacings.get(level, pos);
        BlockFacings.set(level, pos, down);
        TurnedAttach.startPlacing(down);
        BlockState state;
        try {
            state = original.call(self, context);
        } finally {
            TurnedAttach.stopPlacing();
        }
        if (state == null) {
            BlockFacings.set(level, pos, before);
        }
        return state;
    }
}
