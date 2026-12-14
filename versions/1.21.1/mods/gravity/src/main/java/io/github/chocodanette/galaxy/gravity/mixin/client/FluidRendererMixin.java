package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.client.TurnedFluidView;

/**
 * Draws water and lava with their surface facing the planet's sky. For a liquid that falls
 * some other way than world down, vanilla draws it upright from a turned view of its
 * neighbors ({@link TurnedFluidView}), and every corner it outputs is turned back.
 *
 * Sections are built on several threads at once, so the turn in progress is per thread.
 */
@Mixin(LiquidBlockRenderer.class)
public abstract class FluidRendererMixin {
    @Unique
    private static final ThreadLocal<TurnedFluidView> GALAXY$TURN = new ThreadLocal<>();

    @Shadow
    public abstract void tesselate(BlockAndTintGetter level, BlockPos pos, VertexConsumer output,
            BlockState blockState, FluidState fluidState);

    @Inject(method = "tesselate", at = @At("HEAD"), cancellable = true)
    private void galaxy$turnLiquid(BlockAndTintGetter level, BlockPos pos, VertexConsumer output,
            BlockState blockState, FluidState fluidState, CallbackInfo ci) {
        if (GALAXY$TURN.get() != null) {
            return;
        }
        GravityWorld world = PlanetFluids.clientWorld();
        if (world == null) {
            return;
        }
        Direction down = PlanetFluids.downAt(world, pos);
        if (down == Direction.DOWN) {
            return;
        }
        ci.cancel();
        TurnedFluidView view = new TurnedFluidView(level, pos, down);
        GALAXY$TURN.set(view);
        try {
            tesselate(view, pos, output, blockState, fluidState);
        } finally {
            GALAXY$TURN.remove();
        }
    }

    // 1.21.1 has two vertex methods: with and without alpha.
    @Inject(method = "vertex(Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFFI)V", at = @At("HEAD"), cancellable = true)
    private void galaxy$turnVertexAlpha(VertexConsumer builder, float x, float y, float z, float r, float g, float b, float alpha,
            float u, float v, int lightCoords, CallbackInfo ci) {
        galaxy$vertex(builder, x, y, z, r, g, b, alpha, u, v, lightCoords, ci);
    }

    @Inject(method = "vertex(Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFI)V", at = @At("HEAD"), cancellable = true)
    private void galaxy$turnVertex(VertexConsumer builder, float x, float y, float z, float r, float g, float b,
            float u, float v, int lightCoords, CallbackInfo ci) {
        galaxy$vertex(builder, x, y, z, r, g, b, 1.0F, u, v, lightCoords, ci);
    }

    @Unique
    private static void galaxy$vertex(VertexConsumer builder, float x, float y, float z, float r, float g, float b, float alpha,
            float u, float v, int lightCoords, CallbackInfo ci) {
        TurnedFluidView view = GALAXY$TURN.get();
        if (view == null) {
            return;
        }
        ci.cancel();
        float[] p = view.turnCorner(x, y, z);
        float[] n = view.normal();
        builder.addVertex(p[0], p[1], p[2]).setColor(r, g, b, alpha).setUv(u, v).setLight(lightCoords).setNormal(n[0], n[1], n[2]);
    }
}
