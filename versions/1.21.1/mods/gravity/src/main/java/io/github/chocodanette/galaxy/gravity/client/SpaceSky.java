package io.github.chocodanette.galaxy.gravity.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import io.github.chocodanette.galaxy.gravity.GalaxyGravity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * The look of space in the overworld galaxy: a black sky full of stars, dark fog, no sun,
 * moon, sunrise glow or clouds. Planets keep their vanilla biomes (for plants, water and music),
 * but never their blue sky or fog. Dimension types point at it with "effects": "galaxy_gravity:space".
 */
public final class SpaceSky extends DimensionSpecialEffects {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(GalaxyGravity.MODID, "space");
    private static final Vec3 FOG = Vec3.fromRGB24(0x05050c);

    private SpaceSky() {
        super(Float.NaN, true, SkyType.NORMAL, false, false);
    }

    public static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ID, new SpaceSky());
    }

    /** True when the player's world uses the space look (its sky color is then always black). */
    public static boolean isShowing(ClientLevel level) {
        return level.effects() instanceof SpaceSky;
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 biomeFog, float brightness) {
        return FOG;
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Override
    public float @Nullable [] getSunriseColor(float timeOfDay, float partialTick) {
        return null;
    }

    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
            double camX, double camY, double camZ, Matrix4f modelView, Matrix4f projection) {
        return true;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, Camera camera,
            Matrix4f projection, boolean isFoggy, Runnable setupFog) {
        setupFog.run();
        if (isFoggy) {
            return true;
        }
        FogType fluid = camera.getFluidInCamera();
        if (fluid == FogType.POWDER_SNOW || fluid == FogType.LAVA) {
            return true;
        }
        if (camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) {
            return true;
        }
        VertexBuffer stars = Minecraft.getInstance().levelRenderer.starBuffer;
        if (stars == null) {
            return true;
        }
        PoseStack pose = new PoseStack();
        pose.mulPose(modelView);
        float brightness = 1.0F - level.getRainLevel(partialTick);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(brightness, brightness, brightness, brightness);
        FogRenderer.setupNoFog();
        stars.bind();
        stars.drawWithShader(pose.last().pose(), projection, GameRenderer.getPositionShader());
        VertexBuffer.unbind();
        setupFog.run();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        return true;
    }
}
