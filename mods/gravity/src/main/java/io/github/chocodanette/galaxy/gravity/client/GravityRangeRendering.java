package io.github.chocodanette.galaxy.gravity.client;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import io.github.chocodanette.galaxy.gravity.ClientPlanets;
import io.github.chocodanette.galaxy.gravity.GalaxyGravity;
import io.github.chocodanette.galaxy.gravity.GravityField;

/**
 * Draws a see-through light blue bubble around each planet, showing how far its gravity reaches.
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

    @SubscribeEvent
    static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
        if (!ClientPlanets.showRanges()) {
            return;
        }
        List<GravityField> fields = ClientPlanets.fields();
        if (fields.isEmpty()) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        for (GravityField field : fields) {
            double range = field.range();
            Vec3 offset = field.center().subtract(camera);
            if (offset.length() - range * 1.8 > DRAW_DISTANCE) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(offset.x, offset.y, offset.z);
            float[] reach = reachOf(field);
            event.getSubmitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
                    (pose, buffer) -> drawBubble(pose, buffer, reach));
            poseStack.popPose();
        }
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
}
