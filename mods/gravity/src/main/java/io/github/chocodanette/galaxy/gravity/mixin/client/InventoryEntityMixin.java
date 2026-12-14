package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=26.4 {
/*import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
*///?} else {
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.LivingEntity;
//?}

import io.github.chocodanette.galaxy.gravity.client.TiltedEntityRendering;

/** The player shown in the inventory stands upright, even while standing on a planet's side. */
//? if >=26.4 {
/*// Minecraft 26.4: the inventory's player picture moved to EntityPortraitWidget.
@Mixin(EntityPortraitWidget.class)
public abstract class InventoryEntityMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
            at = @At("RETURN"))
    private static void galaxy$upright(Entity entity, CallbackInfoReturnable<EntityRenderState> cir) {
*///?} else {
@Mixin(InventoryScreen.class)
public abstract class InventoryEntityMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
            at = @At("RETURN"))
    private static void galaxy$upright(LivingEntity entity, CallbackInfoReturnable<EntityRenderState> cir) {
//?}
        TiltedEntityRendering.drawUpright(cir.getReturnValue());
    }
}
