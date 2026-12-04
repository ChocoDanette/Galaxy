package io.github.chocodanette.galaxy.worldgen;

import java.util.List;
import java.util.Set;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import io.github.chocodanette.galaxy.gravity.GravityField;

/**
 * Operator commands to look around the galaxy you're in (overworld, Nether or End) for testing:
 * <pre>
 * /galaxy go            back to the spawn planet
 * /galaxy info          what sector and planet you're near
 * /galaxy find &lt;kind&gt;   jump to the nearest hollow (ball or cube), round, donut or plate planet, gateway planets, planet with
 *                       caves or planet with trees near you, or onto
 *                       the nearest linked Launch Bloom leaf ("bloom") or Homeward
 *                       Bloom leaf ("homeward"); "ember" finds an Ember planet with a
 *                       blaze shrine, "void" a Void planet (with its shrine),
 *                       "ocean" an island sea planet, "lava" a lava planet and
 *                       "water" a deep water planet and "giant" a giant planet;
 *                       "gate" an End gate (overworld), "crimson", "warped" and "soul"
 *                       Nether planets, "chorus" an End chorus planet, "obsidian" a planet
 *                       with an obsidian heart; "lava" also finds dune planets' lava lakes. Only planets of
 *                       the dimension you're in are found.
 * </pre>
 */
