package io.github.chocodanette.galaxy.gravity.client;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import io.github.chocodanette.galaxy.gravity.GalaxyGravity;
import io.github.chocodanette.galaxy.gravity.GravityConfig;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/** Client-only setup: the config screen, and the steady camera option for your own player. */
@Mod(value = GalaxyGravity.MODID, dist = Dist.CLIENT)
public final class GalaxyGravityClient {
    public GalaxyGravityClient(ModContainer container, net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener(PlanetCoordinates::register);
        modBus.addListener(TurnedBlockModel::wrapAll);
        //? if >=26.4 {
        /*modBus.addListener(PlanetCoordinates::addToProfile);
        *///?}
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        GravityFrames.KEEPS_LOOK = entity -> entity == Minecraft.getInstance().player
                && GravityConfig.STEADY_CAMERA.getAsBoolean();
        GravityFrames.CAMERA_OWNER = entity -> entity == Minecraft.getInstance().player;
        io.github.chocodanette.galaxy.gravity.BlockFacings.redraw = pos -> {
            var level = Minecraft.getInstance().level;
            if (level != null) {
                level.setSectionDirtyWithNeighbors(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
            }
        };
        // Drawing a turned plant (the integrated server's own thread has no use for it).
        io.github.chocodanette.galaxy.gravity.PlantNudges.drawnDown = (pos, state) -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            if (server != null && server.isSameThread()) {
                return null;
            }
            return TurnedBlockModels.downFor(pos, state);
        };
        GravityFrames.BIG_STEP = entity -> entity != Minecraft.getInstance().player
                || Minecraft.getInstance().options.autoJump().get();
    }
}
