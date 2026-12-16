package io.github.chocodanette.galaxy.gravity.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import net.minecraft.util.TriState;

import io.github.chocodanette.galaxy.gravity.GravityWorld;
import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlanetFluids;

/**
 * Draws blocks that face their planet ({@link PlanetBlockUp}) turned: each quad of the
 * block's normal model is rotated around the block's center, and the side a quad is hidden
 * by turns with it, so hidden faces are still skipped. Turned parts are made once and kept.
 */
public final class TurnedBlockModels {
    private static final int CACHE_LIMIT = 8192;
    private static final Map<BlockStateModelPart, BlockStateModelPart[]> PARTS = new ConcurrentHashMap<>();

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

    /** Replaces each part in the list with its turned copy. */
    public static void turnAll(List<BlockStateModelPart> parts, Direction down) {
        if (PARTS.size() > CACHE_LIMIT) {
            PARTS.clear();
        }
        for (int i = 0; i < parts.size(); i++) {
            BlockStateModelPart part = parts.get(i);
            BlockStateModelPart[] turned = PARTS.computeIfAbsent(part, p -> new BlockStateModelPart[6]);
            BlockStateModelPart t = turned[down.ordinal()];
            if (t == null) {
                t = new TurnedPart(part, down);
                turned[down.ordinal()] = t;
            }
            parts.set(i, t);
        }
    }

    static BakedQuad turnQuad(BakedQuad quad, Direction down) {
        Direction face = PlanetBlockUp.turn(down, quad.direction());
        Vector3f[] p = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            p[i] = turnPoint(quad.position(i), down);
        }
        int s = faceOrderShift(p, face);
        net.neoforged.neoforge.client.model.quad.BakedColors colors = quad.bakedColors();
        if (s != 0 && colors instanceof net.neoforged.neoforge.client.model.quad.BakedColors.PerVertex) {
            colors = net.neoforged.neoforge.client.model.quad.BakedColors.of(colors.color(s & 3),
                    colors.color((1 + s) & 3), colors.color((2 + s) & 3), colors.color((3 + s) & 3));
        }
        return new BakedQuad(p[s & 3], p[(1 + s) & 3], p[(2 + s) & 3], p[(3 + s) & 3],
                quad.packedUV(s & 3), quad.packedUV((1 + s) & 3), quad.packedUV((2 + s) & 3), quad.packedUV((3 + s) & 3),
                face, quad.materialInfo(), BakedNormals.UNSPECIFIED, colors);
    }

    /**
     * Smooth lighting in some renderers gives a full face's 4 corners their shading by vertex
     * number: vertex 0 must sit on the corner that vanilla's face layout ({@link FaceInfo}) names
     * first for that side. Turning moves the corners, so the vertices are shifted round (same
     * winding) until they match again; otherwise a cell is shaded with its neighbors' corners
     * (dark squares on grass next to a step). Returns how far to shift.
     */
    private static int faceOrderShift(Vector3f[] p, Direction face) {
        Vector3f min = new Vector3f(Float.MAX_VALUE);
        Vector3f max = new Vector3f(-Float.MAX_VALUE);
        for (Vector3f v : p) {
            min.min(v);
            max.max(v);
        }
        FaceInfo info = FaceInfo.fromFacing(face);
        int best = 0;
        int bestScore = -1;
        for (int shift = 0; shift < 4; shift++) {
            int score = 0;
            for (int i = 0; i < 4; i++) {
                FaceInfo.VertexInfo corner = info.getVertexInfo(i);
                Vector3f v = p[(i + shift) & 3];
                score += near(v.x(), corner.xFace().select(min, max)) ? 1 : 0;
                score += near(v.y(), corner.yFace().select(min, max)) ? 1 : 0;
                score += near(v.z(), corner.zFace().select(min, max)) ? 1 : 0;
            }
            if (score > bestScore) {
                bestScore = score;
                best = shift;
            }
        }
        return best;
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 1.0E-4F;
    }

    private static Vector3f turnPoint(org.joml.Vector3fc p, Direction down) {
        float[] t = PlanetFluids.turn(down, p.x() - 0.5F, p.y() - 0.5F, p.z() - 0.5F);
        return new Vector3f(t[0] + 0.5F, t[1] + 0.5F, t[2] + 0.5F);
    }

    /** One part of a model, turned. */
    private static final class TurnedPart implements BlockStateModelPart {
        private final BlockStateModelPart part;
        private final Map<Direction, List<BakedQuad>> culled = new EnumMap<>(Direction.class);
        private final List<BakedQuad> unculled;

        TurnedPart(BlockStateModelPart part, Direction down) {
            this.part = part;
            for (Direction world : Direction.values()) {
                Direction upright = PlanetBlockUp.unturn(down, world);
                culled.put(world, turnList(part.getQuads(upright), down));
            }
            this.unculled = turnList(part.getQuads(null), down);
        }

        private static List<BakedQuad> turnList(List<BakedQuad> quads, Direction down) {
            List<BakedQuad> out = new ArrayList<>(quads.size());
            for (BakedQuad quad : quads) {
                out.add(turnQuad(quad, down));
            }
            return List.copyOf(out);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? unculled : culled.get(direction);
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return part.useAmbientOcclusion();
        }

        @Override
        public TriState ambientOcclusion() {
            return part.ambientOcclusion();
        }

        @Override
        public net.minecraft.client.resources.model.sprite.Material.Baked particleMaterial() {
            return part.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return part.materialFlags();
        }
    }
}
