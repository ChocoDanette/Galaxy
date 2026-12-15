package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
//? if >=26.3 {
import net.minecraft.world.level.block.AbstractBedBlock;
//?} else {
/*import net.minecraft.world.level.block.BedBlock;
*///?}
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SugarCaneBlock;

import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/**
 * Tall and growing blocks reach for the block above, below or beside them in their own code
 * (a door's top half, a bed's head, the next cactus or bamboo block). While a turned one's code
 * runs, those steps follow its own frame (see {@link TurnedAttach#relative}).
 */
//? if >=26.3 {
@Mixin({DoorBlock.class, DoublePlantBlock.class, AbstractBedBlock.class, BambooStalkBlock.class, BambooSaplingBlock.class,
//?} else {
/*@Mixin({DoorBlock.class, DoublePlantBlock.class, BedBlock.class, BambooStalkBlock.class, BambooSaplingBlock.class,
*///?}
        CactusBlock.class, SugarCaneBlock.class, net.minecraft.world.item.DoubleHighBlockItem.class,
        //? if <26.2 {
        /*net.minecraft.world.level.block.PointedDripstoneBlock.class})
        *///?} else {
        net.minecraft.world.level.block.PointedDripstoneBlock.class, net.minecraft.world.level.block.SulfurSpikeBlock.class})
        //?}
public abstract class TurnedNeighborsMixin {
    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$above(BlockPos pos, Operation<BlockPos> original) {
        return TurnedAttach.runningDown() == null ? original.call(pos) : TurnedAttach.relative(pos, Direction.UP, 1);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$below(BlockPos pos, Operation<BlockPos> original) {
        return TurnedAttach.runningDown() == null ? original.call(pos) : TurnedAttach.relative(pos, Direction.DOWN, 1);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above(I)Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$aboveN(BlockPos pos, int steps, Operation<BlockPos> original) {
        return TurnedAttach.runningDown() == null ? original.call(pos, steps) : TurnedAttach.relative(pos, Direction.UP, steps);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below(I)Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$belowN(BlockPos pos, int steps, Operation<BlockPos> original) {
        return TurnedAttach.runningDown() == null ? original.call(pos, steps) : TurnedAttach.relative(pos, Direction.DOWN, steps);
    }

    /** A side asked of a real neighbor (is it sturdy toward me?) is turned into the world too. */
    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean galaxy$sturdy(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level,
            BlockPos pos, Direction direction, Operation<Boolean> original) {
        Direction down = TurnedAttach.runningDown();
        if (down != null && !(level instanceof io.github.chocodanette.galaxy.gravity.TurnedView)) {
            direction = io.github.chocodanette.galaxy.gravity.PlanetBlockUp.turn(down, direction);
        }
        return original.call(state, level, pos, direction);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"))
    private BlockPos galaxy$relative(BlockPos pos, Direction direction, Operation<BlockPos> original) {
        return TurnedAttach.runningDown() == null ? original.call(pos, direction) : TurnedAttach.relative(pos, direction, 1);
    }
}
