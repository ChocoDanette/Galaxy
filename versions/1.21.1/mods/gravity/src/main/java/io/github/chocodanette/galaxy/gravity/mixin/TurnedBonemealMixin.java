package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;

/** Bone meal on a turned plant grows it along its own up (bamboo, tall flowers). */
@Mixin(BoneMealItem.class)
public abstract class TurnedBonemealMixin {
    @WrapMethod(method = "growCrop")
    private static boolean galaxy$growTurned(ItemStack stack, Level level, BlockPos pos, Operation<Boolean> original) {
        BlockState state = level.getBlockState(pos);
        Direction down = PlanetBlockUp.canTurn(state) ? PlanetBlockUp.downFor(level, pos, state) : Direction.DOWN;
        Object running = TurnedAttach.enter(level, down);
        try {
            return original.call(stack, level, pos);
        } finally {
            TurnedAttach.leave(running);
        }
    }
}
