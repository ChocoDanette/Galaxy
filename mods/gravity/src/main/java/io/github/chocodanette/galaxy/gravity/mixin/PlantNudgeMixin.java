package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.PlantNudges;

/**
 * A turned plant's random nudge is picked in its own upright frame, and turned with the plant
 * when it is drawn (see {@link PlantNudges}).
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class PlantNudgeMixin {
    @Shadow
    protected abstract BlockState asState();

    @Shadow
    public abstract boolean hasOffsetFunction();

    @WrapMethod(method = "getOffset")
    private Vec3 galaxy$plantNudge(BlockGetter level, BlockPos pos, Operation<Vec3> original) {
        if (!hasOffsetFunction()) {
            return original.call(level, pos);
        }
        return PlantNudges.offset(asState(), pos, key -> original.call(level, key));
    }
}
