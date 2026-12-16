package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModel;
import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * Blocks that face their planet are drawn turned (see {@link TurnedBlockModel}), and vanilla's
 * hidden-face check next to them.
 */
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
    @Shadow
    public abstract void tesselateBlock(BlockAndTintGetter level, BakedModel model, BlockState state, BlockPos pos, PoseStack poseStack,
            VertexConsumer consumer, boolean checkSides, RandomSource random, long seed, int packedOverlay, ModelData modelData,
            RenderType renderType);

    /**
     * The turn is in the block's model data ({@link TurnedBlockModel}), which renderers get from
     * the model at the block's position. Vanilla code that draws a block with data it didn't ask
     * the model for (a falling block, a block moved by a piston, breaking cracks) gets it here.
     */
    @Inject(method = "tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V",
            at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedModel(BlockAndTintGetter level, BakedModel model, BlockState state, BlockPos pos, PoseStack poseStack,
            VertexConsumer consumer, boolean checkSides, RandomSource random, long seed, int packedOverlay, ModelData modelData,
            RenderType renderType, CallbackInfo ci) {
        if (modelData.has(TurnedBlockModel.DOWN) || modelData.has(TurnedBlockModel.TURNED_OUTSIDE)) {
            return;
        }
        Direction down = TurnedBlockModels.downFor(pos, state);
        if (down == Direction.DOWN) {
            return;
        }
        ci.cancel();
        if (model instanceof TurnedBlockModel) {
            tesselateBlock(level, model, state, pos, poseStack, consumer, checkSides, random, seed, packedOverlay,
                    TurnedBlockModel.turned(modelData, down), renderType);
        } else {
            // A model that isn't wrapped (another mod's own): draw a turned copy of it instead.
            tesselateBlock(level, TurnedBlockModels.turn(model, down), state, pos, poseStack, consumer, checkSides, random, seed,
                    packedOverlay, modelData.derive().with(TurnedBlockModel.TURNED_OUTSIDE, Boolean.TRUE).build(), renderType);
        }
    }

    /**
     * Hidden faces are skipped by comparing a block's side with its neighbor's. A turned block's
     * sides aren't where vanilla thinks, so next to one, only a plain (unturned) solid cube hides
     * a face; otherwise the face is drawn.
     */
    @WrapOperation(method = "*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;shouldRenderFace(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean galaxy$turnedCulling(BlockState state, BlockGetter level, BlockPos pos, Direction direction, BlockPos neighborPos,
            Operation<Boolean> original) {
        BlockState neighborState = level.getBlockState(neighborPos);
        boolean turned = PlanetBlockUp.canTurn(state) && TurnedBlockModels.downFor(pos, state) != Direction.DOWN;
        boolean neighborTurned = PlanetBlockUp.canTurn(neighborState)
                && TurnedBlockModels.downFor(neighborPos, neighborState) != Direction.DOWN;
        if (!turned && !neighborTurned) {
            return original.call(state, level, pos, direction, neighborPos);
        }
        return neighborTurned || !neighborState.isSolidRender(level, neighborPos);
    }
}
