package io.github.chocodanette.galaxy.gravity;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The local "up" of one entity, as a rotation from world space to the entity's own frame.
 *
 * Yaw and pitch stay in the entity's own frame, so mouse look keeps working unchanged:
 * this rotation is applied on top for movement, aiming and the camera. It turns toward the
 * planet's "up" a little each tick, so the view tilts gradually as you walk around a planet.
 */
public final class GravityFrame {
    /** Fastest the frame may turn, in degrees per tick (20 ticks per second). */
    public static final float MAX_TURN_DEGREES_PER_TICK = 9.0F;
    /** How much faster the turn may get each tick, in degrees (so turns start gently). */
    public static final float TURN_ACCELERATION_DEGREES = 2.0F;
    /** Near the end, each tick turns this share of what's left (so turns end gently). */
    private static final float TURN_EASE = 0.3F;
    /** ... but at least this much, in degrees, so it does finish. */
    private static final float MIN_TURN_DEGREES = 1.5F;
    /**
     * On round planets, an extra turn for the view only, from the frame's (block step) "up"
     * to the planet's true "up" where you stand: the camera follows the curve while the body,
     * hitbox and gravity stay on block steps. Identity elsewhere.
     */
    private final Quaternionf viewTilt = new Quaternionf();
    private final Quaternionf previousViewTilt = new Quaternionf();
    /** The planet's true "up" for the view, or null to use the frame as is. */
    private Vec3 trueUp;

    public Vec3 trueUp() {
        return trueUp;
    }

    public void setTrueUp(Vec3 up) {
        trueUp = up != null && Double.isFinite(up.x) && Double.isFinite(up.y) && Double.isFinite(up.z)
                && up.lengthSqr() > 1.0E-6 ? up : null;
    }

    /** Share of the way the view tilt moves toward its target each tick (smooths jumps). */
    private static final float VIEW_TILT_FOLLOW = 0.35F;

    /** Updates the view tilt after this tick's frame turn. */
    public void tickViewTilt() {
        previousViewTilt.set(viewTilt);
        Quaternionf target = new Quaternionf();
        if (trueUp != null) {
            Vector3f to = new Vector3f((float) trueUp.x, (float) trueUp.y, (float) trueUp.z).normalize();
            target.rotationTo(upVector(), to);
        }
        viewTilt.slerp(target, VIEW_TILT_FOLLOW).normalize();
        if (!finite(viewTilt)) {
            viewTilt.identity();
            previousViewTilt.identity();
        }
    }

    private static boolean finite(Quaternionf q) {
        return Float.isFinite(q.x) && Float.isFinite(q.y) && Float.isFinite(q.z) && Float.isFinite(q.w);
    }

    /** True while the view is turned away from the frame (see {@link #viewTilt}). */
    public boolean hasViewTilt() {
        return Math.abs(viewTilt.w) < 0.99999F || Math.abs(previousViewTilt.w) < 0.99999F;
    }

    /** The rotation for the camera and aiming: the frame, plus the view tilt. */
    public Quaternionf viewRotation(float partialTick) {
        Quaternionf tilt = new Quaternionf(previousViewTilt).slerp(viewTilt, partialTick);
        Quaternionf view = tilt.mul(rotation(partialTick));
        return finite(view) ? view : rotation(partialTick);
    }

    /** On round planets: top turn speed, speed-up and ease, gentler than on cubes. */
    public static final float GENTLE_MAX_TURN_DEGREES_PER_TICK = 3.5F;
    public static final float GENTLE_TURN_ACCELERATION_DEGREES = 0.5F;
    private static final float GENTLE_TURN_EASE = 0.12F;

    /** True on a round planet: turns use the gentle numbers above. */
    private boolean gentleTurn;

    public void setGentleTurn(boolean gentle) {
        gentleTurn = gentle;
    }

    /**
     * Share of a gravity switch's turn that the view does not follow, on the planet you are
     * on (0 = the view turns fully with the body). See GravityFrames#lookShare.
     */
    private float lookShare;

