package io.github.chocodanette.galaxy.gravity.client;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;

/**
 * Every block model, wrapped so that a block facing its planet hands out turned quads (see
 * {@link TurnedBlockModels}). On Minecraft 1.21.1 a model's quads are asked for without a
 * position, so the turn travels in the block's model data: every renderer first asks the
 * model for its data at the block's position ({@code getModelData}, as NeoForge asks every
 * renderer to do), and that data then says which way the quads turn. Whatever draws the world
 * (vanilla, or another mod that replaces vanilla's chunk drawing) gets the turned block.
 */
public final class TurnedBlockModel extends BakedModelWrapper<BakedModel> {
    /** Which way a block drawn with this data hangs (absent: upright). */
    public static final ModelProperty<Direction> DOWN = new ModelProperty<>();

    /** Set while a model that isn't wrapped is drawn turned by other means (ModelBlockRendererMixin). */
    public static final ModelProperty<Boolean> TURNED_OUTSIDE = new ModelProperty<>();

    private TurnedBlockModel(BakedModel model) {
        super(model);
    }

    /** Wraps every block model once baking is done (models are re-baked on resource reload). */
    public static void wrapAll(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        models.replaceAll((id, model) -> !isBlockModel(id) || model instanceof TurnedBlockModel ? model
                : new TurnedBlockModel(model));
    }

    /** Block state models; not item models ("inventory") or NeoForge's standalone models. */
    private static boolean isBlockModel(ModelResourceLocation id) {
        return !id.variant().equals(ModelResourceLocation.INVENTORY_VARIANT)
                && !id.variant().equals(ModelResourceLocation.STANDALONE_VARIANT);
    }

    /** The model data that draws {@code model} turned so its down is {@code down}. */
    public static ModelData turned(ModelData data, Direction down) {
        return data.derive().with(DOWN, down).build();
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        ModelData data = originalModel.getModelData(level, pos, state, modelData);
        Direction down = TurnedBlockModels.downFor(pos, state);
        return down == Direction.DOWN ? data : turned(data, down);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        Direction down = data.get(DOWN);
        if (down == null || down == Direction.DOWN) {
            return originalModel.getQuads(state, side, rand, data, renderType);
        }
        return TurnedBlockModels.turnList(originalModel.getQuads(state, side == null ? null : PlanetBlockUp.unturn(down, side),
                rand, data, renderType), down);
    }
}
