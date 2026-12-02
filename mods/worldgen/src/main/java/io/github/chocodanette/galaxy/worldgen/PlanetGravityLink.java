package io.github.chocodanette.galaxy.worldgen;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import io.github.chocodanette.galaxy.gravity.GravityField;
import io.github.chocodanette.galaxy.gravity.PlanetGravityData;
import io.github.chocodanette.galaxy.gravity.PlanetSync;

/**
 * Gives generated planets their gravity. The Gravity mod keeps a saved list of planets per
 * dimension and sends it to players; this adds each generated planet to that list before
 * anyone gets close to it.
 *
 * Only the server does this, about once a second, for the area around each player in the
 * galaxy. Players get the new planets through the Gravity mod's normal sync, so multiplayer
 * needs nothing extra.
 *
 * Space never ends, so the list can't keep every planet anyone ever passed: generated planets
 * far from every player are dropped again (they're added back, the same, when someone returns).
 * The spawn planet and planets added by hand with /galaxy planet stay.
 */
public final class PlanetGravityLink {
    /**
     * Generated planets whose center is farther than this from every player in the galaxy
     * lose their gravity until someone comes back (well past the area kept around a player,
     * and past where the server simulates anything).
     */
    static final double FORGET_DISTANCE = 640.0;

    /** How many cells around a player get their gravity ready, along each axis (2 cells = about 190 blocks). */
    private static final int CELLS_AROUND_PLAYER = 2;
    private static final int TICKS_BETWEEN_CHECKS = 20;
    /**
     * Between planets, things drift toward the nearest planet with this share of its pull
     * (the galaxy's home planet pulls 1.5 times harder). Lost items and players float back.
     */
    public static final double SPACE_PULL = 0.08;

    private PlanetGravityLink() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(PlanetGravityLink::onLevelTick);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isGalaxy(level)) {
            return;
        }
        if (level.getGameTime() % TICKS_BETWEEN_CHECKS != 0 || level.players().isEmpty()) {
            return;
        }
        boolean changed = false;
        for (ServerPlayer player : level.players()) {
            changed |= addPlanetsAround(level, player.position(), false);
        }
        changed |= forgetFarPlanets(level);
        if (changed) {
            PlanetSync.sendToDimension(level);
        }
    }

    /** Whether this world is built of planets (the overworld, Nether and End, with Galaxy Generation). */
    public static boolean isGalaxy(Level level) {
        return level instanceof ServerLevel server
                && server.getChunkSource().getGenerator() instanceof PlanetChunkGenerator;
    }

    /** Drops the gravity of generated planets far from every player. Returns true when any was dropped. */
    private static boolean forgetFarPlanets(ServerLevel level) {
        PlanetGravityData data = PlanetGravityData.get(level);
        Galaxy galaxy = Galaxy.of(level);
        Vec3 home = GalaxyLayout.arrivalPlanet(galaxy).center();
        List<Vec3> players = level.players().stream().map(ServerPlayer::position).toList();
        return data.removeIf(field -> {
            Vec3 center = field.center();
            if (center.equals(home)) {
                return false;
            }
            for (Vec3 player : players) {
                if (player.distanceToSqr(center) < FORGET_DISTANCE * FORGET_DISTANCE) {
                    return false;
                }
            }
            return isGenerated(galaxy, center);
        });
    }

    /** Whether a planet center belongs to a generated planet (not one added by hand). */
    private static boolean isGenerated(Galaxy galaxy, Vec3 center) {
        for (Planet planet : GalaxyLayout.planetsNear(galaxy, center, 0)) {
            if (planet.center().equals(center)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Makes sure every generated planet near a position has its gravity. Returns true when
     * any planet was added. With sync on, players in the galaxy are told straight away.
     */
    public static boolean addPlanetsAround(ServerLevel level, Vec3 pos, boolean sync) {
        PlanetGravityData data = PlanetGravityData.get(level);
        List<GravityField> existing = data.fields();
        if (existing.isEmpty() && data.showCenters()) {
            // Center markers are a testing aid; with hundreds of planets they'd just add clutter.
            // Turn them back on with /galaxy planet centers show.
            data.setShowCenters(false);
        }
        Set<Vec3> known = new HashSet<>();
        for (GravityField field : existing) {
            known.add(field.center());
        }
        boolean added = false;
        if (data.spacePull() != SPACE_PULL) {
            data.setSpacePull(SPACE_PULL);
            added = true;
        }
        Galaxy galaxy = Galaxy.of(level);
        if (galaxy == null) {
            return added;
        }
        // The spawn planet always has its gravity, and pulls a little harder from space.
        Planet home = GalaxyLayout.arrivalPlanet(galaxy);
        if (known.add(home.center())) {
            data.add(home.gravityField());
            added = true;
        }
        added |= data.addAnchor(home.center());

        for (Planet planet : GalaxyLayout.planetsNear(galaxy, pos, CELLS_AROUND_PLAYER)) {
            if (known.add(planet.center())) {
                data.add(planet.gravityField());
                added = true;
            }
        }
        if (added && sync) {
            PlanetSync.sendToDimension(level);
        }
        return added;
    }
}
