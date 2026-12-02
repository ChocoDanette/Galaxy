package io.github.chocodanette.galaxy.gravity.mixin.client;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/** Blocks that face their planet are drawn turned (see {@link TurnedBlockModels}). */
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
    @WrapOperation(method = "tesselateBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;collectParts(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;Ljava/util/List;)V"))
    private void galaxy$turnedParts(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state,
            RandomSource random, List<BlockStateModelPart> parts, Operation<Void> original) {
        original.call(model, level, pos, state, random, parts);
        Direction down = TurnedBlockModels.downFor(pos, state);
        if (down != Direction.DOWN && !parts.isEmpty()) {
            TurnedBlockModels.turnAll(parts, down);
        }
    }

    /** A turned plant's random nudge (flowers, grass) is turned with it, like its outline is. */
    @WrapOperation(method = "tesselateBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getOffset(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 galaxy$turnedOffset(BlockState state, BlockPos pos, Operation<Vec3> original) {
        Vec3 offset = original.call(state, pos);
        if (offset == Vec3.ZERO || !state.hasOffsetFunction()) {
            return offset;
        }
        Direction down = TurnedBlockModels.downFor(pos, state);
        if (down == Direction.DOWN) {
            return offset;
        }
        float[] t = PlanetFluids.turn(down, (float) offset.x, (float) offset.y, (float) offset.z);
        return new Vec3(t[0], t[1], t[2]);
    }

    /**
     * Hidden faces are skipped by comparing a block's side with its neighbor's. A turned block's
     * sides aren't where vanilla thinks, so next to one, only a plain (unturned) solid cube hides
     * a face; otherwise the face is drawn.
     */
    @WrapOperation(method = "*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;shouldRenderFace(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Z"))
    private boolean galaxy$turnedCulling(BlockGetter level, BlockPos pos, BlockState state, BlockState neighborState,
            Direction direction, Operation<Boolean> original) {
        boolean turned = PlanetBlockUp.canTurn(state) && TurnedBlockModels.downFor(pos, state) != Direction.DOWN;
        boolean neighborTurned = PlanetBlockUp.canTurn(neighborState)
                && TurnedBlockModels.downFor(pos.relative(direction), neighborState) != Direction.DOWN;
        if (!turned && !neighborTurned) {
            return original.call(level, pos, state, neighborState, direction);
        }
        return neighborTurned || !neighborState.isSolidRender();
    }
}
