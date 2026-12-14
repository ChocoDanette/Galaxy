package io.github.chocodanette.galaxy.gravity.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

import io.github.chocodanette.galaxy.gravity.ClientPlanets;
import io.github.chocodanette.galaxy.gravity.GravityField;
import io.github.chocodanette.galaxy.gravity.GravityWorld;

/**
 * A "Planet: X Y Z" line on the F3 screen, under the usual coordinates: where you are measured
 * from the center of the planet whose gravity range you're in (0 0 0 is the bedrock block at
 * its center, or the middle of a donut). In open space, or inside more than one planet's
 * range at once, it shows "Planet: x x x".
 */
public final class PlanetCoordinates {
    private PlanetCoordinates() {
    }

    /** 1.21.1: F3 lines are added through NeoForge's debug text event, right under "Block:". */
    public static void onDebugText(CustomizeGuiOverlayEvent.DebugText event) {
        Entity entity = Minecraft.getInstance().getCameraEntity();
        if (entity == null || !Minecraft.getInstance().getDebugOverlay().showDebugScreen()) {
            return;
        }
        List<String> left = event.getLeft();
        int at = left.size();
        for (int i = 0; i < left.size(); i++) {
            if (left.get(i).startsWith("Block:")) {
                at = i + 1;
                break;
            }
        }
        left.add(at, line(ClientPlanets.world(), entity));
    }

    static String line(GravityWorld world, Entity entity) {
        GravityField planet = null;
        for (GravityField field : world.fields()) {
            if (field.contains(entity.position())) {
                if (planet != null) {
                    return "Planet: x x x";
                }
                planet = field;
            }
        }
        if (planet == null) {
            return "Planet: x x x";
        }
        BlockPos center = BlockPos.containing(planet.center());
        BlockPos feet = entity.blockPosition();
        return "Planet: " + (feet.getX() - center.getX()) + " " + (feet.getY() - center.getY()) + " "
                + (feet.getZ() - center.getZ());
    }
}
