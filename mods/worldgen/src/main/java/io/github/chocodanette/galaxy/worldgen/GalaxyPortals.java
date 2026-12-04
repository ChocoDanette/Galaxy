package io.github.chocodanette.galaxy.worldgen;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import io.github.chocodanette.galaxy.gravity.GravityField;

/**
 * Travel between the three galaxies (overworld, Nether, End).
 * <ul>
 * <li>Nether portals work as in vanilla (one block in the Nether is eight in the overworld),
 * but the portal at the other end is built on top of the nearest planet instead of in empty
 * space.</li>
 * <li>End portals are opened at End gates, found on a few overworld planets far from the
 * spawn ({@link Shrines}); thrown eyes of ender fly toward the nearest one. The End portal
 * takes you to the top of the End's arrival planet, beside its return portal.</li>
 * <li>The return portal takes you home to your bed or the world spawn, without the end poem
 * (there is no dragon to beat here).</li>
 * </ul>
 */
public final class GalaxyPortals {
    /** How far (in cells, along each axis) a nether portal looks for a planet to land on. */
    private static final int PORTAL_SEARCH_CELLS = 2;
    private static final int PORTAL_SEARCH_CELLS_FAR = 5;
    /** How far (in cells, along each axis) a thrown eye of ender looks for an End gate (about 1,150 blocks). */
    static final int GATE_SEARCH_CELLS = 12;

    private GalaxyPortals() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(GalaxyPortals::onChangedDimension);
    }

    /**
     * Where a new nether portal should be built: on top of the nearest planet a portal can
     * stand on, instead of the spot matching the portal you came through (which is usually
     * empty space). Vanilla then looks for room for the portal around that spot.
     */
    public static BlockPos portalOrigin(ServerLevel level, BlockPos origin) {
        Galaxy galaxy = Galaxy.of(level);
        if (galaxy == null) {
            return origin;
        }
        Vec3 at = Vec3.atCenterOf(origin);
        Planet best = nearestPortalPlanet(galaxy, at, PORTAL_SEARCH_CELLS);
        if (best == null) {
            best = nearestPortalPlanet(galaxy, at, PORTAL_SEARCH_CELLS_FAR);
        }
        if (best == null) {
            best = GalaxyLayout.arrivalPlanet(galaxy);
        }
        Vec3 spot = best.landingSpot();
        // Gravity first, so it's already there when the traveller comes out of the portal.
        PlanetGravityLink.addPlanetsAround(level, spot, true);
        return BlockPos.containing(spot);
    }

    private static @Nullable Planet nearestPortalPlanet(Galaxy galaxy, Vec3 at, int cells) {
        Planet best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Planet planet : GalaxyLayout.planetsNear(galaxy, at, cells)) {
            if (!canHoldPortal(planet)) {
                continue;
            }
            double distance = planet.landingSpot().distanceToSqr(at);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = planet;
            }
        }
        return best;
    }

    /**
     * Whether a portal fits on top of this planet: a big enough ball, cube or rounded cube
     * with dry land on top (no sea, no tiny gateway planet).
     */
    static boolean canHoldPortal(Planet planet) {
        boolean solid = planet.shape() == GravityField.Shape.SPHERE || planet.shape() == GravityField.Shape.CUBE
                || planet.shape() == GravityField.Shape.ROUNDED_CUBE;
        return solid && !planet.hasSea() && planet.radius() >= Shrines.MIN_RADIUS;
    }

    /**
     * Where an End portal takes you: the top of the End's arrival planet, facing its return
     * portal. Null when the End isn't a galaxy (then vanilla's platform is used).
     */
    public static @Nullable TeleportTransition endArrival(ServerLevel current) {
        if (current.dimension() == Level.END) {
            return null;
        }
        ServerLevel end = current.getServer().getLevel(Level.END);
        Galaxy galaxy = end == null ? null : Galaxy.of(end);
        if (galaxy == null) {
            return null;
        }
        Vec3 spot = GalaxyLayout.arrivalPlanet(galaxy).landingSpot();
        PlanetGravityLink.addPlanetsAround(end, spot, true);
        return new TeleportTransition(end, spot, Vec3.ZERO, Direction.EAST.toYRot(), 0.0F,
                Relative.union(Relative.DELTA, Set.of(Relative.X_ROT)),
                TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET));
    }

    /**
     * The End gate a thrown eye of ender flies toward: the nearest one (along the ground)
     * within {@link #GATE_SEARCH_CELLS} cells, or null when there's none or this isn't the
     * overworld galaxy.
     */
    public static @Nullable BlockPos nearestGate(ServerLevel level, BlockPos from) {
        Galaxy galaxy = Galaxy.of(level);
        if (galaxy == null || galaxy.realm() != Realm.OVERWORLD) {
            return null;
        }
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        int cx = GalaxyLayout.cellOf(from.getX());
        int cz = GalaxyLayout.cellOf(from.getZ());
        for (int x = cx - GATE_SEARCH_CELLS; x <= cx + GATE_SEARCH_CELLS; x++) {
            for (int z = cz - GATE_SEARCH_CELLS; z <= cz + GATE_SEARCH_CELLS; z++) {
                for (Planet planet : GalaxyLayout.planetsInColumn(galaxy, x, z)) {
                    if (Shrines.of(planet) != Shrines.Kind.GATE) {
                        continue;
                    }
                    BlockPos gate = Shrines.platformCenter(planet);
                    double dx = gate.getX() - from.getX();
                    double dz = gate.getZ() - from.getZ();
                    double distance = dx * dx + dz * dz;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = gate;
                    }
                }
            }
        }
        return best;
    }

    private static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getTo() == Level.END && Galaxy.of(player.level()) != null) {
            // Vanilla shows the end poem the first time you leave the End by portal, as if you
            // had beaten the dragon. There's no dragon here, so the return portal just goes home.
            player.seenCredits = true;
        }
        if (event.getFrom() == Level.END && event.getTo() == Level.OVERWORLD && player.getRespawnConfig() == null) {
            // No bed: vanilla's spot may be on the wrong planet, as for respawning.
            SpawnPlanet.toWorldSpawn(player);
        }
    }
}
