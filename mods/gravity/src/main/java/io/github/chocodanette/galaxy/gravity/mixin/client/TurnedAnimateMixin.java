package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlantNudges;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;
import io.github.chocodanette.galaxy.gravity.client.TurnedAnimate;
import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * A turned block's {@code animateTick} runs in its own upright frame: its neighbors are seen
 * turned ({@link TurnedAttach}) and the particles it makes are placed turned around its center
 * ({@link TurnedAnimate}).
 */
@Mixin(ClientLevel.class)
public abstract class TurnedAnimateMixin {
    @WrapOperation(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;animateTick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void galaxy$turnedAnimateTick(Block block, BlockState state, Level level, BlockPos pos, RandomSource random,
            Operation<Void> original) {
        Direction down = TurnedBlockModels.downFor(pos, state);
        if (down == Direction.DOWN) {
            original.call(block, state, level, pos, random);
            return;
        }
        Object running = TurnedAttach.enter(level, down);
        TurnedAnimate.start(pos, down);
        PlantNudges.startUpright();
        try {
            original.call(block, state, level, pos, random);
        } finally {
            PlantNudges.endUpright();
            TurnedAnimate.end();
            TurnedAttach.leave(running);
        }
    }
}
