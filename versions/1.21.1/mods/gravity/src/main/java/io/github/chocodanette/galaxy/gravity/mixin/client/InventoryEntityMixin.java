package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import io.github.chocodanette.galaxy.gravity.client.TiltedEntityRendering;

/** Players and mobs drawn in a menu (the inventory) stand upright, whatever planet face they're on. */
@Mixin(InventoryScreen.class)
public abstract class InventoryEntityMixin {
    @Inject(method = "renderEntityInInventory", at = @At("HEAD"))
    private static void galaxy$uprightStart(CallbackInfo ci) {
        TiltedEntityRendering.drawingInMenu(true);
    }

    @Inject(method = "renderEntityInInventory", at = @At("RETURN"))
    private static void galaxy$uprightEnd(CallbackInfo ci) {
        TiltedEntityRendering.drawingInMenu(false);
    }
}
