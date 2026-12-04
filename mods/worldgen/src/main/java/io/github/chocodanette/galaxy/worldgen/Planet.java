package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityField;
import io.github.chocodanette.galaxy.gravity.GravityMath;

/**
 * One generated planet: where it is, its size and shape, what it's made of and how strongly
 * it pulls. Everything about it comes from its seed, so it is the same every time it's built.
 *
 * @param seed      decides the hills, caves, trees and ore spots of this planet
 * @param center    center of the planet, at the middle of a block
 * @param radius    for a sphere or hollow planet, its (average) radius; for a cube, half its
 *                  side length (blocks)
 * @param shape     sphere, cube or hollow
 * @param theme     what it's made of
 * @param bumpiness how hilly a sphere is, as a share of its radius (0 = perfectly round)
 * @param strength  gravity compared to normal (1.0 = normal)
 * @param caves     whether tunnels wind through the inside
 */
public record Planet(long seed, Vec3 center, double radius, GravityField.Shape shape, PlanetTheme theme,
                     double bumpiness, double strength, boolean caves) {
    /** How deep the soil layer under the surface goes, in blocks. */
    static final double SOIL_DEPTH = 4.0;
    /** Soil depth in the thin shell of a hollow planet, so there's still some rock. */
    private static final double HOLLOW_SOIL_DEPTH = 2.0;
    /** How bumpy the hills are: smaller is broader hills. */
    private static final double HILL_FREQUENCY = 2.4;
    /** Below this "up" amount, a sphere's surface uses the side block (see {@link PlanetTheme}). */
    private static final double TOP_THRESHOLD = 0.45;

    /** A planet without caves. */
    public Planet(long seed, Vec3 center, double radius, GravityField.Shape shape, PlanetTheme theme,
            double bumpiness, double strength) {
        this(seed, center, radius, shape, theme, bumpiness, strength, false);
    }

    /** Farthest a block of this planet's ground can be from its center along any axis. */
    public double extent() {
        return shape == GravityField.Shape.SPHERE || shape == GravityField.Shape.ROUNDED_CUBE
                ? radius * extentFactor(theme, bumpiness)
                : radius;
    }

    /**
     * How far a sphere or rounded cube reaches, as a multiple of its radius: its hills, or for
     * a deep water planet, its ocean.
     */
    static double extentFactor(PlanetTheme theme, double bumpiness) {
        return 1.0 + Math.max(bumpiness, theme.deepSea() ? DEEP_SEA : 0.0);
    }

    /** Farthest anything of this planet reaches, trees included. */
    public double reach() {
        // Trees and Launch Blooms both stay within this height above the ground.
        return extent() + Trees.MAX_HEIGHT;
    }

    /** How far the gravity reaches from the center: a bit more for bigger planets. */
    public double gravityRange() {
        if (isGateway()) {
            // Stops short of the planets next to it, so their ground stays normal.
            return extent() + GalaxyLayout.GATEWAY_GAP - 1.5;
        }
        return extent() + 10.0 + Math.min(radius * 0.5, 20.0);
    }

    /** A giant planet, filling a whole block of cells (see {@link GalaxyLayout#giantInGroup}). */
    public boolean isGiant() {
        return radius >= GalaxyLayout.MIN_GIANT_RADIUS;
    }

    /** The gravity field the Gravity mod uses to pull players and mobs toward this planet. */
    public GravityField gravityField() {
        return new GravityField(center, radius, gravityRange(), strength, shape, isGateway() ? GATEWAY_HOVER : 0.0);
    }

    /** How high above a gateway planet you float, in blocks (feet to ground). */
    public static final double GATEWAY_HOVER = 3.0;

    /**
     * True for a tiny gateway planet: you can't land on it, you float around it instead (see
     * {@link GravityField#hover}), so a row of them makes a floating path between two planets.
     */
    public boolean isGateway() {
        return radius <= GalaxyLayout.MAX_GATEWAY_RADIUS;
    }

    /**
     * What the block at this position is made of, or null for empty space (or a cave).
     * Safe to call from several threads at once.
     */
    public Material materialAt(int x, int y, int z) {
        Material material = materialAt(x, y, z, true);
        if (material == null && hasLakes() && lakes().dams().contains(net.minecraft.core.BlockPos.asLong(x, y, z))) {
            return Material.TOP;
        }
        return material;
    }

    private Material materialAt(int x, int y, int z, boolean carve) {
        double dx = x + 0.5 - center.x;
        double dy = y + 0.5 - center.y;
        double dz = z + 0.5 - center.z;
        double depth;
        boolean onTop;
        double inner;
        double soilDepth = SOIL_DEPTH;
        if (shape == GravityField.Shape.CUBE) {
            double ax = Math.abs(dx);
            double ay = Math.abs(dy);
            double az = Math.abs(dz);
            double far = Math.max(ax, Math.max(ay, az));
            depth = radius - far;
            onTop = dy > 0 && ay >= ax && ay >= az;
            inner = Math.min(1.0, depth / radius);
        } else if (shape == GravityField.Shape.ROUNDED_CUBE) {
            // Distance from a smaller, sharp cube inside: the faces are flat and the edges round.
            double bevel = GravityField.roundedBevel(radius);
            double core = radius - bevel;
            double qx = clamp(dx, core);
            double qy = clamp(dy, core);
            double qz = clamp(dz, core);
            double ex = dx - qx;
            double ey = dy - qy;
            double ez = dz - qz;
            double out = Math.sqrt(ex * ex + ey * ey + ez * ez);
            if (out > bevel + bumpiness * radius + 1.0) {
                return null;
            }
            // Hills rise straight out of each face, following the point under them on the inner cube.
            double surface = bevel;
            if (bumpiness > 0) {
                double f = HILL_FREQUENCY / Math.max(radius, 1.0);
                surface += bumpiness * radius * Hashing.smoothNoise(seed, qx * f, qy * f, qz * f);
            }
            if (out > 1.0e-9) {
                depth = surface - out;
                onTop = ey / out > TOP_THRESHOLD;
            } else {
                double far = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
                depth = surface + core - far;
                onTop = false;
            }
            inner = Math.min(1.0, depth / radius);
        } else if (shape == GravityField.Shape.HOLLOW) {
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance > radius) {
                return null;
            }
            double cavity = innerRadius();
            if (distance < CORE_SUN_RADIUS) {
                return Material.GLOW;
            }
            double outerDepth = radius - distance;
            double innerDepth = distance - cavity;
            double wallDepth = Math.sqrt(dx * dx + dz * dz) - GravityField.hollowTunnelRadius(radius);
            depth = Math.min(outerDepth, Math.min(innerDepth, wallDepth));
            if (depth < 0) {
                return null;
            }
            if (depth < 1.0 && innerDepth < 1.0 && depth == innerDepth) {
                // The inner ground: lit here and there by glowing patches, since no light gets in.
                if (Hashing.unit(seed ^ 0x3C6EF372FE94F82BL, x, y, z) < HOLLOW_GLOW_CHANCE) {
                    return Material.GLOW;
                }
                return theme.topFalls() ? Material.SIDE : Material.TOP;
            }
            onTop = depth == outerDepth && dy / distance > TOP_THRESHOLD;
            inner = Math.min(1.0, depth / (GravityField.hollowShellThickness(radius) / 2.0));
            soilDepth = HOLLOW_SOIL_DEPTH;
        } else if (shape == GravityField.Shape.HOLLOW_CUBE || shape == GravityField.Shape.DONUT
                || shape == GravityField.Shape.PLATE) {
            // Solid within a set thickness of a middle shape (the gravity's pull point): a box
            // shell, a ring or a flat disc.
            boolean hollow = shape == GravityField.Shape.HOLLOW_CUBE;
            if (hollow && Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) < CORE_SUN_RADIUS) {
                return Material.GLOW;
            }
            GravityField field = gravityField();
            Vec3 pos = new Vec3(x + 0.5, y + 0.5, z + 0.5);
            Vec3 core = field.pullPoint(pos);
            double thickness = pos.distanceTo(core) - field.distanceToSurface(pos);
            depth = -field.distanceToSurface(pos);
            if (depth < 0) {
                return null;
            }
            Vec3 out = pos.subtract(core);
            double outLength = out.length();
            boolean insideBox = hollow && Math.max(Math.abs(core.x - center.x),
                    Math.max(Math.abs(core.y - center.y), Math.abs(core.z - center.z)))
                    > Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
            if (hollow && insideBox && depth < 1.0) {
                // The inner ground: lit here and there by glowing patches, since no light gets in.
                if (Hashing.unit(seed ^ 0x3C6EF372FE94F82BL, x, y, z) < HOLLOW_GLOW_CHANCE) {
                    return Material.GLOW;
                }
                return theme.topFalls() ? Material.SIDE : Material.TOP;
            }
            onTop = outLength > 1.0e-6 && out.y / outLength > TOP_THRESHOLD;
            inner = Math.min(1.0, depth / Math.max(1.0, thickness));
            if (hollow) {
                soilDepth = HOLLOW_SOIL_DEPTH;
            }
        } else {
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance > extent()) {
                return null;
            }
            depth = surfaceRadius(dx, dy, dz, distance) - distance;
            onTop = distance > 0 && dy / distance > TOP_THRESHOLD;
            inner = Math.min(1.0, depth / radius);
        }
        if (depth < 0) {
            return null;
        }
        if (carve && caves && isCave(x, y, z, depth, inner)) {
            return null;
        }
        if (depth < 1.0) {
            if (hasWater() && seaGap(dx, dy, dz) > SEABED_COVER) {
                return seabedAt(x, y, z);
            }
            return onTop ? Material.TOP : Material.SIDE;
        }
        if (depth < soilDepth) {
            return Material.SOIL;
        }

        // 0 just under the soil, 1 at the very center.
        if (inner > 0.7 && hasObsidianHeart()) {
            return Material.HEART;
        }
        Material rock = inner > 0.7 ? Material.CORE : inner > 0.4 ? Material.DEEP : Material.STONE;
        Material.Ore ore = oreAt(x, y, z, inner);
        return ore == null ? rock : Material.ore(ore, rock != Material.STONE);
    }

    /**
     * Whether this block lies inside the planet's ground, out of direct space light: below
     * the surface (caves included, as if they weren't dug), or anywhere inside a hollow planet.
     * Light reaches such a block only by spreading in from an opening (see the Gravity mod's
     * PlanetSky).
     */
    public boolean coversSky(int x, int y, int z) {
        double dx = Math.abs(x + 0.5 - center.x);
        double dy = Math.abs(y + 0.5 - center.y);
        double dz = Math.abs(z + 0.5 - center.z);
        if (Math.max(dx, Math.max(dy, dz)) > extent() + 1.0) {
            return false;
        }
        if (shape == GravityField.Shape.HOLLOW) {
            return dx * dx + dy * dy + dz * dz < radius * radius;
        }
        if (shape == GravityField.Shape.HOLLOW_CUBE) {
            return Math.max(dx, Math.max(dy, dz)) < radius;
        }
        return materialAt(x, y, z, false) != null;
    }

    private static double clamp(double value, double limit) {
        return Math.max(-limit, Math.min(limit, value));
    }

    /** For a hollow planet, the radius of the open space inside. */
    public double innerRadius() {
        return gravityField().innerRadius();
    }

    // ---------------------------------------------------------------- hollow planets

    /** Size of the little glowing "sun" floating in the middle of a hollow planet. */
    static final double CORE_SUN_RADIUS = 1.8;
    /** Share of a hollow planet's inner ground that glows. */
    static final double HOLLOW_GLOW_CHANCE = 0.025;

    // ---------------------------------------------------------------- caves

    /** Size of the cave pattern: bigger means longer, more spread out tunnels. */
    private static final double CAVE_SCALE = 11.0;
    /** How wide tunnels are; tuned so a tunnel is about 2 to 4 blocks across. */
    private static final double CAVE_WIDTH = 0.24;

    /**
     * Caves are long winding tunnels: a spot is open where two smooth noise patterns are both
     * close to zero, which happens along lines. A third, broader pattern decides which parts
     * of the planet have tunnels at all, and where a tunnel may break through the surface.
     */
    private boolean isCave(int x, int y, int z, double depth, double inner) {
        if (inner > 0.8) {
            return false;
        }
        // Sand and gravel would pour into a tunnel right under them, and a sea would drain into
        // it, so keep a roof there.
        if ((theme.topFalls() || theme.hasSea() || hasLakes()) && depth < SOIL_DEPTH + 1.0) {
            return false;
        }
        double f = 1.0 / CAVE_SCALE;
        double zone = Hashing.smoothNoise(seed ^ 0x1F83D9ABFB41BD6BL, x * f * 0.6, y * f * 0.6, z * f * 0.6);
        if (zone < -0.25) {
            return false;
        }
        if (depth < 3.0 && zone < 0.25) {
            return false;
        }
        double a = Hashing.smoothNoise(seed ^ 0x5BE0CD19137E2179L, x * f, y * f, z * f);
        if (Math.abs(a) >= CAVE_WIDTH) {
            return false;
        }
        double b = Hashing.smoothNoise(seed ^ 0x9B05688C2B3E6C1FL, x * f, y * f, z * f);
        return a * a + b * b < CAVE_WIDTH * CAVE_WIDTH;
    }

    /**
     * Share of cave spots next to rock that get glow lichen. Kept rare so most of a cave stays
     * dark enough for monsters, like vanilla caves; lichen just marks the way here and there.
     */
    static final double LICHEN_CHANCE = 0.006;

    /**
     * For a spot inside a cave, the side of it that glow lichen clings to, or null for no
     * lichen. Lichen can hang on any side, so it fits planets where "down" changes.
     */
    public Direction lichenAt(int x, int y, int z) {
        if (!caves || materialAt(x, y, z) != null || materialAt(x, y, z, false) == null) {
            return null;
        }
        double roll = Hashing.unit(seed ^ 0x510E527FADE682D1L, x, y, z);
        if (roll >= LICHEN_CHANCE) {
            return null;
        }
        Direction[] sides = Direction.values();
        int start = (int) (roll / LICHEN_CHANCE * sides.length);
        for (int i = 0; i < sides.length; i++) {
            Direction side = sides[(start + i) % sides.length];
            if (materialAt(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ()) != null) {
                return side;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- seas

    /**
     * Where the sea's surface sits, as a share of the hills' height above the plain ground:
     * hills taller than this rise out of the sea as islands.
     */
    static final double SEA_LEVEL = 0.15;
    /** How deep a deep water planet's ocean is above its plain ground, as a share of its radius. */
    static final double DEEP_SEA = 0.8;
    /** A ground block with at least this much sea above its middle is seabed, not grass. */
    private static final double SEABED_COVER = 0.5;
    /** Share of the seabed that is the theme's other seabed block (clay, obsidian). */
    private static final double SEABED_PATCH_CHANCE = 0.12;

    /**
     * Whether this planet has a sea: water and lava planets, apart from hollow ones (no
     * outside to hold it), sharp cubes (no hills, so no islands) and floating gateway planets.
     */
    public boolean hasSea() {
        return theme.hasSea() && !isGateway()
                && (shape == GravityField.Shape.SPHERE || shape == GravityField.Shape.ROUNDED_CUBE);
    }

    /** Where lakes' surface sits, as a share of the hills' height around the plain ground (below it: only valleys fill). */
    static final double LAKE_LEVEL = -0.1;

    /**
     * Whether this planet has lakes: water in its low valleys, between dry ground and an island
     * sea (verdant planets). Same rules as a sea for which planets can hold one.
     */
    public boolean hasLakes() {
        return theme.hasLakes() && !isGateway() && bumpiness > 0
                && (shape == GravityField.Shape.SPHERE || shape == GravityField.Shape.ROUNDED_CUBE);
    }

    /** Whether open water or lava lies outside the ground somewhere (a sea or lakes). */
    boolean hasWater() {
        return hasSea() || hasLakes();
    }

    /** The block of the sea or lakes. */
    public net.minecraft.world.level.block.Block liquidBlock() {
        return theme.hasSea() ? theme.liquid() : Blocks.WATER;
    }

    /**
     * How far below the sea's surface a point is, in blocks (negative above it). The surface
     * has the same shape as the planet without its hills.
     */
    double seaGap(double dx, double dy, double dz) {
        double rise = theme.deepSea() ? radius * DEEP_SEA
                : bumpiness * radius * (hasSea() ? SEA_LEVEL : LAKE_LEVEL);
        if (shape == GravityField.Shape.ROUNDED_CUBE) {
            double bevel = GravityField.roundedBevel(radius);
            double core = radius - bevel;
            double ex = dx - clamp(dx, core);
            double ey = dy - clamp(dy, core);
            double ez = dz - clamp(dz, core);
            return bevel + rise - Math.sqrt(ex * ex + ey * ey + ez * ez);
        }
        return radius + rise - Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Whether this block is open sea (water or lava). Caves stay dry: only space outside the
     * ground counts, never a tunnel inside it.
     */
    public boolean liquidAt(int x, int y, int z) {
        if (!hasWater()) {
            return false;
        }
        if (hasLakes()) {
            return lakeWater().contains(net.minecraft.core.BlockPos.asLong(x, y, z));
        }
        return rawLiquidAt(x, y, z);
    }

    /** Below the sea's or lakes' surface and outside the ground. */
    private boolean rawLiquidAt(int x, int y, int z) {
        double gap = seaGap(x + 0.5 - center.x, y + 0.5 - center.y, z + 0.5 - center.z);
        return gap > 0 && materialAt(x, y, z, false) == null;
    }

    /** A planet's lake water and the dams that keep it in. */
    private record Lakes(it.unimi.dsi.fastutil.longs.LongOpenHashSet water, it.unimi.dsi.fastutil.longs.LongOpenHashSet dams) {
    }

    private static final Map<Planet, Lakes> LAKES = new ConcurrentHashMap<>();

    private it.unimi.dsi.fastutil.longs.LongOpenHashSet lakeWater() {
        return lakes().water();
    }

    /**
     * Every water block of this planet's lakes, and the dams around them. Where the ground
     * curves away under a lake (over a rounded edge), the water would pour off into space, so
     * each spot where a lake block has no ground or water under it or beside it (seen with the
     * planet's "down" there, the way the water flows) gets a block of ground: a little grassy
     * rim along the lake's edge.
     */
    private Lakes lakes() {
        Lakes cached = LAKES.get(this);
        if (cached != null) {
            return cached;
        }
        Lakes found = findLakes();
        if (LAKES.size() > TREE_CACHE_LIMIT) {
            LAKES.clear();
        }
        LAKES.put(this, found);
        return found;
    }

    private Lakes findLakes() {
        it.unimi.dsi.fastutil.longs.LongOpenHashSet water = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        double deepest = bumpiness * radius * 3.0 + 4.0;
        int reach = (int) Math.ceil(extent()) + 1;
        int cx = (int) Math.floor(center.x);
        int cy = (int) Math.floor(center.y);
        int cz = (int) Math.floor(center.z);
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int y = cy - reach; y <= cy + reach; y++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    double gap = seaGap(x + 0.5 - center.x, y + 0.5 - center.y, z + 0.5 - center.z);
                    if (gap > 0 && gap <= deepest && materialAt(x, y, z, false) == null) {
                        water.add(net.minecraft.core.BlockPos.asLong(x, y, z));
                    }
                }
            }
        }
        it.unimi.dsi.fastutil.longs.LongOpenHashSet dams = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (it.unimi.dsi.fastutil.longs.LongIterator it = water.iterator(); it.hasNext();) {
            long key = it.nextLong();
            int x = net.minecraft.core.BlockPos.getX(key);
            int y = net.minecraft.core.BlockPos.getY(key);
            int z = net.minecraft.core.BlockPos.getZ(key);
            Direction up = upAt(x, y, z);
            for (Direction side : Direction.values()) {
                if (side == up) {
                    continue;
                }
                int nx = x + side.getStepX();
                int ny = y + side.getStepY();
                int nz = z + side.getStepZ();
                long next = net.minecraft.core.BlockPos.asLong(nx, ny, nz);
                if (!water.contains(next) && materialAt(nx, ny, nz, true) == null) {
                    dams.add(next);
                }
            }
        }
        return new Lakes(water, dams);
    }

    private Material seabedAt(int x, int y, int z) {
        double patch = Hashing.smoothNoise(seed ^ 0x2F2D3A6B9C1E4F57L, x / 3.0, y / 3.0, z / 3.0);
        return patch > 1.0 - 2.0 * SEABED_PATCH_CHANCE ? Material.SEABED_PATCH : Material.SEABED;
    }

    // ---------------------------------------------------------------- plants

    /** Share of open surface spots that grow a plant, on planets that have plants. */
    static final double PLANT_CHANCE = 0.15;
    /** Share of those plants that are starblooms instead of grass. */
    static final double BLOOM_SHARE = 0.12;

    /** A plant growing at a spot: which one, and which way it grows. */
    public record PlantSpot(boolean bloom, Direction up) {
    }

    /**
     * The plant growing in this empty spot, or null. Plants stand on the surface and grow
     * away from it, on every side of the planet (and on the inside of hollow ones).
     */
    public PlantSpot plantAt(int x, int y, int z) {
        if (!theme.hasPlants()) {
            return null;
        }
        Direction up = upAt(x, y, z);
        Material below = materialAt(x - up.getStepX(), y - up.getStepY(), z - up.getStepZ());
        if (below != Material.TOP && below != Material.SIDE) {
            return null;
        }
        if (materialAt(x, y, z) != null || liquidAt(x, y, z)) {
            return null;
        }
        double roll = Hashing.unit(seed ^ 0x6A09E667F3BCC909L, x, y, z);
        if (roll >= PLANT_CHANCE) {
            return null;
        }
        return new PlantSpot(roll < PLANT_CHANCE * BLOOM_SHARE, up);
    }

    /** The block side that points most "up" at this spot, following the planet's gravity. */
    Direction upAt(int x, int y, int z) {
        double dx = x + 0.5 - center.x;
        double dy = y + 0.5 - center.y;
        double dz = z + 0.5 - center.z;
        if (shape == GravityField.Shape.SPHERE) {
            return Direction.getApproximateNearest(dx, dy, dz);
        }
        Vec3 pos = new Vec3(x + 0.5, y + 0.5, z + 0.5);
        Vec3 down = GravityMath.downDirection(gravityField(), pos, GravityMath.VANILLA_DOWN);
        return Direction.getApproximateNearest(-down.x, -down.y, -down.z);
    }

    // ---------------------------------------------------------------- trees

    // ---------------------------------------------------------------- obsidian and lava (for nether portals)

    /** Share of rocky and canyon planets with an obsidian heart. */
    static final double OBSIDIAN_HEART_CHANCE = 0.5;
    /** Share of big enough dune planets with a small lava lake on top. */
    static final double LAVA_LAKE_CHANCE = 0.4;
    /** Smallest dune planet (half size or radius) with room for a lava lake beside its landing spot. */
    static final double MIN_LAVA_LAKE_RADIUS = 12.0;
    /** How far the lava lake's middle is from the top middle of the planet, along the ground. */
    static final double LAVA_LAKE_OFFSET = 6.0;

    private static boolean isSolidShape(GravityField.Shape shape) {
        return shape == GravityField.Shape.SPHERE || shape == GravityField.Shape.CUBE
                || shape == GravityField.Shape.ROUNDED_CUBE;
    }

    /**
     * Whether this planet's core is obsidian instead of its usual rock: half of the rocky and
     * canyon planets. The overworld has no Nether planets any more, so this is where obsidian
     * for nether portals comes from (with a diamond pickaxe).
     */
    public boolean hasObsidianHeart() {
        return (theme == PlanetTheme.ROCKY || theme == PlanetTheme.CANYON) && isSolidShape(shape) && radius >= 8.0
                && Hashing.unit(seed ^ 0x0B51D1A4L, 0, 0, 0) < OBSIDIAN_HEART_CHANCE;
    }

    /** Share of big enough verdant planets with a small pond on top. */
    static final double POND_CHANCE = 0.5;

    /**
     * A small lake sunk into the top of a planet, a few blocks from its landing spot: lava on
     * dune planets, water (a pond) on verdant planets. The liquid fills the blocks at
     * {@code level} and just under it, in a round pool.
     */
    public record Lake(int x, int z, int level, int radius, boolean water) {
        boolean covers(int px, int pz) {
            int dx = px - x;
            int dz = pz - z;
            return dx * dx + dz * dz <= radius * radius + 1;
        }
    }

    private static final Map<Planet, java.util.Optional<Lake>> LAKE_CACHE = new ConcurrentHashMap<>();

    /** This planet's lake (lava or water), or null for none. */
    public Lake lake() {
        boolean water;
        if (theme == PlanetTheme.DUNE) {
            water = false;
        } else if (theme == PlanetTheme.VERDANT) {
            water = true;
        } else {
            return null;
        }
        if (isGateway() || !isSolidShape(shape) || radius < MIN_LAVA_LAKE_RADIUS) {
            return null;
        }
        double chance = water ? POND_CHANCE : LAVA_LAKE_CHANCE;
        if (Hashing.unit(seed ^ (water ? 0x90AD90ADL : 0x1A7A1A7AL), 0, 0, 0) >= chance) {
            return null;
        }
        java.util.Optional<Lake> cached = LAKE_CACHE.get(this);
        if (cached == null) {
            if (LAKE_CACHE.size() > TREE_CACHE_LIMIT) {
                LAKE_CACHE.clear();
            }
            cached = java.util.Optional.ofNullable(findLake(water, 1));
            LAKE_CACHE.put(this, cached);
        }
        return cached.orElse(null);
    }

    /** This planet's lava lake, or null for none. Only some big dune planets have one. */
    public Lake lavaLake() {
        Lake lake = lake();
        return lake != null && !lake.water() ? lake : null;
    }

    /** This planet's pond, or null for none. Some big verdant planets have one. */
    public Lake pond() {
        Lake lake = lake();
        return lake != null && lake.water() ? lake : null;
    }

    /**
     * Where the lake goes: a spot on the top face, with ground at least as high as the liquid
     * all around it, so it stays in its pool. Tries a few spots; null when the top is too bumpy.
     */
    private Lake findLake(boolean water, int tries) {
        int lakeRadius = radius >= 40 ? 4 : radius >= 16 ? 3 : 2;
        double offset = LAVA_LAKE_OFFSET + (lakeRadius - 2);
        for (int attempt = 0; attempt < tries; attempt++) {
            double angle = Hashing.unit(seed ^ 0x1A7EA4C3L, attempt, 0, 0) * Math.PI * 2.0;
            double reach = offset + attempt / 2;
            int x = (int) Math.floor(center.x + Math.cos(angle) * reach);
            int z = (int) Math.floor(center.z + Math.sin(angle) * reach);
            Lake lake = lakeAt(x, z, lakeRadius, water);
            if (lake != null) {
                return lake;
            }
        }
        return null;
    }

    private Lake lakeAt(int x, int z, int lakeRadius, boolean water) {
        int top = topY(x, z);
        if (top == Integer.MIN_VALUE) {
            return null;
        }
        int level = top - 1;
        for (int dx = -lakeRadius - 1; dx <= lakeRadius + 1; dx++) {
            for (int dz = -lakeRadius - 1; dz <= lakeRadius + 1; dz++) {
                int columnTop = topY(x + dx, z + dz);
                if (columnTop == Integer.MIN_VALUE || columnTop < level
                        || upAt(x + dx, columnTop + 1, z + dz) != Direction.UP) {
                    return null;
                }
                // Solid ground under and around the pool (no cave right under it to drain into).
                for (int y = level - 2; y <= level; y++) {
                    if (materialAt(x + dx, y, z + dz) == null) {
                        return null;
                    }
                }
            }
        }
        return new Lake(x, z, level, lakeRadius, water);
    }

    /** The liquid of the planet's lake at this block (lava or water), or null. */
    public Block lakeLiquidAt(int x, int y, int z) {
        Lake lake = lake();
        if (lake == null || (y != lake.level() && y != lake.level() - 1) || !lake.covers(x, z)) {
            return null;
        }
        return lake.water() ? Blocks.WATER : Blocks.LAVA;
    }

    /** Whether a spot on the top face is in or right beside the lake (no trees there). */
    private boolean nearLake(int x, int z) {
        Lake lake = lake();
        if (lake == null) {
            return false;
        }
        int dx = x - lake.x();
        int dz = z - lake.z();
        int reach = lake.radius() + 3;
        return dx * dx + dz * dz <= reach * reach;
    }

    /** Whether this block is lava of the planet's lava lake. */
    public boolean lavaAt(int x, int y, int z) {
        return lakeLiquidAt(x, y, z) == Blocks.LAVA;
    }

    /** Whether this block is kept open above the lake (ground dug away over the pool). */
    public boolean overLakeAt(int x, int y, int z) {
        Lake lake = lake();
        return lake != null && y > lake.level() && lake.covers(x, z);
    }

    /**
     * One block of a tree. For leaves, {@code distance} is how many steps they are from the
     * nearest trunk block, as vanilla counts it (1 to 6, or 7 when too far), so they decay once
     * the trunk is cut, like vanilla leaves.
     */
    public record TreeBlock(int x, int y, int z, Trees.Part part, Trees.Style style, Direction up, int distance) {
        TreeBlock withDistance(int newDistance) {
            return new TreeBlock(x, y, z, part, style, up, newDistance);
        }
    }

    /** Vanilla's leaf distance limit: leaves this far from any log decay. */
    public static final int LEAF_DECAY_DISTANCE = 7;

    /** Trees are worked out once per planet and kept, since every chunk of it asks. */
    private static final Map<Planet, List<TreeBlock>> TREE_CACHE = new ConcurrentHashMap<>();
    private static final int TREE_CACHE_LIMIT = 512;

    boolean hasTrees() {
        return !theme.treeStyles().isEmpty() && radius >= Trees.MIN_PLANET_RADIUS;
    }

    /**
     * Every tree block of this planet, leaves first and trunks last, so a trunk always wins
     * where two trees touch. Trees grow out of the ground along the planet's "up".
     */
    /** Trees keep this far (along x and z) from the top middle of a planet. */
    static final int LANDING_CLEARING = 4;

    public List<TreeBlock> trees() {
        if (!hasTrees()) {
            return List.of();
        }
        List<TreeBlock> cached = TREE_CACHE.get(this);
        if (cached != null) {
            return cached;
        }
        List<TreeBlock> grown = growTrees();
        if (TREE_CACHE.size() > TREE_CACHE_LIMIT) {
            TREE_CACHE.clear();
        }
        TREE_CACHE.put(this, grown);
        return grown;
    }

    private List<TreeBlock> growTrees() {
        List<Trees.Style> styles = theme.treeStyles();
        boolean hollow = shape == GravityField.Shape.HOLLOW;
        double outerArea = shape == GravityField.Shape.CUBE || shape == GravityField.Shape.ROUNDED_CUBE
                ? 24.0 * radius * radius
                : 4.0 * Math.PI * radius * radius;
        double innerArea = hollow ? 4.0 * Math.PI * innerRadius() * innerRadius() : 0.0;
        int attempts = (int) ((outerArea + innerArea) * theme.treeDensity());
        SplittableRandom random = new SplittableRandom(seed ^ 0x243F6A8885A308D3L);
        List<int[]> roots = new ArrayList<>();
        List<TreeBlock> leaves = new ArrayList<>();
        List<TreeBlock> trunks = new ArrayList<>();
        List<Trees.Piece> pieces = new ArrayList<>();
        // Where players land: the top middle, or the island next to it on planets with water.
        double landingX = Math.floor(center.x);
        double landingZ = Math.floor(center.z);
        if (hasWater()) {
            Vec3 landing = landingSpot();
            landingX = Math.floor(landing.x);
            landingZ = Math.floor(landing.z);
        }

        for (int i = 0; i < attempts; i++) {
            // A random direction from the center, evenly spread over the sphere.
            double uy = random.nextDouble() * 2.0 - 1.0;
            double angle = random.nextDouble() * Math.PI * 2.0;
            double flat = Math.sqrt(1.0 - uy * uy);
            double ux = flat * Math.cos(angle);
            double uz = flat * Math.sin(angle);
            boolean inside = hollow && random.nextDouble() * (outerArea + innerArea) < innerArea;
            Trees.Style style = styles.get(random.nextInt(styles.size()));
            long treeSeed = random.nextLong();

            int[] root = findGround(ux, uy, uz, inside);
            if (root == null) {
                continue;
            }
            Material ground = materialAt(root[0], root[1], root[2]);
            if (ground != Material.TOP && ground != Material.SIDE) {
                continue;
            }
            Direction up = inside
                    ? Direction.getApproximateNearest(-ux, -uy, -uz)
                    : Direction.getApproximateNearest(ux, uy, uz);
            int bx = root[0] + up.getStepX();
            int by = root[1] + up.getStepY();
            int bz = root[2] + up.getStepZ();
            if (materialAt(bx, by, bz) != null || liquidAt(bx, by, bz) || upAt(bx, by, bz) != up
                    || tooClose(roots, root)) {
                continue;
            }
            if (!inside && up == Direction.UP && Math.abs(root[0] - landingX) <= LANDING_CLEARING
                    && Math.abs(root[2] - landingZ) <= LANDING_CLEARING) {
                // The top middle, where players land (the spawn, /galaxy find), stays clear of trees.
                continue;
            }
            if (!inside && up == Direction.UP && nearLake(root[0], root[2])) {
                continue;
            }

            pieces.clear();
            Trees.shape(style, new SplittableRandom(treeSeed), pieces);
            if (!trunkIsClear(root, up, pieces)) {
                continue;
            }
            roots.add(root);
            for (Trees.Piece piece : pieces) {
                int[] at = Trees.place(root, up, piece);
                if (materialAt(at[0], at[1], at[2]) != null) {
                    continue;
                }
                TreeBlock block = new TreeBlock(at[0], at[1], at[2], piece.part(), style, up, 0);
                (piece.part() == Trees.Part.TRUNK ? trunks : leaves).add(block);
            }
        }
        leaves = withLeafDistances(leaves, trunks);
        leaves.addAll(trunks);
        return List.copyOf(leaves);
    }

    /**
     * Works out each leaf's distance to the nearest trunk the way vanilla does: step by step
     * through touching leaves, in any of the six directions (so it works on every side of the
     * planet). Generated trees are placed without block updates, so this has to be known up front.
     */
    private static List<TreeBlock> withLeafDistances(List<TreeBlock> leaves, List<TreeBlock> trunks) {
        Map<Long, Integer> distance = new java.util.HashMap<>();
        java.util.Set<Long> leafSpots = new java.util.HashSet<>();
        for (TreeBlock leaf : leaves) {
            if (leaf.part() != Trees.Part.LIGHT) {
                leafSpots.add(net.minecraft.core.BlockPos.asLong(leaf.x(), leaf.y(), leaf.z()));
            }
        }
        java.util.ArrayDeque<long[]> queue = new java.util.ArrayDeque<>();
        for (TreeBlock trunk : trunks) {
            long key = net.minecraft.core.BlockPos.asLong(trunk.x(), trunk.y(), trunk.z());
            // A trunk wins where it meets a leaf.
            leafSpots.remove(key);
            if (distance.putIfAbsent(key, 0) == null) {
                queue.add(new long[] {trunk.x(), trunk.y(), trunk.z(), 0});
            }
        }
        while (!queue.isEmpty()) {
            long[] at = queue.poll();
            int next = (int) at[3] + 1;
            if (next >= LEAF_DECAY_DISTANCE) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                int x = (int) at[0] + direction.getStepX();
                int y = (int) at[1] + direction.getStepY();
                int z = (int) at[2] + direction.getStepZ();
                long key = net.minecraft.core.BlockPos.asLong(x, y, z);
                if (leafSpots.contains(key) && !distance.containsKey(key)) {
                    distance.put(key, next);
                    queue.add(new long[] {x, y, z, next});
                }
            }
        }
        List<TreeBlock> result = new ArrayList<>(leaves.size());
        for (TreeBlock leaf : leaves) {
            Integer d = distance.get(net.minecraft.core.BlockPos.asLong(leaf.x(), leaf.y(), leaf.z()));
            result.add(leaf.withDistance(d == null ? LEAF_DECAY_DISTANCE : d));
        }
        return result;
    }

    /** The first ground block met when coming in from space (or out from the middle). */
    private int[] findGround(double ux, double uy, double uz, boolean fromInside) {
        int far = (int) Math.ceil(extent()) + 1;
        if (fromInside) {
            for (int k = 0; k <= far; k++) {
                int[] at = along(ux, uy, uz, k);
                Material m = materialAt(at[0], at[1], at[2]);
                if (m != null && m != Material.GLOW) {
                    return at;
                }
            }
            return null;
        }
        for (int k = far; k >= 0; k--) {
            int[] at = along(ux, uy, uz, k);
            if (materialAt(at[0], at[1], at[2]) != null) {
                return at;
            }
        }
        return null;
    }

    private int[] along(double ux, double uy, double uz, double distance) {
        return new int[] {
                (int) Math.floor(center.x + ux * distance),
                (int) Math.floor(center.y + uy * distance),
                (int) Math.floor(center.z + uz * distance)};
    }

    private static boolean tooClose(List<int[]> roots, int[] root) {
        for (int[] other : roots) {
            int dx = other[0] - root[0];
            int dy = other[1] - root[1];
            int dz = other[2] - root[2];
            if (dx * dx + dy * dy + dz * dz < Trees.MIN_SPACING * Trees.MIN_SPACING) {
                return true;
            }
        }
        return false;
    }

    private boolean trunkIsClear(int[] root, Direction up, List<Trees.Piece> pieces) {
        for (Trees.Piece piece : pieces) {
            if (piece.part() == Trees.Part.TRUNK) {
                int[] at = Trees.place(root, up, piece);
                if (materialAt(at[0], at[1], at[2]) != null) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- ground shape

    /** Distance from the center to the surface in this direction, with gentle hills. */
    private double surfaceRadius(double dx, double dy, double dz, double distance) {
        if (bumpiness <= 0 || distance < 1.0e-6) {
            return radius;
        }
        double scale = HILL_FREQUENCY / distance;
        double hills = Hashing.smoothNoise(seed, dx * scale, dy * scale, dz * scale);
        return radius * (1.0 + bumpiness * hills);
    }

    /**
     * Ores come in small clusters: the planet is split into 2x2x2 groups of blocks, a few
     * groups hold an ore, and most blocks of such a group get it.
     */
    private Material.Ore oreAt(int x, int y, int z, double inner) {
        int gx = x >> 1;
        int gy = y >> 1;
        int gz = z >> 1;
        if (Hashing.unit(seed, gx, gy, gz) >= theme.oreChance()) {
            return null;
        }
        if (Hashing.unit(seed ^ 0x5DEECE66DL, x, y, z) >= 0.7) {
            return null;
        }
        int total = 0;
        for (Material.Ore ore : Material.Ore.values()) {
            if (inner >= ore.minDepth) {
                total += theme.oreWeight(ore);
            }
        }
        if (total == 0) {
            return null;
        }
        int pick = (int) (Hashing.unit(seed ^ 0x2545F4914F6CDD1DL, gx, gy, gz) * total);
        for (Material.Ore ore : Material.Ore.values()) {
            if (inner >= ore.minDepth) {
                pick -= theme.oreWeight(ore);
                if (pick < 0) {
                    return ore;
                }
            }
        }
        return null;
    }

    /**
     * The y of the highest block of this planet in a column, or {@link Integer#MIN_VALUE}
     * when the column misses the planet.
     */
    public int topY(int x, int z) {
        int highest = (int) Math.floor(center.y + extent());
        int lowest = (int) Math.floor(center.y - extent());
        for (int y = highest; y >= lowest; y--) {
            if (materialAt(x, y, z) != null) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    /**
     * The block just above the top of the planet, where a player can stand. Hollow planets
     * have their tunnel at the top, so you land a little to the side of it.
     */
    public Vec3 landingSpot() {
        int x = (int) Math.floor(center.x);
        int z = (int) Math.floor(center.z);
        if (shape == GravityField.Shape.HOLLOW || shape == GravityField.Shape.HOLLOW_CUBE) {
            x += (int) Math.ceil(GravityField.hollowTunnelRadius(radius) + 2.0);
        } else if (shape == GravityField.Shape.DONUT) {
            // On top of the ring, not in the hole.
            x += (int) Math.round(radius - GravityField.donutTube(radius));
        }
        if (hasSea() && theme.deepSea()) {
            // Mostly water: arrive floating on the ocean's surface, right above the middle.
            int top = (int) Math.floor(center.y + extent()) + 1;
            for (int y = top; y > center.y; y--) {
                if (liquidAt(x, y, z) || materialAt(x, y, z) != null) {
                    return new Vec3(x + 0.5, y + 1, z + 0.5);
                }
            }
        }
        if (hasWater()) {
            // On an island, not in the sea (which could be lava). Rings outward from the middle.
            int reach = (int) Math.floor(radius * 0.8);
            for (int ring = 0; ring <= reach; ring++) {
                for (int i = -ring; i <= ring; i++) {
                    for (int j = -ring; j <= ring; j++) {
                        if (Math.max(Math.abs(i), Math.abs(j)) != ring) {
                            continue;
                        }
                        int top = topY(x + i, z + j);
                        if (top != Integer.MIN_VALUE && !liquidAt(x + i, top + 1, z + j)) {
                            return new Vec3(x + i + 0.5, top + 1, z + j + 0.5);
                        }
                    }
                }
            }
        }
        return new Vec3(x + 0.5, topY(x, z) + 1, z + 0.5);
    }
}
