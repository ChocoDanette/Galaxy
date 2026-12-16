package io.github.chocodanette.galaxy.gravity.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
//? if >=26.4 {
/*import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.components.debug.DebugGroups;
*///?} else {
import net.minecraft.client.gui.components.debug.DebugEntryPosition;
//?}
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
//? if >=26.4 {
/*import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.client.event.AppendDebugScreenProfilesEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?} else {
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.client.event.RegisterDebugEntriesEvent;
//?}

import io.github.chocodanette.galaxy.gravity.ClientPlanets;
import io.github.chocodanette.galaxy.gravity.GalaxyGravity;
import io.github.chocodanette.galaxy.gravity.GravityField;
import io.github.chocodanette.galaxy.gravity.GravityWorld;

/**
 * A "Planet: X Y Z" line on the F3 screen, under the usual coordinates: where you are measured
 * from the center of the planet whose gravity range you're in (0 0 0 is the bedrock block at
 * its center, or the middle of a donut). In open space, or inside more than one planet's
 * range at once, it shows "Planet: x x x".
 */
public final class PlanetCoordinates implements DebugScreenEntry {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(GalaxyGravity.MODID, "planet_coordinates");
    //? if >=26.4 {
    /*public static final ResourceKey<DebugScreenEntry> KEY = ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, ID);

    // Minecraft 26.4: F3 lines are entries of a client registry.
    public static void register(RegisterEvent event) {
        event.register(ClientRegistries.DEBUG_SCREEN_ENTRY, ID, PlanetCoordinates::new);
    }

    public static void addToProfile(AppendDebugScreenProfilesEvent event) {
        event.includeInProfile(KEY, DebugScreenProfile.DEFAULT, DebugScreenEntryStatus.IN_OVERLAY);
    *///?} else {

    public static void register(RegisterDebugEntriesEvent event) {
        event.register(ID, new PlanetCoordinates());
        event.includeInProfile(ID, DebugScreenProfile.DEFAULT, DebugScreenEntryStatus.IN_OVERLAY);
    //?}
    }

    @Override
    public void display(DebugScreenDisplayer displayer, @Nullable Level level, @Nullable LevelChunk clientChunk,
            @Nullable LevelChunk serverChunk) {
        Entity entity = Minecraft.getInstance().getCameraEntity();
        if (entity == null) {
            return;
        }
        //? if >=26.4 {
        /*displayer.addToGroup(DebugGroups.POSITION, List.of(line(ClientPlanets.world(), entity)));
        *///?} else {
        displayer.addToGroup(DebugEntryPosition.GROUP, List.of(line(ClientPlanets.world(), entity)));
        //?}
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
