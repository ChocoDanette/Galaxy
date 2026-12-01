package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.ScaffoldingBlock;

import io.github.chocodanette.galaxy.gravity.TurnedAttach;
import io.github.chocodanette.galaxy.gravity.TurnedView;

/** Scaffolding counts how far it is from support along its own down when turned. */
@Mixin({ScaffoldingBlock.class, net.minecraft.world.item.ScaffoldingBlockItem.class})
public abstract class TurnedScaffoldingMixin {
    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/ScaffoldingBlock;getDistance(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I"))
    private static int galaxy$turnedDistance(BlockGetter level, BlockPos pos, Operation<Integer> original) {
        Direction down = TurnedAttach.runningDown();
        if (down == null || level instanceof TurnedView || !(level instanceof LevelReader reader)) {
            return original.call(level, pos);
        }
        return original.call(new TurnedView(reader, pos, down), pos);
    }
}
