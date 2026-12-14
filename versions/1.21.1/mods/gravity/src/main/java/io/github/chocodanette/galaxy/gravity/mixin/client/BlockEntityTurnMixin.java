package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * Chests, signs, beds, banners, skulls and other blocks drawn by their own renderer (not a
 * block model) are turned like their block: the whole drawing is turned around the block's
 * center.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityTurnMixin {
    @WrapOperation(method = "setupAndRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
    private static <T extends BlockEntity> void galaxy$turned(BlockEntityRenderer<T> renderer, T blockEntity, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        var level = Minecraft.getInstance().level;
        Direction down = Direction.DOWN;
        if (level != null) {
            BlockState block = level.getBlockState(blockEntity.getBlockPos());
            if (PlanetBlockUp.canTurn(block)) {
                down = TurnedBlockModels.downFor(blockEntity.getBlockPos(), block);
            }
        }
        if (down == Direction.DOWN) {
            original.call(renderer, blockEntity, partialTick, poseStack, buffers, light, overlay);
            return;
        }
        poseStack.pushPose();
        poseStack.rotateAround(galaxy$rotation(down), 0.5F, 0.5F, 0.5F);
        try {
            original.call(renderer, blockEntity, partialTick, poseStack, buffers, light, overlay);
        } finally {
            poseStack.popPose();
        }
    }

    /** The turn of a block whose down is {@code down}, as a rotation. */
    @org.spongepowered.asm.mixin.Unique
    private static Quaternionf galaxy$rotation(Direction down) {
        float[] x = PlanetFluids.turn(down, 1F, 0F, 0F);
        float[] y = PlanetFluids.turn(down, 0F, 1F, 0F);
        float[] z = PlanetFluids.turn(down, 0F, 0F, 1F);
        Matrix3f m = new Matrix3f(x[0], x[1], x[2], y[0], y[1], y[2], z[0], z[1], z[2]);
        return new Quaternionf().setFromNormalized(m);
    }
}
