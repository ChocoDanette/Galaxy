package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * Vanilla's hidden-face check next to blocks that face their planet. (The turn itself is in
 * the block models, {@link io.github.chocodanette.galaxy.gravity.client.TurnedBlockModel}, and
 * a plant's nudge is turned where it is picked, {@link io.github.chocodanette.galaxy.gravity.PlantNudges}.)
 */
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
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
