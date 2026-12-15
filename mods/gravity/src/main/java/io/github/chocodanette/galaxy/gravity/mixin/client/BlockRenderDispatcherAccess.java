package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;

/** Vanilla's liquid renderer, used to draw liquids on a planet's side for any renderer. */
@Mixin(BlockRenderDispatcher.class)
public interface BlockRenderDispatcherAccess {
    @Accessor("liquidBlockRenderer")
    LiquidBlockRenderer galaxy$liquidBlockRenderer();
}
