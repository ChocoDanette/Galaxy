package io.github.chocodanette.galaxy.worldgen;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;

/**
 * In the overworld galaxy it is always day-lit space, so nobody sleeps, but a bed still sets
 * where you wake up after dying. Vanilla has already saved the bed as the respawn point by the
 * time this runs; only the sleeping itself is refused, with our own message.
 */
final class SpaceBeds {
    private SpaceBeds() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(SpaceBeds::onSleep);
    }

    private static void onSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() != null || event.getLevel().dimension() != Level.OVERWORLD) {
            return;
        }
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        event.getEntity().displayClientMessage(Component.translatable("galaxy_worldgen.bed.no_sleep_in_space"), true);
    }
}
