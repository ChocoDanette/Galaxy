package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/** A turned block's block entity ticks in the block's own frame (see {@link TurnedAttach#enterBlockEntity}). */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class BlockEntityTurnTickMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/BlockEntityTicker;tick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private <T extends BlockEntity> void galaxy$tickTurned(BlockEntityTicker<T> ticker, Level level, BlockPos pos,
            BlockState state, T blockEntity, Operation<Void> original) {
        Direction down = PlanetFluids.worldOf(level) != null && PlanetBlockUp.canTurn(state)
                ? PlanetBlockUp.downFor(level, pos, state) : Direction.DOWN;
        if (down == Direction.DOWN) {
            original.call(ticker, level, pos, state, blockEntity);
            return;
        }
        Object before = TurnedAttach.enterBlockEntity(level, down);
        try {
            original.call(ticker, level, pos, state, blockEntity);
        } finally {
            TurnedAttach.leave(before);
        }
    }
}
