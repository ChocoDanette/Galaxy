package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;
import io.github.chocodanette.galaxy.gravity.TurnedPortals;
import io.github.chocodanette.galaxy.gravity.TurnedView;

/**
 * Lighting fire on a planet: the new fire's sides are picked in its own frame (see
 * {@link FireTurnMixin}), and fire lit inside an obsidian frame standing in any direction opens
 * a nether portal ({@link TurnedPortals}).
 */
@Mixin(BaseFireBlock.class)
public abstract class FirePortalMixin {
    @WrapMethod(method = "getState")
    private static BlockState galaxy$turnedGetState(BlockGetter level, BlockPos pos, Operation<BlockState> original) {
        if (TurnedAttach.runningDown() != null || level instanceof TurnedView || !(level instanceof LevelReader reader)
                || PlanetFluids.worldOf(level) == null) {
            return original.call(level, pos);
        }
        Direction down = PlanetBlockUp.downFor(level, pos, Blocks.FIRE.defaultBlockState());
        if (down == Direction.DOWN) {
            return original.call(level, pos);
        }
        Object running = TurnedAttach.enter(reader, down);
        try {
            return original.call(level, pos);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    @WrapMethod(method = "animateTick")
    private void galaxy$turnedAnimate(BlockState state, Level level, BlockPos pos, RandomSource random, Operation<Void> original) {
        Direction down = PlanetBlockUp.canTurn(state) ? PlanetBlockUp.downFor(level, pos, state) : Direction.DOWN;
        Object running = TurnedAttach.enter(level, down);
        try {
            original.call(state, level, pos, random);
        } finally {
            TurnedAttach.leave(running);
        }
    }

    @Inject(method = "onPlace", at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedPortal(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston,
            CallbackInfo ci) {
        if (oldState.is(state.getBlock()) || !galaxy$portalDimension(level) || PlanetFluids.worldOf(level) == null
                || PortalShape.findEmptyPortalShape(level, pos, Direction.Axis.X).isPresent()) {
            return;
        }
        Object running = TurnedAttach.pause();
        try {
            TurnedPortals.Found found = TurnedPortals.find(level, pos);
            if (found != null) {
                TurnedPortals.build(level, found);
                ci.cancel();
            }
        } finally {
            TurnedAttach.leave(running);
        }
    }

    /** Flint and steel works on an obsidian frame in any direction, even where fire couldn't stay. */
    @Inject(method = "canBePlacedAt", at = @At("RETURN"), cancellable = true)
    private static void galaxy$turnedPortalSpot(Level level, BlockPos pos, Direction forwardDirection, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || !galaxy$portalDimension(level) || !level.getBlockState(pos).isAir()
                || PlanetFluids.worldOf(level) == null) {
            return;
        }
        boolean frameNear = false;
        for (Direction face : Direction.values()) {
            //? if >=26.3 {
            if (PortalShape.FRAME.test(level.getBlockState(pos.relative(face)))) {
            //?} else {
            /*if (level.getBlockState(pos.relative(face)).isPortalFrame(level, pos.relative(face))) {
            *///?}
                frameNear = true;
                break;
            }
        }
        if (frameNear && TurnedPortals.find(level, pos) != null) {
            cir.setReturnValue(true);
        }
    }

    private static boolean galaxy$portalDimension(Level level) {
        return level.dimension() == Level.OVERWORLD || level.dimension() == Level.NETHER;
    }
}
