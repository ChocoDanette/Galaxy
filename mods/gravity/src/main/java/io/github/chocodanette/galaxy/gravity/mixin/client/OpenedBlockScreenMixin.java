package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import io.github.chocodanette.galaxy.gravity.client.OpenedBlock;

/** A block's screen is drawn in the block's own frame (see {@link OpenedBlock}). */
@Mixin(Screen.class)
public abstract class OpenedBlockScreenMixin {
    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    //? if >=26.4 {
    /*private void galaxy$drawInBlockFrame(GuiGraphicsExtractor graphics, Operation<Void> original) {
        Object entered = (Object) this instanceof AbstractContainerScreen<?> ? OpenedBlock.enter() : null;
        try {
            original.call(graphics);
    *///?} else {
    private void galaxy$drawInBlockFrame(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a,
            Operation<Void> original) {
        Object entered = (Object) this instanceof AbstractContainerScreen<?> ? OpenedBlock.enter() : null;
        try {
            original.call(graphics, mouseX, mouseY, a);
    //?}
        } finally {
            OpenedBlock.leave(entered);
        }
    }

}
