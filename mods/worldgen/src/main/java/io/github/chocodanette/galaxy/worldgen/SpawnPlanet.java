package io.github.chocodanette.galaxy.worldgen;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Where players start: the spawn planet, a grassy planet at the middle of the world
 * ({@link GalaxyLayout#arrivalPlanet}).
 *
 * When a world is made, its spawn point is put on top of that planet. Vanilla looks for a
 * spawn spot by taking the highest block of a column, which in space can be another planet
 * floating above, or nothing at all, so new players and players who die without a bed are
 * moved to the exact spawn point instead. Beds work as usual.
 */
public final class SpawnPlanet {
    /** Tag given to a player the first time they join, so the welcome only happens once. */
    private static final String ARRIVED_TAG = "galaxy_arrived";

    private SpawnPlanet() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(SpawnPlanet::onCreateSpawn);
        NeoForge.EVENT_BUS.addListener(SpawnPlanet::onLogin);
        NeoForge.EVENT_BUS.addListener(SpawnPlanet::onRespawn);
    }

    /** A new world: put its spawn point on the spawn planet. */
    private static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !PlanetGravityLink.isGalaxy(level)) {
            return;
        }
        Vec3 spot = GalaxyLayout.arrivalPlanet(Galaxy.of(level)).landingSpot();
        event.getSettings().setSpawn(LevelData.RespawnData.of(level.dimension(), BlockPos.containing(spot), 0.0F, 0.0F));
        // Spread out spawns would land in empty space or on other planets.
        level.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, level.getServer());
        // Vanilla overworld events that make no sense in space: pillager patrols and wandering
        // traders would just appear on top of whatever planet is above a player.
        level.getGameRules().set(GameRules.SPAWN_PATROLS, false, level.getServer());
        level.getGameRules().set(GameRules.SPAWN_WANDERING_TRADERS, false, level.getServer());
        event.setCanceled(true);
        GalaxyWorldgen.LOGGER.info("Spawn point set on the spawn planet at {}", BlockPos.containing(spot));
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.entityTags().contains(ARRIVED_TAG)) {
            return;
        }
        player.addTag(ARRIVED_TAG);
        if (toWorldSpawn(player)) {
            player.sendSystemMessage(Component.translatable("galaxy_worldgen.welcome"), false);
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // No bed (never set, or broken): vanilla's spot may be on the wrong planet.
        if (player.getRespawnConfig() == null) {
            toWorldSpawn(player);
        }
    }

    /** Moves a player onto the world's spawn point, if this world is the galaxy. Returns false otherwise. */
    public static boolean toWorldSpawn(ServerPlayer player) {
        ServerLevel level = player.level().getServer().overworld();
        if (!PlanetGravityLink.isGalaxy(level)) {
            return false;
        }
        BlockPos spawn = level.getServer().getRespawnData().pos();
        teleport(player, level, Vec3.atBottomCenterOf(spawn));
        return true;
    }

    /** Moves a player onto the top of the spawn planet. Returns false when this world has no planets. */
    public static boolean toSpawnPlanet(ServerPlayer player) {
        ServerLevel level = player.level().getServer().overworld();
        if (!PlanetGravityLink.isGalaxy(level)) {
            return false;
        }
        teleport(player, level, GalaxyLayout.arrivalPlanet(Galaxy.of(level)).landingSpot());
        return true;
    }

    /** The top of a Homeward Bloom's throw. */
    static void homeFromBloom(ServerPlayer player) {
        if (toSpawnPlanet(player)) {
            ServerLevel level = (ServerLevel) player.level();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.PLAYERS, 0.6F, 1.2F);
            player.sendOverlayMessage(Component.translatable("galaxy_worldgen.homeward"));
        }
    }

    private static void teleport(ServerPlayer player, ServerLevel level, Vec3 spot) {
        // Gravity first, so it's already there when the player arrives.
        PlanetGravityLink.addPlanetsAround(level, spot, true);
        player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), player.getYRot(), 0.0F, true);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.getData(GravityFrames.FRAME).setLaunched(false);
    }
}
