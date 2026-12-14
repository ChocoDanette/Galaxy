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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/** Blocks that face their planet are drawn turned (see {@link TurnedBlockModels}). */
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
    @Shadow
    public abstract void tesselateBlock(BlockAndTintGetter level, BakedModel model, BlockState state, BlockPos pos, PoseStack poseStack,
            VertexConsumer consumer, boolean checkSides, RandomSource random, long seed, int packedOverlay, ModelData modelData,
            RenderType renderType);

    // 1.21.1: a block is one BakedModel; draw a turned copy of it instead.
    @Inject(method = "tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V",
            at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedModel(BlockAndTintGetter level, BakedModel model, BlockState state, BlockPos pos, PoseStack poseStack,
            VertexConsumer consumer, boolean checkSides, RandomSource random, long seed, int packedOverlay, ModelData modelData,
            RenderType renderType, CallbackInfo ci) {
        Direction down = TurnedBlockModels.downFor(pos, state);
        BakedModel turned = down == Direction.DOWN ? model : TurnedBlockModels.turn(model, down);
        if (turned != model) {
            ci.cancel();
            tesselateBlock(level, turned, state, pos, poseStack, consumer, checkSides, random, seed, packedOverlay, modelData, renderType);
        }
    }

    /** A turned plant's random nudge (flowers, grass) is turned with it, like its outline is. */
    @WrapOperation(method = "tesselateBlock(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;JILnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V",
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getOffset(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 galaxy$turnedOffset(BlockState state, BlockGetter level, BlockPos pos, Operation<Vec3> original) {
        return TurnedBlockModels.turnOffset(state, pos, original.call(state, level, pos));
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
