package io.github.chocodanette.galaxy.gravity.client;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.fluid.CustomFluidRenderer;

import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * Liquids on a planet's side or underside are drawn with their surface facing the planet's sky.
 *
 * Every liquid's model gets this as its NeoForge custom fluid renderer: the hook every chunk
 * renderer (vanilla, or another mod's) calls before drawing a liquid. For a liquid that falls
 * some other way than world down, it draws it with the vanilla fluid renderer it is handed,
 * which {@code FluidRendererMixin} turns; anything else is left to the renderer as usual.
 */
public final class TurnedFluidRenderer implements CustomFluidRenderer {
    private final @Nullable CustomFluidRenderer inner;

    private TurnedFluidRenderer(@Nullable CustomFluidRenderer inner) {
        this.inner = inner;
    }

    /** Gives every liquid model the turned renderer, keeping one model shared by still and flowing. */
    public static Map<Fluid, FluidModel> wrapAll(Map<Fluid, FluidModel> models) {
        Map<FluidModel, FluidModel> done = new IdentityHashMap<>();
        Map<Fluid, FluidModel> out = new LinkedHashMap<>();
        models.forEach((fluid, model) -> out.put(fluid, done.computeIfAbsent(model, TurnedFluidRenderer::wrap)));
        return out;
    }

    private static FluidModel wrap(FluidModel model) {
        if (model.customRenderer() instanceof TurnedFluidRenderer) {
            return model;
        }
        return new FluidModel(model.layer(), model.stillMaterial(), model.flowingMaterial(), model.overlayMaterial(),
                model.fluidTintSource(), new TurnedFluidRenderer(model.customRenderer()));
    }

    @Override
    public boolean renderFluid(FluidRenderer fluidRenderer, FluidState fluidState, BlockAndTintGetter getter, BlockPos pos,
            FluidRenderer.Output output, BlockState blockState) {
        if (inner != null) {
            // A mod's own liquid drawing comes first; it can't be turned from here.
            return inner.renderFluid(fluidRenderer, fluidState, getter, pos, output, blockState);
        }
        GravityWorld world = PlanetFluids.clientWorld();
        if (world == null || PlanetFluids.downAt(world, pos) == Direction.DOWN) {
            return false;
        }
        fluidRenderer.tesselate(getter, pos, output, blockState, fluidState);
        return true;
    }
}