    /** The frame before this tick's turn, for the view turn done after the tick (null = none). */
    private Quaternionf pendingLookFrom;
    private float pendingLookShare;

    public void setPendingLook(Quaternionf from, float share) {
        pendingLookFrom = from;
        pendingLookShare = share;
    }

    public Quaternionf pendingLookFrom() {
        return pendingLookFrom;
    }

    public float pendingLookShare() {
        return pendingLookShare;
    }

    public float lookShare() {
        return lookShare;
    }

    public void setLookShare(float share) {
        lookShare = share;
    }

    /** Below this angle from world up, the entity counts as upright and vanilla code runs untouched. */
    private static final float TILT_THRESHOLD_RADIANS = 0.002F;

    private final Quaternionf rotation = new Quaternionf();
    private final Quaternionf previous = new Quaternionf();
    /**
     * Distance to the planet's surface of the spot the entity last stood on, so gravity knows
     * how high above it the entity has risen. NaN until it has touched the ground.
     */
    private double takeoffDistance = Double.NaN;
    /**
     * True during free flight in space: the frame follows the player's view instead of turning
     * toward a planet.
     */
    private boolean free;
    /** The way gravity pulls this entity, as picked by the last frame update (null = unknown). */
    private Vec3 gravityDown;
    /** Ticks since the entity last stood on something. */
    private int ticksOffGround = 1000;

    /** Block direction "up" points along in step gravity (null until first used). */
    private net.minecraft.core.Direction stepUp;

    /** The "up" kept from going underground until the new down has ground under it (null = none). */
    private Vec3 keptUp;
    /** Ticks in the air while {@link #keptUp} is set. */
    private int keptInAir;

    public Vec3 keptUp() {
        return keptUp;
    }

    public void setKeptUp(Vec3 up) {
        keptUp = up;
    }

    /** Counts ticks in the air, back to 0 on the ground. Returns the new count. */
    public int updateKeptInAir(boolean inAir) {
        keptInAir = inAir ? Math.min(keptInAir + 1, 1000) : 0;
        return keptInAir;
    }

    public net.minecraft.core.Direction stepUp() {
        return stepUp;
    }

    public void setStepUp(net.minecraft.core.Direction stepUp) {
        this.stepUp = stepUp;
    }

    /** How far the frame turned last tick, in radians (turns speed up gradually). */
    private float lastTurn;
    /** True while crawling through a tight tunnel (see CaveMoves). */
    private boolean crawling;

    public boolean isCrawling() {
        return crawling;
    }

    public void setCrawling(boolean crawling) {
        this.crawling = crawling;
    }

    /**
     * True once the entity has been stood on a planet's side when it appeared (see
     * GravityFrames#standOnPlanet), or once it was found to need no standing up. Mobs whose
     * planet wasn't known yet when they appeared are stood up as soon as it is.
     */
    private boolean placed;

    public boolean isPlaced() {
        return placed;
    }

    public void setPlaced(boolean placed) {
        this.placed = placed;
    }

    /** Goes back to where the frame was before this tick's turn (no room to turn). */
    public void undoTurn() {
        rotation.set(previous);
        lastTurn = 0.0F;
    }

    /** Center of the planet that pulled this entity last, so overlapping ranges don't flicker. */
    private Vec3 holdCenter;

    public Vec3 holdCenter() {
        return holdCenter;
    }

    public void setHoldCenter(Vec3 center) {
        holdCenter = center;
    }

    /** True while the jump key is held after a jump off a floating planet (one jump per press). */
    private boolean floatJumpHeld;

    /** Records the jump key while floating; returns true once per press. */
    public boolean pressFloatJump(boolean jumping) {
        boolean fresh = jumping && !floatJumpHeld;
        floatJumpHeld = jumping;
        return fresh;
    }

    /** Ticks spent crouching on a planet, for the charged jump (see {@link Launch}). */
    private int chargeTicks;
    /** True from a charged jump until landing: half pull, little air drag. */
    private boolean launched;
    /** Came from space or a charged jump and hasn't touched ground yet: landing doesn't hurt. */
    private boolean arriving;

