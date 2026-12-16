package io.github.chocodanette.galaxy.gravity;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Gives every living entity a {@link GravityFrame} and turns it toward its planet each tick.
 *
 * The frame is not saved or sent over the network: both the server and each player work it
 * out from the same synced planet list, so they agree without extra traffic.
 */
public final class GravityFrames {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, GalaxyGravity.MODID);

    public static final Supplier<AttachmentType<GravityFrame>> FRAME =
            ATTACHMENTS.register("frame", () -> AttachmentType.builder(GravityFrame::new).build());

    private GravityFrames() {
    }

    static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(GravityFrames::onEntityTick);
        NeoForge.EVENT_BUS.addListener(GravityFrames::onEntityTickPost);
        NeoForge.EVENT_BUS.addListener(GravityFrames::onJoin);
    }

    /**
     * A mob that appears on a planet's side (spawned, hatched, or loaded with its chunk) starts
     * already standing on that side. Its frame isn't saved, so it used to start upright and
     * turn over several ticks with its hitbox half inside the ground, getting stuck there.
     */
    private static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || entity instanceof net.minecraft.world.entity.player.Player) {
            return;
        }
        if (!entity.level().isClientSide() && !galaxy$chunksReady(entity)) {
            // Made by world generation while its chunk is still being finished: stand it up
            // on its first tick instead, once the chunks around it can be read.
            WAITING_TO_STAND.add(entity);
            return;
        }
        standOnPlanet(entity);
    }

    /** Mobs that joined before their chunks were ready (see {@link #onJoin}). Server thread only. */
    private static final java.util.Set<LivingEntity> WAITING_TO_STAND =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /**
     * Stands a mob on the planet side it is on: frame and hitbox turned so its feet face the
     * ground. Used when it joins the world, and by the natural spawner before it checks
     * whether the mob fits (an upright hitbox on a planet's underside would be inside the ground).
     */
    public static void standOnPlanet(LivingEntity entity) {
        GravityWorld world = worldFor(entity);
        if (world.fields().isEmpty()) {
            return;
        }
        var pull = GravityMath.pull(world, entity.position(), Double.NaN);
        if (pull.isEmpty() || !pull.get().inField() || pull.get().floating()) {
            return;
        }
        Vec3 down = pull.get().down();
        Direction axis = Direction.getNearest(-down.x, -down.y, -down.z);
        GravityFrame frame = entity.getData(FRAME);
        frame.setPlaced(true);
        if (frame.isFree() || boxAxis(frame) == axis) {
            return;
        }
        frame.snapTo(GravityFrame.standardTurn(axis));
        frame.setStepUp(axis);
        frame.setHoldCenter(pull.get().field().center());
        standUpNewBox(entity, axis);
    }

    /** The entity's frame when it is tilted, otherwise null (vanilla behavior applies). */
    public static @Nullable GravityFrame tilted(Entity entity) {
        if (!(entity instanceof LivingEntity)) {
            return null;
        }
        GravityFrame frame = entity.getExistingDataOrNull(FRAME);
        return frame != null && frame.isTilted() ? frame : null;
    }

    /**
     * Moves a projectile just made by {@code owner} to the owner's real eyes (a little below,
     * along its up). Vanilla starts it at the feet X and Z with the eyes' world Y height.
     */
    public static void startAtEyes(Entity projectile, LivingEntity owner) {
        GravityFrame frame = tilted(owner);
        if (frame != null) {
            net.minecraft.world.phys.Vec3 start = owner.getEyePosition().subtract(frame.up().scale(0.1));
            projectile.setPos(start.x, start.y, start.z);
        }
    }

    /** The entity's frame if it has one (tilted or not), otherwise null. */
    public static @Nullable GravityFrame of(Entity entity) {
        return entity instanceof LivingEntity ? entity.getExistingDataOrNull(FRAME) : null;
    }

    /** The world axis the hitbox stands along: the one closest to the frame's "up". */
    public static Direction boxAxis(GravityFrame frame) {
        Vec3 up = frame.up();
        return Direction.getNearest(up.x, up.y, up.z);
    }

    /**
     * A hitbox of the given size stood up along an axis, with the feet at {@code pos}.
     * For {@link Direction#UP} this is the vanilla box.
     */
    public static AABB orientedBox(Direction axis, double width, double height, Vec3 pos) {
        double w = width / 2.0;
        double minX = pos.x - w, maxX = pos.x + w;
        double minY = pos.y, maxY = pos.y + height;
        double minZ = pos.z - w, maxZ = pos.z + w;
        switch (axis) {
            case DOWN -> { minY = pos.y - height; maxY = pos.y; }
            case EAST -> { minX = pos.x; maxX = pos.x + height; minY = pos.y - w; maxY = pos.y + w; }
            case WEST -> { minX = pos.x - height; maxX = pos.x; minY = pos.y - w; maxY = pos.y + w; }
            case SOUTH -> { minZ = pos.z; maxZ = pos.z + height; minY = pos.y - w; maxY = pos.y + w; }
            case NORTH -> { minZ = pos.z - height; maxZ = pos.z; minY = pos.y - w; maxY = pos.y + w; }
            default -> { }
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /**
     * Grows a box by {@code flat} along the ground and {@code up} along the entity's own "up",
     * like vanilla's {@code inflate(flat, up, flat)} for an upright entity. Vanilla code that
     * reaches around an entity (picking up items, melee reach) assumes world Y is up, which on
     * a planet's side would give a thin reach along one direction of the face.
     */
    public static AABB inflateAlongFrame(Entity entity, AABB box, double flat, double up) {
        GravityFrame frame = tilted(entity);
        if (frame == null) {
            return box.inflate(flat, up, flat);
        }
        Direction.Axis axis = boxAxis(frame).getAxis();
        return box.inflate(axis == Direction.Axis.X ? up : flat, axis == Direction.Axis.Y ? up : flat,
                axis == Direction.Axis.Z ? up : flat);
    }

    /**
     * The block an entity stands in: its feet cell along its own "up". On a planet's
     * underside (or west or north side) the feet sit exactly on the boundary of the block
     * they stand on, so vanilla's {@code blockPosition()} names the ground instead.
     */
    public static BlockPos feetBlock(Entity entity) {
        GravityFrame frame = tilted(entity);
        if (frame == null) {
            return entity.blockPosition();
        }
        return BlockPos.containing(entity.position().add(Vec3.atLowerCornerOf(boxAxis(frame).getNormal()).scale(0.5)));
    }

    /** Turns the view for this tick's frame turn (see onEntityTick), now that the tick is done. */
    private static void onEntityTickPost(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        GravityFrame frame = of(entity);
        if (frame == null || frame.pendingLookFrom() == null) {
            return;
        }
        keepLook(entity, frame.pendingLookFrom(), frame.currentRotation(), frame.pendingLookShare());
        frame.setPendingLook(null, 0.0F);
    }

    private static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        if (!entity.level().isClientSide() && WAITING_TO_STAND.remove(entity)) {
            standOnPlanet(entity);
        }
        GravityWorld world = worldFor(entity);
        if (world.fields().isEmpty() && !entity.hasData(FRAME)) {
            return;
        }
        GravityFrame frame = entity.getData(FRAME);
        if (frame.isFree()) {
            // Free flight in space owns the frame (see SpaceFlight).
            entity.resetFallDistance();
            return;
        }
        if (!frame.isPlaced() && !(entity instanceof net.minecraft.world.entity.player.Player)) {
            // A mob can appear before its planet's gravity is known: animals made with a new
            // chunk join the world before that chunk's planets are added (next tick), and a
            // player's game can see a mob before the server sends it the planet. It then stands
            // upright, and on a planet's underside or side it would have to turn over through
            // another side, where its body has no room: it stayed stuck upright inside the
            // ground. Stand it on its side now that the planet is known, as if it had just appeared.
            standOnPlanet(entity);
        }
        updateLaunch(entity, world, frame);
        Vec3 up = upFor(entity, world, frame);
        Direction axisBefore = boxAxis(frame);
        if (Direction.getNearest(up.x, up.y, up.z) != axisBefore && !hasRoomToTurn(entity,
                Direction.getNearest(up.x, up.y, up.z))) {
            // No room to stand along the new up (in a tunnel just under another side of the
            // planet): don't start the turn at all. Body, view and gravity all stay on the old
            // side, and the turn happens once there's room. Starting it and stopping halfway left
            // players tilted between two sides, with their head in the tunnel wall.
            up = Vec3.atLowerCornerOf(axisBefore.getNormal());
            if (frame.stepUp() != null) {
                frame.setStepUp(axisBefore);
            }
        }
        frame.setGravityDown(up.scale(-1));
        org.joml.Quaternionf before = frame.currentRotation();
        frame.tick(up, facing(entity, frame));
        if (boxAxis(frame) != axisBefore && !hasRoomToTurn(entity, boxAxis(frame))) {
            // Turning now would push the hitbox into rock: wait until there's room. Gravity
            // keeps pulling the way the body stands meanwhile, so it never pulls one way while
            // you stand the other (that left players stuck between two downs digging out).
            frame.undoTurn();
            frame.setGravityDown(Vec3.atLowerCornerOf(axisBefore.getNormal()).scale(-1));
            if (frame.stepUp() != null) {
                frame.setStepUp(axisBefore);
            }
        }
        if (!before.equals(frame.currentRotation(), 1.0E-6F) && frame.trueUp() == null) {
            // (With a view tilt, the tilt itself keeps the view still while the frame turns.)
            // Applied after the entity's tick (see onEntityTickPost): set now, the game would
            // copy the new look into "last tick's look" and the view would jump back and forth
            // every tick while the frame turns.
            if (KEEPS_LOOK.test(entity)) {
                frame.setPendingLook(before, 1.0F);
            } else if (frame.lookShare() > 0.0F && CAMERA_OWNER.test(entity)) {
                // You already look down the curve or over the edge as you near the next side,
                // so the turn at the switch only moves your view part of the way.
                frame.setPendingLook(before, frame.lookShare());
            }
        }
        frame.tickViewTilt();
        // (Not while a view turn is still waiting for the end of the tick: it was worked out
        // from the twisted frame. The next tick settles it.)
        float yawChange = frame.pendingLookFrom() == null ? frame.settleTwist() : 0.0F;
        if (yawChange != 0.0F && io.github.chocodanette.galaxy.core.compat.Compat.isLocalInstanceAuthoritative(entity)) {
            turnYaw(entity, yawChange);
        }
        afterTurn(entity, axisBefore);
        if (frame.isLaunched() || inOpenSpace(entity, world)) {
            // A charged jump lands softly, and coming down from space isn't a fall: both stay
            // harmless until you touch ground (see EntityGroundMixin, which also measures falls
            // on a planet's sides along the entity's down).
            frame.setArriving(true);
        }
        if (frame.isArriving()) {
            entity.resetFallDistance();
        }
    }

    /**
     * Charges the charged jump while crouching on a planet, and ends a charged jump's flight
     * on landing (or in water, on a ladder, or when flying).
     */
    private static void updateLaunch(LivingEntity entity, GravityWorld world, GravityFrame frame) {
        boolean onPlanet = entity.onGround()
                && GravityMath.governingField(world.fields(), entity.position()).isPresent()
                && atSurface(entity, frame);
        frame.updateCharge(onPlanet && entity.isCrouching());
        if (frame.isLaunched() && (entity.onGround() || entity.isInLiquid() || entity.onClimbable()
                || entity.isFallFlying()
                || entity instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().flying)) {
            frame.setLaunched(false);
        }
    }

    /** Sky light (0-15) at least this bright at your head counts as out under open space. */
    private static final int SURFACE_SKY_LIGHT = 12;

    /**
     * True when standing at a planet's surface, under open space: not in a mine (down kept)
     * and not in a cave or inside a hollow planet, where space light doesn't reach. The
     * charged jump only charges there.
     */
    private static boolean atSurface(LivingEntity entity, GravityFrame frame) {
        return frame.keptUp() == null && entity.level().getBrightness(
                net.minecraft.world.level.LightLayer.SKY, BlockPos.containing(entity.getEyePosition())) >= SURFACE_SKY_LIGHT;
    }

    /**
     * True for entities whose view should stay on the same spot while their frame turns (the
     * "steady camera" option for your own player; set by the client).
     */
    /**
     * Whether this entity walks up a full block without jumping on a planet. Mobs always do.
     * The player's own game sets this to follow Minecraft's Auto-Jump option; the server is
     * lenient and allows it for everyone (it only double-checks moves).
     */
    public static java.util.function.Predicate<Entity> BIG_STEP = entity -> true;

    public static java.util.function.Predicate<LivingEntity> KEEPS_LOOK = entity -> false;

    /** True for the entity the camera belongs to (your own player; set by the client). */
    public static java.util.function.Predicate<LivingEntity> CAMERA_OWNER = entity -> false;

    /**
     * How many degrees of a 90 degree gravity switch the view does NOT follow, per planet
     * shape: the rest it turns with your body. Round planets: 45 (the view turns 45). Cubes
     * and rounded cubes: 15 (it turns 75). Hollow planets: 10 (it turns 80, so going in
     * through the entrance still clearly turns you over).
     */
    static final float ROUND_LIGHTER_DEGREES = 45.0F;
    static final float CUBE_LIGHTER_DEGREES = 15.0F;
    static final float HOLLOW_LIGHTER_DEGREES = 10.0F;

    /**
     * The share of a switch's turn the view does not follow, for a planet at a position. On a
     * hollow planet's surfaces (outside or inside) the camera feels like a normal planet of the
     * same shape; only around the entrances through its top and bottom does it turn faster.
     */
    static float lookShare(GravityField field, Vec3 pos) {
        float degrees = switch (field.shape()) {
            case HOLLOW -> nearHollowEntrance(field, pos) ? HOLLOW_LIGHTER_DEGREES : ROUND_LIGHTER_DEGREES;
            case HOLLOW_CUBE -> nearHollowEntrance(field, pos) ? HOLLOW_LIGHTER_DEGREES : CUBE_LIGHTER_DEGREES;
            case CUBE, ROUNDED_CUBE -> CUBE_LIGHTER_DEGREES;
            default -> ROUND_LIGHTER_DEGREES;
        };
        return degrees / 90.0F;
    }

    /** How far around a hollow planet's entrance (blocks) the faster camera turns still apply. */
    static final double ENTRANCE_MARGIN = 3.0;

    /**
     * True near one of a hollow planet's entrances: close to the tunnel through its top and
     * bottom, and in or near the shell (not out on the far inside or outside ground).
     */
    static boolean nearHollowEntrance(GravityField field, Vec3 pos) {
        double thickness = GravityField.hollowShellThickness(field.radius());
        double rx = pos.x - field.center().x;
        double ry = pos.y - field.center().y;
        double rz = pos.z - field.center().z;
        double across = Math.sqrt(rx * rx + rz * rz);
        if (across > GravityField.hollowTunnelRadius(field.radius()) + thickness + ENTRANCE_MARGIN) {
            return false;
        }
        double height = Math.abs(ry);
        return height >= field.innerRadius() - ENTRANCE_MARGIN && height <= field.radius() + ENTRANCE_MARGIN;
    }

    /**
     * Changes yaw and pitch so the entity keeps looking at the same spot while its frame turns
     * from {@code before} to {@code after}: the world turns around the view instead of the
     * view sweeping with the body.
     */
    private static void keepLook(LivingEntity entity, org.joml.Quaternionf before, org.joml.Quaternionf after,
            float share) {
        float yaw = entity.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
        float pitch = entity.getXRot() * net.minecraft.util.Mth.DEG_TO_RAD;
        org.joml.Vector3f old = new org.joml.Vector3f(
                -net.minecraft.util.Mth.sin(yaw) * net.minecraft.util.Mth.cos(pitch),
                -net.minecraft.util.Mth.sin(pitch),
                net.minecraft.util.Mth.cos(yaw) * net.minecraft.util.Mth.cos(pitch));
        // The look (in the new frame) that keeps looking at the same spot...
        org.joml.Vector3f kept = new org.joml.Vector3f(old);
        before.transform(kept);
        after.transformInverse(kept);
        // ... and only part of the way there: blend the two looks, not yaw and pitch, so it
        // stays steady when looking steeply up or down.
        org.joml.Vector3f look = new org.joml.Vector3f(old).lerp(kept, share);
        if (look.lengthSquared() < 1.0E-8F) {
            return;
        }
        look.normalize();
        float newPitch = (float) Math.toDegrees(Math.asin(Math.max(-1.0F, Math.min(1.0F, -look.y))));
        float yawChange = 0.0F;
        if (Math.abs(newPitch) <= 89.5F) {
            // (Looking straight up or down, yaw is meaningless: keep it.)
            float newYaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
            yawChange = net.minecraft.util.Mth.wrapDegrees(newYaw - entity.getYRot());
        }
        entity.setYRot(entity.getYRot() + yawChange);
        entity.setYHeadRot(entity.getYHeadRot() + yawChange);
        entity.yBodyRot += yawChange;
        entity.setXRot(Math.max(-90.0F, Math.min(90.0F, newPitch)));
    }

    /**
     * True if a hitbox stood along this axis fits here, or one lift (at most a block along the
     * new "up") makes it fit.
     */
    private static boolean hasRoomToTurn(LivingEntity entity, Direction axis) {
        net.minecraft.world.entity.EntityDimensions size = entity.getDimensions(entity.getPose());
        Vec3 up = Vec3.atLowerCornerOf(axis.getNormal());
        for (int i = 0; i <= 10; i++) {
            AABB box = orientedBox(axis, size.width(), size.height(), entity.position().add(up.scale(i * 0.1)));
            if (entity.level().noCollision(entity, box.deflate(1.0E-7))) {
                return true;
            }
        }
        return false;
    }

    /**
     * How far inside a planet's shape (blocks) you count as underground. The shape is the
     * planet's base outline ({@link GravityField#distanceToSurface}), which hills and dips
     * leave out: they reach up to about 3 blocks either side of it, so this is deeper than
     * the deepest dip and walking on the surface never counts.
     */
    private static final double UNDERGROUND_DEPTH = 3.0;

    /**
     * True when inside a planet's shape: down then stays what it was when you went in, however
     * you dig or wherever the tunnel goes. No roof check: an open pit counts too. Hollow and
     * floating planets don't count (their gravity must turn).
     */
    private static boolean underground(LivingEntity entity, GravityFrame frame, GravityField field) {
        return field.shape() != GravityField.Shape.HOLLOW && field.shape() != GravityField.Shape.HOLLOW_CUBE
                && !field.floats()
                && field.distanceToSurface(entity.position()) <= -UNDERGROUND_DEPTH;
    }

    /** Out of a mine with the old down kept, this many ticks in the air (one second) give up on it. */
    private static final int KEPT_DOWN_AIR_TICKS = 20;
    /** Out past the planet's shape by this much (blocks), a kept down that leads away from it is dropped. */
    private static final double KEPT_DOWN_OUTSIDE = 1.0;

    /**
     * True when the kept down would carry the entity away from the planet: it is outside the
     * planet's shape and down does not point toward the planet. Then the planet's own down
     * takes over at once, so nobody falls out of a planet's range from a cave mouth.
     */
    private static boolean fallingAway(LivingEntity entity, GravityField field, Vec3 keptUp) {
        Vec3 pos = entity.position();
        if (field.distanceToSurface(pos) <= KEPT_DOWN_OUTSIDE) {
            return false;
        }
        Vec3 toPlanet = field.pullPoint(pos).subtract(pos);
        double length = toPlanet.length();
        return length < 1.0E-6 || keptUp.scale(-1).dot(toPlanet) < 0.5 * length;
    }
    /** Old and new down closer than about 10 degrees count as the same. */
    private static final double KEPT_SAME_COS = Math.cos(Math.toRadians(10.0));

    /**
     * True if there is solid ground right next to the entity toward {@code down} (within
     * about one block of its body), at its feet, middle or head.
     */
    private static boolean groundToward(LivingEntity entity, Direction down) {
        AABB box = entity.getBoundingBox();
        Vec3 step = Vec3.atLowerCornerOf(down.getNormal());
        double reach = Math.abs(step.x) * box.getXsize() / 2 + Math.abs(step.y) * box.getYsize() / 2
                + Math.abs(step.z) * box.getZsize() / 2;
        Vec3 center = box.getCenter();
        Vec3 along = entity.position().subtract(center);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        Level level = entity.level();
        for (double part : new double[] {0.8, 0.0, -0.8}) {
            Vec3 from = center.add(along.scale(part));
            for (double d : new double[] {0.3, 1.0}) {
                Vec3 at = from.add(step.scale(reach + d));
                cursor.set(Math.floor(at.x), Math.floor(at.y), Math.floor(at.z));
                if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** How many blocks over the head along a new "up" must be open before gravity switches to it out of a mine. */
    private static final int OPEN_ABOVE_BLOCKS = 3;

    /**
     * True when the blocks right over the entity's head along {@code up} are open: it is out
     * on a planet's surface, not in a tunnel. Inside a tunnel near another side of the planet
     * there is ground toward that side's down too (the tunnel wall), but rock overhead, and
     * gravity must not flip there.
     */
    private static boolean openAbove(LivingEntity entity, Direction up) {
        AABB box = entity.getBoundingBox();
        Vec3 step = Vec3.atLowerCornerOf(up.getNormal());
        double reach = Math.abs(step.x) * box.getXsize() / 2 + Math.abs(step.y) * box.getYsize() / 2
                + Math.abs(step.z) * box.getZsize() / 2;
        Vec3 center = box.getCenter();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        Level level = entity.level();
        for (int i = 0; i < OPEN_ABOVE_BLOCKS; i++) {
            Vec3 at = center.add(step.scale(reach + 0.5 + i));
            cursor.set(Math.floor(at.x), Math.floor(at.y), Math.floor(at.z));
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Ticks after leaving the ground during which "up" still follows the ground. */
    private static final int GROUND_GRACE_TICKS = 3;

    /**
     * Which way is up for this entity now. In {@link GravityMode#GROUND} mode, while standing
     * on something (or just after), it follows the ground around the feet; in the air, and
     * in {@link GravityMode#CENTER} mode, it is the planet's own pull.
     */
    private static Vec3 upFor(LivingEntity entity, GravityWorld world, GravityFrame frame) {
        int offGround = frame.updateGround(entity.onGround());
        if (inOpenSpace(entity, world)) {
            // Between planets: keep whatever way you're turned (see SpaceFlightClient).
            frame.setStepUp(null);
            return frame.up();
        }
        var pull = GravityMath.pull(world, entity.position(), Double.NaN, frame.holdCenterForPull());
        pull.filter(GravityMath.Pull::inField).ifPresent(p -> frame.setHoldCenter(p.field().center()));
        // Gravity and the camera use block directions on every shape: the view only turns when
        // gravity switches. (The view tilt that followed a round planet's curve is off: it made
        // players feel sick. GravityFrame#setTrueUp can turn it back on.)
        frame.setTrueUp(null);
        frame.setLookShare(pull.isPresent() && pull.get().inField() && !pull.get().floating()
                ? lookShare(pull.get().field(), entity.position()) : 0.0F);
        Vec3 planetUp = pull.map(GravityMath.Pull::down).orElse(GravityMath.VANILLA_DOWN).scale(-1);
        if (pull.isPresent() && pull.get().floating()) {
            // Floating round a gateway planet: turn smoothly with it, no steps.
            frame.setStepUp(null);
            return planetUp;
        }
        if (pull.isPresent() && pull.get().inField() && underground(entity, frame, pull.get().field())) {
            // In a mine, gravity stays put, like overworld caves, whatever the tunnel does.
            Vec3 kept = frame.keptUp();
            if (kept == null) {
                kept = Vec3.atLowerCornerOf((frame.stepUp() != null ? frame.stepUp() : boxAxis(frame)).getNormal());
                frame.setKeptUp(kept);
            }
            frame.updateKeptInAir(false);
            frame.setStepUp(Direction.getNearest(kept.x, kept.y, kept.z));
            return kept;
        }
        if (frame.keptUp() != null) {
            // Just out of a mine: keep the mine's down until the new down has ground right
            // under you, so a tunnel dug out through a planet's side doesn't pull you back in.
            Vec3 kept = frame.keptUp();
            Vec3 next = Vec3.atLowerCornerOf(GravityMath.stepUp(planetUp, Direction.getNearest(kept.x, kept.y, kept.z)).getNormal());
            boolean landed = kept.dot(next) > KEPT_SAME_COS || pull.isEmpty() || !pull.get().inField()
                    || groundToward(entity, Direction.getNearest(-next.x, -next.y, -next.z))
                            && openAbove(entity, Direction.getNearest(next.x, next.y, next.z))
                    || fallingAway(entity, pull.get().field(), kept);
            int inAir = frame.updateKeptInAir(!entity.onGround());
            if (!landed && inAir < KEPT_DOWN_AIR_TICKS) {
                return kept;
            }
            frame.setKeptUp(null);
            frame.updateKeptInAir(false);
        }
        if (world.mode() != GravityMode.STEPS) {
            frame.setStepUp(null);
        }
        if (world.mode() == GravityMode.STEPS) {
            if (GravityMath.governingField(world.fields(), entity.position()).isEmpty()) {
                frame.setStepUp(null);
                return planetUp;
            }
            if (entity instanceof net.minecraft.world.entity.player.Player player && player.isShiftKeyDown()
                    && entity.onGround() && frame.stepUp() != null) {
                // Sneaking holds you on the side you stand on, as it holds you on a block's
                // edge: leaning out over an edge used to swing gravity to the next side and
                // back again every few ticks, which made the view flicker.
                return Vec3.atLowerCornerOf(frame.stepUp().getNormal());
            }
            Direction step = GravityMath.stepUp(planetUp, frame.stepUp());
            frame.setStepUp(step);
            return Vec3.atLowerCornerOf(step.getNormal());
        }
        if (world.mode() != GravityMode.GROUND || offGround > GROUND_GRACE_TICKS
                || GravityMath.governingField(world.fields(), entity.position()).isEmpty()) {
            return planetUp;
        }
        Level level = entity.level();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        GroundGravity.Solidity solidity = (x, y, z) -> {
            cursor.set(x, y, z);
            BlockState state = level.getBlockState(cursor);
            return !state.isAir() && !state.getCollisionShape(level, cursor).isEmpty();
        };
        return GroundGravity.upAt(solidity, entity.position(), frame.up(), planetUp).orElse(planetUp);
    }

    /** The way the entity faces, flat in its own frame, in world space. */
    private static Vec3 facing(LivingEntity entity, GravityFrame frame) {
        double yaw = Math.toRadians(entity.getYRot());
        return frame.toWorld(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)));
    }

    /**
     * True when the entity floats in space between planets: in a space dimension that has
     * planets, outside every planet's range. There nothing turns its frame, so the view is free.
     */
    public static boolean inOpenSpace(Entity entity, GravityWorld world) {
        return !world.fields().isEmpty() && Space.isSpace(entity.level())
                && GravityMath.governingField(world.fields(), entity.position()).isEmpty();
    }

    /** Turns the entity's yaw (view, head and body) by some degrees, with no smoothing jump. */
    private static void turnYaw(LivingEntity entity, float degrees) {
        entity.setYRot(entity.getYRot() + degrees);
        entity.yRotO += degrees;
        entity.setYHeadRot(entity.getYHeadRot() + degrees);
        entity.yHeadRotO += degrees;
        entity.yBodyRot += degrees;
        entity.yBodyRotO += degrees;
    }

    /** Call after a frame turned: rebuilds the hitbox if it now stands along another axis. */
    public static void afterTurn(LivingEntity entity, Direction axisBefore) {
        GravityFrame frame = entity.getData(FRAME);
        Direction axisAfter = boxAxis(frame);
        if (axisAfter != axisBefore) {
            standUpNewBox(entity, axisAfter);
            // Gravity just swung to another side of the planet. What you fell before the swing
            // was along the old down and doesn't count, and the drop to the new side gets a few
            // free blocks: around a planet's edge the new side can be up to about 3 blocks
            // "below" you, so hopping across an edge used to hurt.
            entity.fallDistance = (float) -EDGE_FALL_GRACE;
        }
    }

    /** Blocks of free fall right after gravity swings to another side (see {@link #afterTurn}). */
    static final double EDGE_FALL_GRACE = 3.0;

    /**
     * When the hitbox swings to a new axis it can end up partly inside the planet. Rebuild it
     * and, on the side that owns the movement, lift the entity along its new "up" until it is
     * free (at most one block).
     */
    private static void standUpNewBox(LivingEntity entity, Direction axis) {
        Vec3 start = entity.position();
        entity.setPos(start);
        if (!io.github.chocodanette.galaxy.core.compat.Compat.isLocalInstanceAuthoritative(entity)
                || !galaxy$chunksReady(entity)
                || entity.level().noCollision(entity, entity.getBoundingBox())) {
            return;
        }
        Vec3 up = Vec3.atLowerCornerOf(axis.getNormal());
        for (int i = 1; i <= 10; i++) {
            entity.setPos(start.add(up.scale(i * 0.1)));
            if (entity.level().noCollision(entity, entity.getBoundingBox())) {
                return;
            }
        }
        entity.setPos(start);
    }

    /**
     * Whether the chunks around the entity's box are fully loaded (on the server). A mob made by
     * world generation joins the world while its chunk and its neighbors are still being
     * finished: on 1.21.1, asking them for collisions then waits forever and the server freezes.
     */
    private static boolean galaxy$chunksReady(LivingEntity entity) {
        if (!(entity.level().getChunkSource() instanceof net.minecraft.server.level.ServerChunkCache chunks)) {
            return true;
        }
        net.minecraft.world.phys.AABB box = entity.getBoundingBox().inflate(1.0);
        int minX = net.minecraft.util.Mth.floor(box.minX) >> 4;
        int maxX = net.minecraft.util.Mth.floor(box.maxX) >> 4;
        int minZ = net.minecraft.util.Mth.floor(box.minZ) >> 4;
        int maxZ = net.minecraft.util.Mth.floor(box.maxZ) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (chunks.getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The gravity rules of the entity's dimension, from the server's list or the player's copy. */
    public static GravityWorld worldFor(Entity entity) {
        if (entity.level() instanceof ServerLevel level) {
            return PlanetGravityData.get(level).world();
        }
        return ClientPlanets.world();
    }
}
