package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;
import io.github.chocodanette.galaxy.gravity.TurnedView;

/**
 * A turned block's own rules run in its upright frame, through a {@link TurnedView}: whether it
 * can stay (a torch needs ground "below"), how it reacts to a neighbor changing (stairs
 * corners, fence and wall connections, popping off when the block holding it goes), and which
 * of its faces are sturdy for others or give a redstone signal.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class TurnedAttachMixin {
    @Shadow
    protected abstract BlockState asState();

    /** The block's own down here, or DOWN when it isn't turned (or we're already looking through a view). */
    @Unique
    private Direction galaxy$down(BlockGetter level, BlockPos pos) {
        if (level instanceof TurnedView) {
            return Direction.DOWN;
        }
        BlockState state = asState();
        return PlanetBlockUp.canTurn(state) ? PlanetBlockUp.downFor(level, pos, state) : Direction.DOWN;
    }

    @WrapMethod(method = "canSurvive")
    private boolean galaxy$turnedSurvive(LevelReader level, BlockPos pos, Operation<Boolean> original) {
        Object running = TurnedAttach.pause();
        try {
            Direction down = galaxy$down(level, pos);
            return down == Direction.DOWN ? original.call(level, pos)
                    : asState().canSurvive(new TurnedView(level, pos, down), pos);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    @WrapMethod(method = "updateShape")
    private BlockState galaxy$turnedUpdate(LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random, Operation<BlockState> original) {
        Object running = TurnedAttach.pause();
        try {
            Direction down = galaxy$down(level, pos);
            if (down == Direction.DOWN) {
                return original.call(level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
            }
            TurnedView view = new TurnedView(level, pos, down);
            return asState().updateShape(view, ticks, pos, PlanetBlockUp.unturn(down, directionToNeighbour),
                    view.local(neighbourPos), neighbourState, random);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    /**
     * A neighbor reacting to a change runs its own code, unmarked as before, even when the
     * change came from a turned block's block entity (see {@link TurnedAttach#enterBlockEntity}).
     */
    @WrapMethod(method = "handleNeighborChanged")
    private void galaxy$ownNeighborChange(net.minecraft.world.level.Level level, BlockPos pos,
            net.minecraft.world.level.block.Block block, net.minecraft.world.level.redstone.@org.jspecify.annotations.Nullable Orientation orientation,
            boolean movedByPiston, Operation<Void> original) {
        Object running = TurnedAttach.pause();
        try {
            original.call(level, pos, block, orientation, movedByPiston);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    /** A turned block's ticks (growing, spreading) run with "above" meaning its own up (see {@link TurnedAttach#relative}). */
    @WrapMethod(method = "randomTick")
    private void galaxy$turnedRandomTick(ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        Object running = TurnedAttach.enter(level, galaxy$down(level, pos));
        try {
            original.call(level, pos, random);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    @WrapMethod(method = "tick")
    private void galaxy$turnedTick(ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        Object running = TurnedAttach.enter(level, galaxy$down(level, pos));
        try {
            original.call(level, pos, random);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    @Inject(method = "isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/SupportType;)Z",
            at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedSturdy(BlockGetter level, BlockPos pos, Direction direction, SupportType type,
            CallbackInfoReturnable<Boolean> cir) {
        if (level instanceof TurnedView view) {
            // A neighbor seen from a turned block: ask the real block, with the real side.
            cir.setReturnValue(asState().isFaceSturdy(view.level(), view.real(pos), view.real(direction), type));
            return;
        }
        Direction down = galaxy$down(level, pos);
        if (down != Direction.DOWN) {
            cir.setReturnValue(type.isSupporting(asState(), new TurnedView((LevelReader) level, pos, down), pos,
                    PlanetBlockUp.unturn(down, direction)));
        }
    }

    @Inject(method = "getSignal", at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedSignal(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> cir) {
        Direction down = level instanceof LevelReader ? galaxy$down(level, pos) : Direction.DOWN;
        if (down != Direction.DOWN) {
            cir.setReturnValue(asState().getSignal(new TurnedView((LevelReader) level, pos, down), pos,
                    PlanetBlockUp.unturn(down, direction)));
        }
    }

    @Inject(method = "getDirectSignal", at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedDirectSignal(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> cir) {
        Direction down = level instanceof LevelReader ? galaxy$down(level, pos) : Direction.DOWN;
        if (down != Direction.DOWN) {
            cir.setReturnValue(asState().getDirectSignal(new TurnedView((LevelReader) level, pos, down), pos,
                    PlanetBlockUp.unturn(down, direction)));
        }
    }
}
