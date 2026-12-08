package io.github.chocodanette.galaxy.gravity.client;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

/**
 * Every block model, wrapped so that a block facing its planet hands out turned parts (see
 * {@link TurnedBlockModels}). The turn is part of the model itself, so whatever draws the
 * world (vanilla, or another mod that replaces vanilla's chunk drawing) gets the turned block
 * by asking the model for its parts at a position, as NeoForge asks every renderer to do.
 */
public final class TurnedBlockModel extends DelegateBlockStateModel {
    private TurnedBlockModel(BlockStateModel delegate) {
        super(delegate);
    }

    /** Wraps every block model once baking is done (models are re-baked on resource reload). */
    public static void wrapAll(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        models.replaceAll((state, model) -> model instanceof TurnedBlockModel ? model : new TurnedBlockModel(model));
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
            List<BlockStateModelPart> parts) {
        delegate.collectParts(level, pos, state, random, parts);
        TurnedBlockModels.turnCollected(parts, pos, state);
    }

    /**
     * Lets renderers reuse geometry: the same as the inner model's for an upright block, and
     * that plus the turn for a turned one.
     */
    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state,
            RandomSource random) {
        Object inner = delegate.createGeometryKey(level, pos, state, random);
        Direction down = TurnedBlockModels.downFor(pos, state);
        if (down == Direction.DOWN || inner == null) {
            return inner;
        }
        return new TurnedKey(inner, down);
    }

    private record TurnedKey(Object inner, Direction down) {
    }
}