    public boolean isArriving() {
        return arriving;
    }

    public void setArriving(boolean arriving) {
        this.arriving = arriving;
    }

    /**
     * The planet to favor where ranges overlap: the one you were on, except during a charged
     * jump, when the planet you fly toward should win as soon as it's the closer one.
     */
    public Vec3 holdCenterForPull() {
        return launched ? null : holdCenter;
    }

    /** Counts crouch ticks while charging, back to 0 otherwise. Returns the new count. */
    public int updateCharge(boolean charging) {
        chargeTicks = charging ? Math.min(chargeTicks + 1, 1000) : 0;
        return chargeTicks;
    }

    public int chargeTicks() {
        return chargeTicks;
    }

    public boolean isLaunched() {
        return launched;
    }

    public void setLaunched(boolean launched) {
        this.launched = launched;
    }

    public Vec3 gravityDown() {
        return gravityDown;
    }

    public void setGravityDown(Vec3 down) {
        gravityDown = down;
    }

    /** Counts up while in the air, back to 0 on landing. Returns the new count. */
    public int updateGround(boolean onGround) {
        ticksOffGround = onGround ? 0 : Math.min(ticksOffGround + 1, 1000);
        return ticksOffGround;
    }

    public boolean isFree() {
        return free;
    }

    public void setFree(boolean free) {
        this.free = free;
    }

    /** A copy of the current rotation. */
    public Quaternionf currentRotation() {
        return new Quaternionf(rotation);
    }

    /** Jumps straight to a rotation, with no turning in between (used by free flight). */
    public void snapTo(Quaternionf target) {
        rotation.set(target).normalize();
        previous.set(rotation);
    }

    /** Turns toward a target "up" (unit vector), at most {@link #MAX_TURN_DEGREES_PER_TICK}. */
    public void tick(Vec3 targetUp) {
        tick(targetUp, null);
    }

    /** Past this angle the shortest turn has no clear side, so we pick one (see below). */
    private static final float FLIP_RADIANS = 170.0F * Mth.DEG_TO_RAD;

    /**
     * Same, for a "up" that may flip right over (between two planets facing each other).
     * Turning by 180 degrees could go any way round, so it rolls around {@code facing} (the
     * way the entity faces): you keep looking where you were going while the world turns
     * over, instead of a random tumble.
     */
    public void tick(Vec3 targetUp, Vec3 facing) {
        previous.set(rotation);
        Vector3f currentUp = rotation.transform(new Vector3f(0, 1, 0));
        Vector3f target = new Vector3f((float) targetUp.x, (float) targetUp.y, (float) targetUp.z).normalize();
        float angle = currentUp.angle(target);
        if (angle < 1.0E-4F) {
            lastTurn = 0.0F;
            return;
        }
        Quaternionf turn = new Quaternionf().rotationTo(currentUp, target);
        if (angle > FLIP_RADIANS && facing != null) {
            Vector3f axis = new Vector3f((float) facing.x, (float) facing.y, (float) facing.z);
            axis.sub(new Vector3f(currentUp).mul(axis.dot(currentUp)));
            if (axis.lengthSquared() > 1.0E-6F) {
                turn = new Quaternionf().rotationAxis(angle, axis.normalize());
            }
        }
        // Speed up gently, slow down gently, and never go past the top speed.
        float top = gentleTurn ? GENTLE_MAX_TURN_DEGREES_PER_TICK : MAX_TURN_DEGREES_PER_TICK;
        float speedUp = gentleTurn ? GENTLE_TURN_ACCELERATION_DEGREES : TURN_ACCELERATION_DEGREES;
        float ease = gentleTurn ? GENTLE_TURN_EASE : TURN_EASE;
        float maxStep = Math.min(top * Mth.DEG_TO_RAD,
                Math.min(lastTurn + speedUp * Mth.DEG_TO_RAD,
                        Math.max(angle * ease, MIN_TURN_DEGREES * Mth.DEG_TO_RAD)));
        lastTurn = Math.min(angle, maxStep);
        if (angle > maxStep) {
            turn = new Quaternionf().slerp(turn, maxStep / angle);
        }
        rotation.premul(turn).normalize();
    }

