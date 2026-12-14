package io.github.chocodanette.galaxy.gravity.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import io.github.chocodanette.galaxy.gravity.GalaxyGravity;
import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/** Draws tilted players and mobs turned around their feet, so they stand on a planet's side. */
@EventBusSubscriber(modid = GalaxyGravity.MODID, value = Dist.CLIENT)
public final class TiltedEntityRendering {
    private TiltedEntityRendering() {
    }

    /** The down a dropped item falls along and lies on (see EntityMixin), or null off planets. */
    public static net.minecraft.core.@org.jspecify.annotations.Nullable Direction itemDownOf(net.minecraft.world.entity.Entity item) {
        if (io.github.chocodanette.galaxy.gravity.ClientPlanets.fields().isEmpty()) {
            return null;
        }
        net.minecraft.core.Direction mined = io.github.chocodanette.galaxy.gravity.MinedItems.downOf(item);
        if (mined != null) {
            return mined;
        }
        io.github.chocodanette.galaxy.gravity.GravityWorld world = io.github.chocodanette.galaxy.gravity.ClientPlanets.world();
        var pull = io.github.chocodanette.galaxy.gravity.GravityMath.pull(world, item.position(), Double.NaN);
        if (pull.isEmpty() || !pull.get().inField()) {
            return null;
        }
        return io.github.chocodanette.galaxy.gravity.PlanetFluids.downAt(world,
                net.minecraft.core.BlockPos.containing(item.getBoundingBox().getCenter()));
    }

    /** The turn of the tilted entity being drawn right now, or null (see {@link #nameTagCamera}). */
    private static org.joml.@org.jspecify.annotations.Nullable Quaternionf drawing;

    /** True while a player or mob is drawn in a menu (the inventory), where it stands upright. */
    private static boolean inMenu;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        GravityFrame frame = inMenu ? null : GravityFrames.tilted(event.getEntity());
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        drawing = null;
        if (frame != null) {
            drawing = frame.rotation(event.getPartialTick());
            pose.mulPose(new org.joml.Matrix4f().rotation(drawing));
        }
    }

    @SubscribeEvent
    static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        event.getPoseStack().popPose();
        drawing = null;
    }

    /**
     * The camera turn a name tag should face with, drawn inside a tilted entity's turn: the
     * entity's turn is undone, so the tag faces the camera straight instead of leaning with the
     * entity. Returns null when nothing needs changing.
     */
    public static org.joml.@org.jspecify.annotations.Nullable Quaternionf nameTagCamera(org.joml.Quaternionf camera) {
        if (drawing == null) {
            return null;
        }
        return new org.joml.Quaternionf(drawing).conjugate().mul(camera);
    }

    /** Players and mobs drawn in a menu (the inventory) stand upright, whatever planet face they're on. */
    public static void drawingInMenu(boolean menu) {
        inMenu = menu;
    }
}
