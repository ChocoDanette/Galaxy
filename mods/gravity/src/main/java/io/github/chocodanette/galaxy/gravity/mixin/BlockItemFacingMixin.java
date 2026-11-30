package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.BlockFacings;
import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * Placing a block that faces its planet works like placing a log: it stands on the side you
 * clicked. Only where there are planets; elsewhere vanilla placement is untouched.
 *
 * The turn is written down just before vanilla works out the placed state, so the block's own
 * placement rules (can a crop stand here, which way a furnace looks) already see it.
 */
@Mixin(BlockItem.class)
public abstract class BlockItemFacingMixin {
    @Shadow
    public abstract Block getBlock();

    @Inject(method = "getPlacementState", at = @At("HEAD"))
    private void galaxy$chooseFacing(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
        Level level = context.getLevel();
        GravityWorld world = PlanetFluids.worldOf(level);
        if (world == null || !getBlock().defaultBlockState().is(PlanetBlockUp.FACES_PLANET)) {
            return;
        }
        BlockPos pos = context.getClickedPos();
        Direction down = context.getClickedFace().getOpposite();
        // Facing the planet anyway: nothing to remember.
        BlockFacings.set(level, pos, down == PlanetFluids.downAt(world, pos) ? null : down);
    }

    @Inject(method = "place", at = @At("RETURN"))
    private void galaxy$forgetFailed(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (cir.getReturnValue().consumesAction()) {
            return;
        }
        // The block wasn't placed: don't leave a turn behind for whatever comes here next.
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (BlockFacings.get(level, pos) != null && !level.getBlockState(pos).is(PlanetBlockUp.FACES_PLANET)) {
            BlockFacings.set(level, pos, null);
        }
    }
}
