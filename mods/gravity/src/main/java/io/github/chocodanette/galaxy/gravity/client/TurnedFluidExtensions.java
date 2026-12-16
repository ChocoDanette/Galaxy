package io.github.chocodanette.galaxy.gravity.client;

import org.joml.Vector3f;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.mixin.client.BlockRenderDispatcherAccess;

/**
 * Liquids on a planet's side or underside are drawn with their surface facing the planet's sky.
 *
 * Every liquid's client extensions are wrapped in this, which answers NeoForge's
 * {@code renderFluid}: the hook every chunk renderer (vanilla, or another mod's) calls before
 * drawing a liquid. For a liquid that falls some other way than world down, it draws it with
 * vanilla's liquid renderer, which {@code FluidRendererMixin} turns; anything else is left to the
 * renderer as usual. Everything else is passed on to the liquid's own extensions unchanged.
 */
public final class TurnedFluidExtensions implements IClientFluidTypeExtensions {
    private final IClientFluidTypeExtensions inner;

    private TurnedFluidExtensions(IClientFluidTypeExtensions inner) {
        this.inner = inner;
    }

    public static IClientFluidTypeExtensions wrap(IClientFluidTypeExtensions extensions) {
        return extensions instanceof TurnedFluidExtensions ? extensions : new TurnedFluidExtensions(extensions);
    }

    @Override
    public boolean renderFluid(FluidState fluidState, BlockAndTintGetter getter, BlockPos pos, VertexConsumer vertexConsumer,
            BlockState blockState) {
        if (inner.renderFluid(fluidState, getter, pos, vertexConsumer, blockState)) {
            // A mod's own liquid drawing comes first; it can't be turned from here.
            return true;
        }
        GravityWorld world = PlanetFluids.clientWorld();
        if (world == null || PlanetFluids.downAt(world, pos) == Direction.DOWN) {
            return false;
        }
        ((BlockRenderDispatcherAccess) Minecraft.getInstance().getBlockRenderer()).galaxy$liquidBlockRenderer()
                .tesselate(getter, pos, vertexConsumer, blockState, fluidState);
        return true;
    }

    @Override
    public int getTintColor() {
        return inner.getTintColor();
    }

    @Override
    public ResourceLocation getStillTexture() {
        return inner.getStillTexture();
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return inner.getFlowingTexture();
    }

    @Override
    public ResourceLocation getOverlayTexture() {
        return inner.getOverlayTexture();
    }

    @Override
    public ResourceLocation getRenderOverlayTexture(Minecraft mc) {
        return inner.getRenderOverlayTexture(mc);
    }

    @Override
    public void renderOverlay(Minecraft mc, PoseStack poseStack) {
        inner.renderOverlay(mc, poseStack);
    }

    @Override
    public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
            float darkenWorldAmount, Vector3f fluidFogColor) {
        return inner.modifyFogColor(camera, partialTick, level, renderDistance, darkenWorldAmount, fluidFogColor);
    }

    @Override
    public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick,
            float nearDistance, float farDistance, FogShape shape) {
        inner.modifyFogRender(camera, mode, renderDistance, partialTick, nearDistance, farDistance, shape);
    }

    @Override
    public ResourceLocation getStillTexture(FluidState state, BlockAndTintGetter getter, BlockPos pos) {
        return inner.getStillTexture(state, getter, pos);
    }

    @Override
    public ResourceLocation getFlowingTexture(FluidState state, BlockAndTintGetter getter, BlockPos pos) {
        return inner.getFlowingTexture(state, getter, pos);
    }

    @Override
    public ResourceLocation getOverlayTexture(FluidState state, BlockAndTintGetter getter, BlockPos pos) {
        return inner.getOverlayTexture(state, getter, pos);
    }

    @Override
    public int getTintColor(FluidState state, BlockAndTintGetter getter, BlockPos pos) {
        return inner.getTintColor(state, getter, pos);
    }

    @Override
    public int getTintColor(FluidStack stack) {
        return inner.getTintColor(stack);
    }

    @Override
    public ResourceLocation getStillTexture(FluidStack stack) {
        return inner.getStillTexture(stack);
    }

    @Override
    public ResourceLocation getFlowingTexture(FluidStack stack) {
        return inner.getFlowingTexture(stack);
    }

    @Override
    public ResourceLocation getOverlayTexture(FluidStack stack) {
        return inner.getOverlayTexture(stack);
    }
}
