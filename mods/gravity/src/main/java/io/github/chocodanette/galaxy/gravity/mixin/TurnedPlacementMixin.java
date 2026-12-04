package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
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
        Object running = TurnedAttach.enter(level, down);
        BlockState state;
        try {
            state = original.call(self, context);
        } finally {
            TurnedAttach.leave(running);
            TurnedAttach.stopPlacing();
        }
        if (state == null) {
            BlockFacings.set(level, pos, before);
            return null;
        }
        // Vanilla worked out connections (stairs corners, fences) from world neighbors; redo them
        // from the turned block's own frame.
        // (A door or bed whose other half isn't there yet would vanish: keep vanilla's state then.)
        BlockState updated = Block.updateFromNeighbourShapes(state, level, pos);
        return updated.isAir() ? state : updated;
    }

    /**
     * All of placing a turned block (checking the spot, clearing room for a tall block's top
     * half) runs with "above" meaning the block's own up (see {@link TurnedAttach#relative}).
     */
    @WrapMethod(method = "place")
    private net.minecraft.world.InteractionResult galaxy$placeTurnedWhole(BlockPlaceContext context,
            Operation<net.minecraft.world.InteractionResult> original) {
        Level level = context.getLevel();
        Direction down = TurnedAttach.downForPlacer(level, context.getPlayer(), getBlock().defaultBlockState());
        if (down == null) {
            return original.call(context);
        }
        Object running = TurnedAttach.enter(level, down);
        try {
            return original.call(context);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    /** "Placed by" builds the rest of a tall block (a door's top, a bed's head) along the block's own frame. */
    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;setPlacedBy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private void galaxy$placedByTurned(Block block, Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity by, net.minecraft.world.item.ItemStack stack, Operation<Void> original) {
        Direction down = io.github.chocodanette.galaxy.gravity.PlanetBlockUp.canTurn(state)
                ? io.github.chocodanette.galaxy.gravity.PlanetBlockUp.downFor(level, pos, state) : Direction.DOWN;
        Object running = TurnedAttach.enter(level, down);
        try {
            original.call(block, level, pos, state, by, stack);
        } finally {
            TurnedAttach.leave(running);
        }
    }
}
