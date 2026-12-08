package io.github.chocodanette.galaxy.gravity.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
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

    /** Turns the parts a model just collected for the block at {@code pos}, if it hangs some other way. */
    public static void turnCollected(List<BlockStateModelPart> parts, net.minecraft.core.BlockPos pos, BlockState state) {
        if (parts.isEmpty()) {
            return;
        }
        Direction down = downFor(pos, state);
        if (down != Direction.DOWN) {
            turnAll(parts, down);
        }
    }

    /** A turned plant's random nudge (flowers, grass) is turned with it, like its outline is. */
    public static Vec3 turnOffset(BlockState state, net.minecraft.core.BlockPos pos, Vec3 offset) {
        if (offset == Vec3.ZERO || !state.hasOffsetFunction()) {
            return offset;
        }
        Direction down = downFor(pos, state);
        if (down == Direction.DOWN) {
            return offset;
        }
        float[] t = PlanetFluids.turn(down, (float) offset.x, (float) offset.y, (float) offset.z);
        return new Vec3(t[0], t[1], t[2]);
    }

    /**
     * Whether a block's side next to a turned block (or a turned block's side) is drawn, or null
     * when neither is turned and the renderer's own check applies. A turned block's sides aren't
     * where the renderer thinks, so only a plain (unturned) solid cube hides a face there.
     */
    public static @Nullable Boolean turnedSideVisible(net.minecraft.core.BlockPos pos, BlockState state,
            BlockState neighborState, Direction direction) {
        boolean turned = PlanetBlockUp.canTurn(state) && downFor(pos, state) != Direction.DOWN;
        boolean neighborTurned = PlanetBlockUp.canTurn(neighborState)
                && downFor(pos.relative(direction), neighborState) != Direction.DOWN;
        if (!turned && !neighborTurned) {
            return null;
        }
        return neighborTurned || !neighborState.isSolidRender();
    }

    static BakedQuad turnQuad(BakedQuad quad, Direction down) {
        return new BakedQuad(turnPoint(quad.position0(), down), turnPoint(quad.position1(), down),
                turnPoint(quad.position2(), down), turnPoint(quad.position3(), down),
                quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(),
                PlanetBlockUp.turn(down, quad.direction()), quad.materialInfo(),
                BakedNormals.UNSPECIFIED, quad.bakedColors());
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