    /**
     * The frame for an entity standing on one side ({@code axis} = its up), with no turn around
     * that up: the shortest turn from world up. Every frame that has finished turning onto that
     * side is set back to this one (see {@link #settleTwist}).
     */
    public static Quaternionf standardTurn(net.minecraft.core.Direction axis) {
        return new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, axis.getStepX(), axis.getStepY(), axis.getStepZ());
    }

    /**
     * Once the frame has finished turning onto a side, it can still carry a turn around "up"
     * picked up on the way: walking over two edges, or round a corner, ends twisted
     * differently than arriving some other way. The server and each player's game work the
     * frame out separately (it isn't sent), so a mob one of them watched cross the edges and
     * the other only saw arrive had twists up to 180 degrees apart. Its yaw (sent by the
     * server, read in the frame) then pointed another way on screen than it walked: mobs
     * walked backward or sideways. Upright, the game also ignores the frame, so a twist would
     * make the view jump sideways.
     *
     * So the frame is set back to the side's standard turn ({@link #standardTurn}), the same
     * on every side of the game. The removed twist is returned as a change of yaw, in degrees,
     * so the caller can add it to the entity's yaw and it keeps facing the same way. Returns 0
     * when there is nothing to remove, and while the frame is still turning.
     */
    public float settleTwist() {
        net.minecraft.core.Direction axis = GravityFrames.boxAxis(this);
        Vector3f up = upVector();
        if (up.angle(new Vector3f(axis.getStepX(), axis.getStepY(), axis.getStepZ())) > TILT_THRESHOLD_RADIANS) {
            return 0.0F;
        }
        Quaternionf standard = standardTurn(axis);
        // The turn around local up that takes this frame to the standard one.
        Quaternionf undo = new Quaternionf(rotation).conjugate().mul(standard);
        Vector3f forward = undo.transform(new Vector3f(0, 0, 1));
        float twist = (float) Math.atan2(forward.x, forward.z);
        if (Math.abs(twist) < 1.0E-5F) {
            return 0.0F;
        }
        rotation.set(standard);
        previous.mul(undo).normalize();
        return twist * Mth.RAD_TO_DEG;
    }

    public double takeoffDistance() {
        return takeoffDistance;
    }

    public void setTakeoffDistance(double distance) {
        takeoffDistance = distance;
    }

    /** True when the entity is tilted away from world up, so our movement rules apply. */
    public boolean isTilted() {
        return upVector().y < Math.cos(TILT_THRESHOLD_RADIANS);
    }

    public Vector3f upVector() {
        return rotation.transform(new Vector3f(0, 1, 0));
    }

    public Vec3 up() {
        Vector3f up = upVector();
        return new Vec3(up.x, up.y, up.z);
    }

    /** Rotation between the previous and current tick, for smooth rendering. */
    public Quaternionf rotation(float partialTick) {
        return new Quaternionf(previous).slerp(rotation, partialTick);
    }

    public Vec3 up(float partialTick) {
        Vector3f up = rotation(partialTick).transform(new Vector3f(0, 1, 0));
        return new Vec3(up.x, up.y, up.z);
    }

    /** Local frame to world space. */
    public Vec3 toWorld(Vec3 local) {
        Vector3f v = rotation.transform(new Vector3f((float) local.x, (float) local.y, (float) local.z));
        return new Vec3(v.x, v.y, v.z);
    }

    /** World space to local frame. */
    public Vec3 toLocal(Vec3 world) {
        Vector3f v = rotation.transformInverse(new Vector3f((float) world.x, (float) world.y, (float) world.z));
        return new Vec3(v.x, v.y, v.z);
    }
}
