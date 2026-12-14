package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;
import io.github.chocodanette.galaxy.gravity.TurnedView;

/**
 * Fire on a planet's side. Fire follows its planet's "down" (it is in {@code faces_planet}), so
 * it is drawn, shaped and held up turned. Its own code (picking which sides burn when it is lit,
 * spreading, burning out, dying without ground) looks "above", "below" and around it; while it
 * runs for a turned fire, those steps follow the fire's own frame, so fire on a side face burns
 * and spreads like fire on top, upward bias included.
 */
@Mixin({FireBlock.class, BaseFireBlock.class})
public abstract class FireTurnMixin {
    private static BlockPos galaxy$step(BlockPos pos, Direction direction, Operation<BlockPos> original) {
        Direction down = TurnedAttach.runningDown();
        return down == null ? original.call(pos) : pos.relative(PlanetBlockUp.turn(down, direction));
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$above(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.UP, original);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$below(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.DOWN, original);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;north()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$north(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.NORTH, original);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;south()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$south(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.SOUTH, original);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;east()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$east(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.EAST, original);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;west()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$west(BlockPos pos, Operation<BlockPos> original) {
        return galaxy$step(pos, Direction.WEST, original);
    }

    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos galaxy$relative(BlockPos pos, Direction direction, Operation<BlockPos> original) {
        Direction down = TurnedAttach.runningDown();
        return original.call(pos, down == null ? direction : PlanetBlockUp.turn(down, direction));
    }

    /** The spreading search (a 3x3 column reaching 4 blocks up) turned with the fire. */
    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos$MutableBlockPos;setWithOffset(Lnet/minecraft/core/Vec3i;III)Lnet/minecraft/core/BlockPos$MutableBlockPos;"))
    private static BlockPos.MutableBlockPos galaxy$spreadOffset(BlockPos.MutableBlockPos pos, Vec3i origin, int x, int y, int z,
            Operation<BlockPos.MutableBlockPos> original) {
        Direction down = TurnedAttach.runningDown();
        if (down == null) {
            return original.call(pos, origin, x, y, z);
        }
        int[] t = PlanetFluids.turn(down, x, y, z);
        return original.call(pos, origin, t[0], t[1], t[2]);
    }

    /** "Is the ground below me solid on top": the ground's real side. */
    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private static boolean galaxy$sturdy(BlockState state, BlockGetter level, BlockPos pos, Direction direction, Operation<Boolean> original) {
        Direction down = TurnedAttach.runningDown();
        if (down != null && !(level instanceof TurnedView)) {
            direction = PlanetBlockUp.turn(down, direction);
        }
        return original.call(state, level, pos, direction);
    }

    /** Netherrack and magma burn forever under fire: asked of their real top. */
    @WrapOperation(method = "*", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isFireSource(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private static boolean galaxy$fireSource(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos, Direction direction,
            Operation<Boolean> original) {
        Direction down = TurnedAttach.runningDown();
        if (down != null && !(level instanceof TurnedView)) {
            direction = PlanetBlockUp.turn(down, direction);
        }
        return original.call(state, level, pos, direction);
    }
}
