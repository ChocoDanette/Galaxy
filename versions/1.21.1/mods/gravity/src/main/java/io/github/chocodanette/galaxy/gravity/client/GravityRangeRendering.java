package io.github.chocodanette.galaxy.gravity.client;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import io.github.chocodanette.galaxy.gravity.ClientPlanets;
import io.github.chocodanette.galaxy.gravity.GalaxyGravity;
import io.github.chocodanette.galaxy.gravity.GravityConfig;
import io.github.chocodanette.galaxy.gravity.GravityField;

/**
 * Draws a see-through light blue bubble around each planet, showing how far its gravity reaches.
 * Two looks, picked in Options, Video Settings ({@link GravityConfig#BUBBLES}):
 * <ul>
 * <li>Fast: a plain shell of one see-through color.</li>
 * <li>Fancy: nearly clear where you look straight through it, with a soft glow where you look
 * along its edge (like a planet's atmosphere), a slow shimmer drifting over it and a gentle
 * breathing. Bubbles fade out with distance instead of popping.</li>
 * </ul>
 *
 * Every player draws the bubbles from their own copy of the planets, so everyone sees the
 * same thing. The server decides whether they are shown (/galaxy planet ranges show|hide).
 */
@EventBusSubscriber(modid = GalaxyGravity.MODID, value = Dist.CLIENT)
public final class GravityRangeRendering {
    /** Light blue, mostly transparent (alpha 0x26 of 0xFF). */
    private static final int COLOR = 0x2680D0FF;
    /** Bubbles further than this from the camera (beyond their own size) are skipped. */
    private static final double DRAW_DISTANCE = 256.0;
    /** Rings from pole to pole, and slices around; more is rounder but slower. */
    private static final int RINGS = 24;
    private static final int SLICES = 48;

    private static final float[] SIN_RING = new float[RINGS + 1];
    private static final float[] COS_RING = new float[RINGS + 1];
    private static final float[] SIN_SLICE = new float[SLICES + 1];
    private static final float[] COS_SLICE = new float[SLICES + 1];

    static {
        for (int i = 0; i <= RINGS; i++) {
            float angle = (float) Math.PI * i / RINGS;
            SIN_RING[i] = Mth.sin(angle);
            COS_RING[i] = Mth.cos(angle);
        }
        for (int j = 0; j <= SLICES; j++) {
            float angle = (float) (Math.PI * 2) * j / SLICES;
            SIN_SLICE[j] = Mth.sin(angle);
            COS_SLICE[j] = Mth.cos(angle);
        }
    }

    private GravityRangeRendering() {
    }

