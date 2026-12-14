package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;

import io.github.chocodanette.galaxy.gravity.client.OpenedBlock;

/** Remembers the block you right-click, whose screen may open next (see {@link OpenedBlock}). */
@Mixin(MultiPlayerGameMode.class)
public abstract class OpenedBlockMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void galaxy$remember(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir) {
        OpenedBlock.used(hit.getBlockPos());
    }
}
