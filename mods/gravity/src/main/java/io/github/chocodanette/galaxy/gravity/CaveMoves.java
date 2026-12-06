package io.github.chocodanette.galaxy.gravity;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Getting up from crawling on a planet: you stand again as soon as there's room, along any
 * "up", so side tunnels and ceilings work too. (Sneaking into a one block gap used to start
 * crawling here; that was removed in 0.7.2.)
 *
 * Both the server and the player's game run this, from the same inputs, so they agree.
 */
public final class CaveMoves {
    /** How far ahead of the feet we look for a gap, in blocks. */
    private static final double LOOK_AHEAD = 0.45;

    private CaveMoves() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(CaveMoves::onPlayerTick);
    }

    private static void onPlayerTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        GravityFrame frame = GravityFrames.of(player);
        if (frame == null || GravityFrames.worldFor(player).fields().isEmpty()) {
            return;
        }
        if (frame.isCrawling()) {
            if (player.getForcedPose() != Pose.SWIMMING || fits(player, frame, Pose.CROUCHING, Vec3.ZERO)
                    || player.isInWater() || player.isPassenger() || player.getAbilities().flying) {
                if (player.getForcedPose() == Pose.SWIMMING) {
                    player.setForcedPose(null);
                }
                frame.setCrawling(false);
            }
            return;
        }
        // Sneaking into a gap one block tall no longer drops you to crawling: it let players
        // slip into 1x1 holes in walls, which vanilla doesn't allow (Lucas, 0.7.2). Crawling
        // still starts the vanilla ways (a trapdoor closing over you, swimming out of water).
    }

    /** True if the player's hitbox for that pose, stood along their "up", fits at an offset. */
    private static boolean fits(Player player, GravityFrame frame, Pose pose, Vec3 offset) {
        EntityDimensions size = player.getDimensions(pose);
        AABB box = GravityFrames.orientedBox(GravityFrames.boxAxis(frame), size.width(), size.height(),
                player.position().add(offset));
        return player.level().noCollision(player, box.deflate(1.0E-7));
    }
}
