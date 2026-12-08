package io.github.chocodanette.galaxy.gravity.mixin.compat.sodium;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.slf4j.Logger;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * Sodium draws water and lava with its own fluid renderer, which knows nothing of planets, so
 * liquids on a planet's side or underside were drawn with their surface facing world up. For
 * those liquids only, hand the work to vanilla's fluid renderer (which Sodium keeps for modded
 * fluids, and which {@code FluidRendererMixin} turns), writing into Sodium's chunk buffers the
 * same way Sodium does for modded fluids. Everything else stays on Sodium's fast path.
 *
 * Sodium's own types are reached by name, so Gravity Isles needs nothing from Sodium to build,
 * and if a future Sodium changes them this simply turns itself off.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.neoforge.render.FluidRendererImpl", remap = false)
public abstract class SodiumFluidRendererMixin {
    @Unique
    private static final Logger GALAXY$LOG = LogUtils.getLogger();

    @Unique
    private static @Nullable MethodHandle galaxy$forChunkLayer;
    @Unique
    private static @Nullable MethodHandle galaxy$buffersGet;
    @Unique
    private static @Nullable MethodHandle galaxy$fallbackConsumer;
    @Unique
    private static volatile int galaxy$state; // 0 = not looked up, 1 = ready, -1 = unavailable

    @Shadow
    @Final
    private FluidRenderer fluidRenderer;

    @Inject(method = "render", require = 0, at = @At("HEAD"), cancellable = true)
    private void galaxy$turnedLiquid(@Coerce BlockAndTintGetter level, BlockState blockState, FluidState fluidState,
            BlockPos blockPos, BlockPos offset, @Coerce Object collector, @Coerce Object buffers, CallbackInfo ci) {
        GravityWorld world = PlanetFluids.clientWorld();
        if (world == null || PlanetFluids.downAt(world, blockPos) == Direction.DOWN || !galaxy$ready()) {
            return;
        }
        FluidRenderer.Output output = layer -> galaxy$builder(buffers, collector, layer);
        fluidRenderer.tesselate(level, blockPos, output, blockState, fluidState);
        ci.cancel();
    }

    @Unique
    private static VertexConsumer galaxy$builder(Object buffers, Object collector, ChunkSectionLayer layer) {
        try {
            Object material = galaxy$forChunkLayer.invoke(layer);
            Object builder = galaxy$buffersGet.invoke(buffers, material);
            return (VertexConsumer) galaxy$fallbackConsumer.invoke(builder, material, collector);
        } catch (Throwable t) {
            throw new IllegalStateException("Gravity Isles: could not reach Sodium's chunk buffers", t);
        }
    }

    @Unique
    private static boolean galaxy$ready() {
        int state = galaxy$state;
        if (state != 0) {
            return state > 0;
        }
        synchronized (SodiumFluidRendererMixin.class) {
            if (galaxy$state == 0) {
                galaxy$state = galaxy$lookUp() ? 1 : -1;
            }
            return galaxy$state > 0;
        }
    }

    @Unique
    private static boolean galaxy$lookUp() {
        try {
            ClassLoader loader = SodiumFluidRendererMixin.class.getClassLoader();
            String base = "net.caffeinemc.mods.sodium.client.render.chunk.";
            Class<?> material = Class.forName(base + "terrain.material.Material", false, loader);
            Class<?> materials = Class.forName(base + "terrain.material.DefaultMaterials", false, loader);
            Class<?> buffers = Class.forName(base + "compile.ChunkBuildBuffers", false, loader);
            Class<?> builder = Class.forName(base + "compile.buffers.ChunkModelBuilder", false, loader);
            Class<?> collector = Class.forName(base + "translucent_sorting.TranslucentGeometryCollector", false, loader);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            galaxy$forChunkLayer = lookup.findStatic(materials, "forChunkLayer",
                    MethodType.methodType(material, ChunkSectionLayer.class));
            galaxy$buffersGet = lookup.findVirtual(buffers, "get", MethodType.methodType(builder, material));
            galaxy$fallbackConsumer = lookup.findVirtual(builder, "asFallbackVertexConsumer",
                    MethodType.methodType(VertexConsumer.class, material, collector));
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            GALAXY$LOG.warn("Gravity Isles: this Sodium version is not supported for liquids on planet sides; "
                    + "they will be drawn upright", e);
            return false;
        }
    }
}
