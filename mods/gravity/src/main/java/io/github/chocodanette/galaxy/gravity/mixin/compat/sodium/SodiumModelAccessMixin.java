package io.github.chocodanette.galaxy.gravity.mixin.compat.sodium;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * Sodium builds chunk meshes with its own block renderer instead of vanilla's, so the turn in
 * {@code ModelBlockRendererMixin} never runs there. Sodium collects a block's model parts here;
 * turn them the same way, so blocks facing their planet are drawn turned with Sodium too.
 * Only applies when Sodium is installed.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.neoforge.model.NeoForgeModelAccess", remap = false)
public abstract class SodiumModelAccessMixin {
    @WrapOperation(method = "collectPartsOf", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;collectParts(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;Ljava/util/List;)V"))
    private void galaxy$turnedParts(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state,
            RandomSource random, List<BlockStateModelPart> parts, Operation<Void> original) {
        original.call(model, level, pos, state, random, parts);
        TurnedBlockModels.turnCollected(parts, pos, state);
    }
}