    // 1.21.1: drawn after see-through blocks (26.x: submitted as custom geometry).
    @SubscribeEvent
    static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !ClientPlanets.showRanges()) {
            return;
        }
        List<GravityField> fields = ClientPlanets.fields();
        if (fields.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack poseStack = event.getPoseStack();
        boolean fancy = GravityConfig.BUBBLES.get() == GravityConfig.Bubbles.FANCY;
        float seconds = (System.nanoTime() % 3_600_000_000_000L) / 1.0e9F;
        for (GravityField field : fields) {
            double range = field.range();
            Vec3 offset = field.center().subtract(camera);
            double past = offset.length() - range * 1.8;
            if (past > DRAW_DISTANCE) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(offset.x, offset.y, offset.z);
            float[] reach = reachOf(field);
            if (fancy) {
                // Fade out over the last quarter of the draw distance.
                float fade = (float) Mth.clamp((DRAW_DISTANCE - past) / (DRAW_DISTANCE * 0.25), 0.0, 1.0);
                Vec3 eye = offset.reverse();
                drawFancyBubble(poseStack.last(), buffers.getBuffer(RenderType.debugQuads()), reach, eye, seconds, fade);
            } else {
                drawBubble(poseStack.last(), buffers.getBuffer(RenderType.debugQuads()), reach);
            }
            poseStack.popPose();
        }
        buffers.endBatch(RenderType.debugQuads());
    }

    private static final Map<GravityField, float[]> REACH = new ConcurrentHashMap<>();

    /**
     * How far the range reaches from the center along each vertex's direction. A ball for most
     * shapes; for balls, cubes and rounded cubes it follows the planet's shape, so it's worked
     * out once per planet by searching along each direction.
     */
    private static float[] reachOf(GravityField field) {
        if (REACH.size() > 256) {
            REACH.clear();
        }
        return REACH.computeIfAbsent(field, f -> {
            float[] reach = new float[(RINGS + 1) * (SLICES + 1)];
            for (int i = 0; i <= RINGS; i++) {
                for (int j = 0; j <= SLICES; j++) {
                    Vec3 dir = new Vec3(SIN_RING[i] * COS_SLICE[j], COS_RING[i], SIN_RING[i] * SIN_SLICE[j]);
                    reach[i * (SLICES + 1) + j] = (float) edgeAlong(f, dir);
                }
            }
            return reach;
        });
    }

    private static double edgeAlong(GravityField field, Vec3 dir) {
        if (!field.shapedRange()) {
            return field.range();
        }
        double low = 0.0;
        double high = field.range() * 2.0;
        for (int k = 0; k < 24; k++) {
            double mid = (low + high) / 2.0;
            if (field.contains(field.center().add(dir.scale(mid)))) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return low;
    }

    private static void drawBubble(PoseStack.Pose pose, VertexConsumer buffer, float[] reach) {
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SLICES; j++) {
                vertex(pose, buffer, reach, i, j);
                vertex(pose, buffer, reach, i + 1, j);
                vertex(pose, buffer, reach, i + 1, j + 1);
                vertex(pose, buffer, reach, i, j + 1);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] reach, int ring, int slice) {
        float r = reach[ring * (SLICES + 1) + slice];
        float x = r * SIN_RING[ring] * COS_SLICE[slice];
        float y = r * COS_RING[ring];
        float z = r * SIN_RING[ring] * SIN_SLICE[slice];
        buffer.addVertex(pose, x, y, z).setColor(COLOR);
    }

    // ---------------------------------------------------------------- fancy

    /** Soft light blue for the faint body of the bubble, near white for its glowing edge. */
    private static final float[] BODY = {0.55F, 0.80F, 1.0F};
    private static final float[] EDGE = {0.85F, 0.95F, 1.0F};
    /** See-through amounts (0 = clear, 1 = solid): looking straight through, and along the edge. */
    private static final float BODY_ALPHA = 0.025F;
    private static final float EDGE_ALPHA = 0.30F;
    /** How sharply the glow gathers at the edge (higher = a thinner rim). */
    private static final float EDGE_POWER = 3.0F;
    /** The shimmer: how strong, how many waves around, and how fast it drifts (radians per second). */
    private static final float SHIMMER = 0.25F;
    private static final int SHIMMER_WAVES = 7;
    private static final float SHIMMER_SPEED = 0.35F;
    /** Breathing: how much, and how long one breath takes in seconds. */
    private static final float BREATH = 0.12F;
    private static final float BREATH_SECONDS = 6.0F;

    private static void drawFancyBubble(PoseStack.Pose pose, VertexConsumer buffer, float[] reach, Vec3 eye, float seconds,
            float fade) {
        float breath = 1.0F - BREATH * 0.5F * (1.0F + Mth.sin(seconds * (float) (Math.PI * 2) / BREATH_SECONDS));
        float drift = seconds * SHIMMER_SPEED;
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SLICES; j++) {
                fancyVertex(pose, buffer, reach, eye, drift, breath * fade, i, j);
                fancyVertex(pose, buffer, reach, eye, drift, breath * fade, i + 1, j);
                fancyVertex(pose, buffer, reach, eye, drift, breath * fade, i + 1, j + 1);
                fancyVertex(pose, buffer, reach, eye, drift, breath * fade, i, j + 1);
            }
        }
    }

    private static void fancyVertex(PoseStack.Pose pose, VertexConsumer buffer, float[] reach, Vec3 eye, float drift,
            float strength, int ring, int slice) {
        float r = reach[ring * (SLICES + 1) + slice];
        float nx = SIN_RING[ring] * COS_SLICE[slice];
        float ny = COS_RING[ring];
        float nz = SIN_RING[ring] * SIN_SLICE[slice];
        float x = r * nx;
        float y = r * ny;
        float z = r * nz;
        // Looking along the surface here (the bubble's outline) glows; looking straight through stays clear.
        double vx = x - eye.x;
        double vy = y - eye.y;
        double vz = z - eye.z;
        double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
        float facing = length < 1.0e-4 ? 1.0F : (float) Math.abs((vx * nx + vy * ny + vz * nz) / length);
        float edge = (float) Math.pow(1.0F - facing, EDGE_POWER);
        // A slow shimmer of soft bands drifting around the planet.
        float phi = (float) (Math.PI * 2) * slice / SLICES;
        float theta = (float) Math.PI * ring / RINGS;
        // (Fading toward the poles, where the bands would bunch up.)
        float shimmer = 1.0F + SHIMMER * SIN_RING[ring] * Mth.sin(SHIMMER_WAVES * phi + 3.0F * theta - drift);
        float alpha = Mth.clamp((BODY_ALPHA + EDGE_ALPHA * edge) * shimmer * strength, 0.0F, 1.0F);
        float red = Mth.lerp(edge, BODY[0], EDGE[0]);
        float green = Mth.lerp(edge, BODY[1], EDGE[1]);
        float blue = Mth.lerp(edge, BODY[2], EDGE[2]);
        buffer.addVertex(pose, x, y, z).setColor(red, green, blue, alpha);
    }
}