public final class GalaxyCommands {
    private GalaxyCommands() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(GalaxyCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("galaxy")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("go").executes(GalaxyCommands::go))
                .then(Commands.literal("info").executes(GalaxyCommands::info))
                .then(Commands.literal("light")
                        .executes(ctx -> light(ctx, BlockPos.containing(ctx.getSource().getPosition())))
                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .executes(ctx -> light(ctx,
                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                .then(Commands.literal("find")
                        .then(Commands.literal("hollow").executes(ctx -> find(ctx, "hollow")))
                        .then(Commands.literal("hollow_cube").executes(ctx -> find(ctx, "hollow_cube")))
                        .then(Commands.literal("round").executes(ctx -> find(ctx, "round")))
                        .then(Commands.literal("donut").executes(ctx -> find(ctx, "donut")))
                        .then(Commands.literal("plate").executes(ctx -> find(ctx, "plate")))
                        .then(Commands.literal("gateway").executes(ctx -> find(ctx, "gateway")))
                        .then(Commands.literal("caves").executes(ctx -> find(ctx, "caves")))
                        .then(Commands.literal("trees").executes(ctx -> find(ctx, "trees")))
                        .then(Commands.literal("ember").executes(ctx -> find(ctx, "ember")))
                        .then(Commands.literal("void").executes(ctx -> find(ctx, "void")))
                        .then(Commands.literal("chorus").executes(ctx -> find(ctx, "chorus")))
                        .then(Commands.literal("crimson").executes(ctx -> find(ctx, "crimson")))
                        .then(Commands.literal("warped").executes(ctx -> find(ctx, "warped")))
                        .then(Commands.literal("soul").executes(ctx -> find(ctx, "soul")))
                        .then(Commands.literal("gate").executes(ctx -> find(ctx, "gate")))
                        .then(Commands.literal("obsidian").executes(ctx -> find(ctx, "obsidian")))
                        .then(Commands.literal("ocean").executes(ctx -> find(ctx, "ocean")))
                        .then(Commands.literal("lava").executes(ctx -> find(ctx, "lava")))
                        .then(Commands.literal("water").executes(ctx -> find(ctx, "water")))
                        .then(Commands.literal("giant").executes(ctx -> find(ctx, "giant")))
                        .then(Commands.literal("bloom").executes(ctx -> findBloom(ctx, false)))
                        .then(Commands.literal("homeward").executes(ctx -> findBloom(ctx, true)))));
    }

    /** How many cells around the player /galaxy find looks through, along each axis (about 1000 blocks). */
    private static final int FIND_CELLS = 5;

    private static boolean matches(List<Planet> cell, String kind) {
        return switch (kind) {
            case "hollow" -> cell.size() == 1 && cell.get(0).shape() == GravityField.Shape.HOLLOW;
            case "hollow_cube" -> cell.size() == 1 && cell.get(0).shape() == GravityField.Shape.HOLLOW_CUBE;
            case "round" -> cell.size() == 1 && cell.get(0).shape() == GravityField.Shape.SPHERE;
            case "donut" -> cell.size() == 1 && cell.get(0).shape() == GravityField.Shape.DONUT;
            case "plate" -> cell.size() == 1 && cell.get(0).shape() == GravityField.Shape.PLATE;
            case "gateway" -> cell.size() > 1;
            case "caves" -> cell.stream().anyMatch(Planet::caves);
            case "ember" -> cell.stream().anyMatch(p -> Shrines.of(p) == Shrines.Kind.EMBER);
            case "void" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.VOID);
            case "chorus" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.CHORUS);
            case "crimson" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.CRIMSON);
            case "warped" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.WARPED);
            case "soul" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.SOUL);
            case "gate" -> cell.stream().anyMatch(p -> Shrines.of(p) == Shrines.Kind.GATE);
            case "ocean" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.OCEAN && p.hasSea());
            case "lava" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.LAVA && p.hasSea() || p.lavaLake() != null);
            case "obsidian" -> cell.stream().anyMatch(Planet::hasObsidianHeart);
            case "water" -> cell.stream().anyMatch(p -> p.theme() == PlanetTheme.WATER && p.hasSea());
            case "giant" -> cell.stream().anyMatch(Planet::isGiant);
            default -> cell.stream().anyMatch(p -> !p.trees().isEmpty());
        };
    }

    private static int find(CommandContext<CommandSourceStack> ctx, String kind) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = ctx.getSource().getLevel();
        if (!PlanetGravityLink.isGalaxy(level)) {
            ctx.getSource().sendFailure(Component.literal("This world has no planets."));
            return 0;
        }
        Galaxy seed = Galaxy.of(level);
        int cellX = GalaxyLayout.cellOf(player.getX());
        int cellY = GalaxyLayout.cellOf(player.getY());
        int cellZ = GalaxyLayout.cellOf(player.getZ());
        Planet found = null;
        double best = Double.MAX_VALUE;
        for (int dx = -FIND_CELLS; dx <= FIND_CELLS; dx++) {
            for (int dy = -FIND_CELLS; dy <= FIND_CELLS; dy++) {
            for (int dz = -FIND_CELLS; dz <= FIND_CELLS; dz++) {
                List<Planet> cell = GalaxyLayout.planetsInCell(seed, cellX + dx, cellY + dy, cellZ + dz);
                if (cell.isEmpty() || !matches(cell, kind)) {
                    continue;
                }
                Planet planet = switch (kind) {
                    case "caves" -> cell.stream().filter(Planet::caves).findFirst().orElseThrow();
                    case "trees" -> cell.stream().filter(p -> !p.trees().isEmpty()).findFirst().orElseThrow();
                    case "ember" -> cell.stream().filter(p -> Shrines.of(p) == Shrines.Kind.EMBER)
                            .findFirst().orElseThrow();
                    case "gate" -> cell.stream().filter(p -> Shrines.of(p) == Shrines.Kind.GATE)
                            .findFirst().orElseThrow();
                    case "void", "chorus", "crimson", "warped", "soul" -> cell.stream()
                            .filter(p -> p.theme().displayName().equals(kind)).findFirst().orElseThrow();
                    case "lava" -> cell.stream().filter(p -> p.hasSea() || p.lavaLake() != null).findFirst().orElseThrow();
                    case "obsidian" -> cell.stream().filter(Planet::hasObsidianHeart).findFirst().orElseThrow();
                    case "ocean", "water" -> cell.stream().filter(p -> p.hasSea()).findFirst().orElseThrow();
                    default -> cell.get(0);
                };
                double distance = planet.center().distanceToSqr(player.position());
                if (distance < best && distance > 1.0) {
                    best = distance;
                    found = planet;
                }
            }
            }
        }
        if (found == null) {
            ctx.getSource().sendFailure(Component.literal("No " + kind + " planet near here. Travel further and try again."));
            return 0;
        }
        Vec3 spot = found.landingSpot();
        if (Shrines.of(found) == Shrines.Kind.GATE) {
            // On the edge of the gate's platform, outside its ring of frames.
            BlockPos platform = Shrines.platformCenter(found);
            spot = new Vec3(platform.getX() + 0.5, platform.getY() + 1, platform.getZ() - Shrines.GATE_HALF + 0.5);
        } else if (Shrines.of(found) == Shrines.Kind.EMBER || Shrines.of(found) == Shrines.Kind.VOID) {
            // Beside the shrine's spawner or chest, on its platform.
            BlockPos platform = Shrines.platformCenter(found);
            spot = new Vec3(platform.getX() + 1.5, platform.getY() + 1, platform.getZ() - 0.5);
        }
        PlanetGravityLink.addPlanetsAround(level, spot, true);
        player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), player.getYRot(), 0.0F, true);
        Planet planet = found;
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "Landed on a %s %s planet (%s), center %.0f %.0f %.0f.", planet.theme().displayName(),
                planet.shape().getSerializedName(), kind, planet.center().x, planet.center().y, planet.center().z)),
                false);
        return 1;
    }

    /** Puts you on the nearest linked Launch Bloom leaf (or Homeward Bloom leaf), ready to crouch and jump. */
    private static int findBloom(CommandContext<CommandSourceStack> ctx, boolean home) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = ctx.getSource().getLevel();
        if (!PlanetGravityLink.isGalaxy(level)) {
            ctx.getSource().sendFailure(Component.literal("This world has no planets."));
            return 0;
        }
        Galaxy seed = Galaxy.of(level);
        Blooms.Leaf found = null;
        double best = Double.MAX_VALUE;
        for (Planet planet : GalaxyLayout.planetsNear(seed, player.position(), home ? FIND_CELLS : 3)) {
            if (home && !Blooms.isHomeward(seed, planet)) {
                continue;
            }
            var bloom = Blooms.bloom(seed, planet);
            if (bloom.isEmpty()) {
                continue;
            }
            for (Blooms.Leaf leaf : bloom.get().leaves()) {
                double distance = leaf.standSpot().distanceToSqr(player.position());
                if ((home ? leaf.home() : leaf.linked()) && distance < best && distance > 4.0) {
                    best = distance;
                    found = leaf;
                }
            }
        }
        if (found == null) {
            ctx.getSource().sendFailure(Component.literal((home ? "No Homeward Bloom" : "No Launch Bloom")
                    + " near here. Travel further and try again."));
            return 0;
        }
        Vec3 spot = found.standSpot().add(found.up().getUnitVec3().scale(0.05));
        PlanetGravityLink.addPlanetsAround(level, spot, true);
        player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), player.getYRot(), 0.0F, true);
        Blooms.Leaf leaf = found;
        if (home) {
            ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                    "On a Homeward Bloom leaf at %d %d %d. Crouch to see the way home, then jump.",
                    leaf.pad().getX(), leaf.pad().getY(), leaf.pad().getZ())), false);
            return 1;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "On a Launch Bloom leaf at %d %d %d, linked to a %s planet. Crouch to see the arc, then jump.",
                leaf.pad().getX(), leaf.pad().getY(), leaf.pad().getZ(), leaf.partner().theme().displayName())), false);
        return 1;
    }

    private static int go(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!SpawnPlanet.toSpawnPlanet(player)) {
            ctx.getSource().sendFailure(Component.literal(
                    "The overworld has no planets. Is Galaxy Generation installed on the server, and was the world made with it?"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Back on the spawn planet."), false);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        if (!PlanetGravityLink.isGalaxy(level)) {
            ctx.getSource().sendSuccess(() -> Component.literal("This world has no planets."), false);
            return 0;
        }
        Vec3 pos = ctx.getSource().getPosition();
        Sector sector = Sector.at(Galaxy.of(level), pos.x, pos.z);
        StringBuilder text = new StringBuilder(String.format(
                "Sector %d, %d (%d blocks wide): planets reach %d blocks above and below y %d, common planets: %s.",
                sector.x(), sector.z(), Sector.SIZE, sector.thickness(), Sector.CENTER_Y, describe(sector)));
        GalaxyLayout.planetsNear(Galaxy.of(level), pos, 1)
                .stream()
                .min(java.util.Comparator.comparingDouble(p -> p.gravityField().distanceToSurface(pos)))
                .ifPresent(planet -> text.append(String.format(
                        " Nearest planet: %s %s, %s %.1f, gravity %.2f%s, center %.1f %.1f %.1f.",
                        planet.theme().displayName(), planet.shape().getSerializedName(),
                        planet.shape().getSerializedName().equals("cube") ? "half size" : "radius",
                        planet.radius(), planet.strength(), planet.caves() ? ", has caves" : "",
                        planet.center().x, planet.center().y, planet.center().z)));
        ctx.getSource().sendSuccess(() -> Component.literal(text.toString()), false);
        return 1;
    }

    /**
     * Light and spawning at a block: how bright it is, whether space light reaches it directly,
     * and which mobs the planet there can spawn. For checking dark caves and spawn lists.
     */
    private static int light(CommandContext<CommandSourceStack> ctx, BlockPos pos) {
        ServerLevel level = ctx.getSource().getLevel();
        int sky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos);
        int block = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos);
        StringBuilder text = new StringBuilder(String.format("At %d %d %d: space light %d, block light %d (%s).",
                pos.getX(), pos.getY(), pos.getZ(), sky, block,
                block == 0 && sky <= 7 ? "dark enough for monsters" : "too bright for monsters"));
        if (PlanetGravityLink.isGalaxy(level)) {
            Planet planet = PlanetMobs.planetAt(Galaxy.of(level), pos);
            if (planet == null) {
                text.append(" Open space, nothing spawns here.");
            } else {
                text.append(String.format(" %s planet, %s.", planet.theme().displayName(),
                        planet.coversSky(pos.getX(), pos.getY(), pos.getZ()) ? "inside its ground" : "open to space"));
                for (net.minecraft.world.entity.MobCategory category : new net.minecraft.world.entity.MobCategory[] {
                        net.minecraft.world.entity.MobCategory.MONSTER, net.minecraft.world.entity.MobCategory.CREATURE}) {
                    List<String> names = PlanetMobs.mobsFor(planet.theme(), category).unwrap().stream()
                            .map(w -> net.minecraft.world.entity.EntityType.getKey(w.value().type()).getPath())
                            .toList();
                    text.append(String.format(" %s: %s.", category == net.minecraft.world.entity.MobCategory.MONSTER
                            ? "Monsters" : "Animals", names.isEmpty() ? "none" : String.join(", ", names)));
                }
            }
        }
        ctx.getSource().sendSuccess(() -> Component.literal(text.toString()), false);
        return sky;
    }

    static String describe(Sector sector) {
        return String.join(", ", sector.favorites().stream().map(PlanetTheme::displayName).toList());
    }
}
