package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.BlockOffsets;
import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * A plant facing its planet hands out its random nudge (flowers, grass) turned with it, so
 * whatever draws it, vanilla or another renderer, puts it where its outline is. Not while its
 * shape is being made (that is turned whole, see {@link BlockOffsets}), and not on the
 * single-player server thread, which has no use for it.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockOffsetMixin {
    @Shadow
    protected abstract BlockState asState();

    @Inject(method = "getOffset", at = @At("RETURN"), cancellable = true)
    private void galaxy$turnedOffset(BlockPos pos, CallbackInfoReturnable<Vec3> cir) {
        Vec3 offset = cir.getReturnValue();
        if (offset == Vec3.ZERO || BlockOffsets.makingShape()) {
            return;
        }
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null && server.isSameThread()) {
            return;
        }
        Vec3 turned = TurnedBlockModels.turnOffset(asState(), pos, offset);
        if (turned != offset) {
            cir.setReturnValue(turned);
        }
    }
}
