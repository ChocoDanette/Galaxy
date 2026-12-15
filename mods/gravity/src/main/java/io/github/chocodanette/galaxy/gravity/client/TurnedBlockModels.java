package io.github.chocodanette.galaxy.gravity.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * Draws blocks that face their planet ({@link PlanetBlockUp}) turned: each quad of the
 * block's normal model is rotated around the block's center, and the side a quad is hidden
 * by turns with it, so hidden faces are still skipped. Turned quads are made once and kept.
 */
public final class TurnedBlockModels {
    private static final int CACHE_LIMIT = 65536;

    private TurnedBlockModels() {
    }

    /** Which way a block drawn here should hang, or DOWN to draw it as usual. */
    public static Direction downFor(net.minecraft.core.BlockPos pos, BlockState state) {
        if (!PlanetBlockUp.canTurn(state)) {
            return Direction.DOWN;
        }
        Direction chosen = io.github.chocodanette.galaxy.gravity.BlockFacings.get(
                net.minecraft.client.Minecraft.getInstance().level, pos);
        if (chosen != null) {
            return chosen;
        }
        if (!state.is(PlanetBlockUp.FACES_PLANET)) {
            return Direction.DOWN;
        }
        GravityWorld world = PlanetFluids.clientWorld();
        return world == null ? Direction.DOWN : PlanetFluids.downAt(world, pos);
    }

    /** A plant's random nudge (flowers, grass, bamboo), turned with a block drawn here. */
    public static net.minecraft.world.phys.Vec3 turnOffset(BlockState state, net.minecraft.core.BlockPos pos,
            net.minecraft.world.phys.Vec3 offset) {
        if (offset == net.minecraft.world.phys.Vec3.ZERO) {
            return offset;
        }
        Direction down = downFor(pos, state);
        if (down == Direction.DOWN) {
            return offset;
        }
        float[] t = PlanetFluids.turn(down, (float) offset.x, (float) offset.y, (float) offset.z);
        return new net.minecraft.world.phys.Vec3(t[0], t[1], t[2]);
    }

    /** The model drawn turned so its "down" is {@code down}. */
    public static BakedModel turn(BakedModel model, Direction down) {
        return model instanceof TurnedModel ? model : new TurnedModel(model, down);
    }

    /** A quad turned around the block's center. Turned quads are made once and kept. */
    static BakedQuad turnQuad(BakedQuad quad, Direction down) {
        if (QUADS.size() > CACHE_LIMIT) {
            QUADS.clear();
        }
        BakedQuad[] turned = QUADS.computeIfAbsent(quad, q -> new BakedQuad[6]);
        BakedQuad t = turned[down.ordinal()];
        if (t == null) {
            int[] vertices = quad.getVertices().clone();
            for (int i = 0; i < 4; i++) {
                int at = i * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
                float[] p = PlanetFluids.turn(down, Float.intBitsToFloat(vertices[at]) - 0.5F,
                        Float.intBitsToFloat(vertices[at + 1]) - 0.5F, Float.intBitsToFloat(vertices[at + 2]) - 0.5F);
                vertices[at] = Float.floatToRawIntBits(p[0] + 0.5F);
                vertices[at + 1] = Float.floatToRawIntBits(p[1] + 0.5F);
                vertices[at + 2] = Float.floatToRawIntBits(p[2] + 0.5F);
                int n = i * IQuadTransformer.STRIDE + IQuadTransformer.NORMAL;
                int packed = vertices[n];
                if ((packed & 0x00FFFFFF) != 0) {
                    float[] normal = PlanetFluids.turn(down, (byte) (packed & 0xFF) / 127.0F,
                            (byte) ((packed >> 8) & 0xFF) / 127.0F, (byte) ((packed >> 16) & 0xFF) / 127.0F);
                    vertices[n] = ((byte) (normal[0] * 127.0F) & 0xFF) | (((byte) (normal[1] * 127.0F) & 0xFF) << 8)
                            | (((byte) (normal[2] * 127.0F) & 0xFF) << 16) | (packed & 0xFF000000);
                }
            }
            Direction face = PlanetBlockUp.turn(down, quad.getDirection());
            vertices = inFaceOrder(vertices, face);
            t = new BakedQuad(vertices, quad.getTintIndex(), face, quad.getSprite(),
                    quad.isShade(), quad.hasAmbientOcclusion());
            turned[down.ordinal()] = t;
        }
        return t;
    }

    /**
     * Smooth lighting gives a quad's 4 corners their shading by vertex number: vertex 0 must sit
     * on the corner that vanilla's face layout ({@link FaceInfo}) names first for that side.
     * Turning moves the corners, so the vertices are shifted round (same winding) until they
     * match again; otherwise a cell is shaded with its neighbors' corners (dark patches).
     */
    private static int[] inFaceOrder(int[] vertices, Direction face) {
        float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
        float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        float[][] p = new float[4][3];
        for (int i = 0; i < 4; i++) {
            int at = i * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
            for (int a = 0; a < 3; a++) {
                p[i][a] = Float.intBitsToFloat(vertices[at + a]);
                min[a] = Math.min(min[a], p[i][a]);
                max[a] = Math.max(max[a], p[i][a]);
            }
        }
        FaceInfo info = FaceInfo.fromFacing(face);
        int best = 0;
        int bestScore = -1;
        for (int shift = 0; shift < 4; shift++) {
            int score = 0;
            for (int i = 0; i < 4; i++) {
                FaceInfo.VertexInfo corner = info.getVertexInfo(i);
                float[] v = p[(i + shift) & 3];
                score += near(v[0], corner.xFace == FaceInfo.Constants.MAX_X ? max[0] : min[0]) ? 1 : 0;
                score += near(v[1], corner.yFace == FaceInfo.Constants.MAX_Y ? max[1] : min[1]) ? 1 : 0;
                score += near(v[2], corner.zFace == FaceInfo.Constants.MAX_Z ? max[2] : min[2]) ? 1 : 0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = shift;
            }
        }
        if (best == 0) {
            return vertices;
        }
        int stride = IQuadTransformer.STRIDE;
        int[] out = new int[vertices.length];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(vertices, ((i + best) & 3) * stride, out, i * stride, stride);
        }
        return out;
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 1.0E-4F;
    }

    private static final Map<BakedQuad, BakedQuad[]> QUADS = new ConcurrentHashMap<>();

    private static List<BakedQuad> turnList(List<BakedQuad> quads, Direction down) {
        if (quads.isEmpty()) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            out.add(turnQuad(quad, down));
        }
        return out;
    }

    /**
     * A model, turned. The quads hidden by a side of the world are the upright model's quads
     * for the side that turned into it, so hidden faces are still skipped.
     */
    private static final class TurnedModel extends BakedModelWrapper<BakedModel> {
        private final Direction down;

        TurnedModel(BakedModel model, Direction down) {
            super(model);
            this.down = down;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return turnList(originalModel.getQuads(state, side == null ? null : PlanetBlockUp.unturn(down, side), rand), down);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
                @Nullable RenderType renderType) {
            return turnList(originalModel.getQuads(state, side == null ? null : PlanetBlockUp.unturn(down, side), rand, data,
                    renderType), down);
        }
    }
}
