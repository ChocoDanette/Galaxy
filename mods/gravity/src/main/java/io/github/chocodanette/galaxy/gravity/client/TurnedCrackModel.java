package io.github.chocodanette.galaxy.gravity.client;

// Minecraft 26.1 only: the cracks on a block being broken are drawn later, from the model alone
// (no level or position). This model remembers the real block and hands out its parts turned
// like the block itself (see BreakingOverlayMixin). Later versions turn the parts directly.
//? if <26.2 {
/*import java.util.List;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

public record TurnedCrackModel(BlockStateModel model, BlockAndTintGetter level, BlockPos pos, BlockState state,
        Direction down) implements BlockStateModel {
    @Override
    @SuppressWarnings("deprecation")
    public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
        collectParts(level, pos, state, random, output);
    }

    @Override
    public void collectParts(BlockAndTintGetter ignoredLevel, BlockPos ignoredPos, BlockState ignoredState,
            RandomSource random, List<BlockStateModelPart> output) {
        int start = output.size();
        model.collectParts(level, pos, state, random, output);
        if (output.size() > start) {
            TurnedBlockModels.turnAll(output.subList(start, output.size()), down);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public Material.Baked particleMaterial() {
        return model.particleMaterial();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int materialFlags() {
        return model.materialFlags();
    }
}
*///?}
