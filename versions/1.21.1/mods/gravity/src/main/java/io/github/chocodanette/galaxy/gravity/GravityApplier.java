package io.github.chocodanette.galaxy.gravity;

import java.util.Optional;

import net.minecraft.resources.ResourceLocation;

import io.github.chocodanette.galaxy.gravity.mixin.LivingEntityAccess;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Pulls living entities toward the planet that governs their position.
 *
 * Inside a field (or anywhere in a dimension with a space pull), vanilla gravity is switched
 * off with an attribute modifier and replaced by a pull toward the planet. Each entity is handled on the side that owns its
 * movement: the server for mobs, the player's own client for players. That way both sides
 * agree in multiplayer without fighting over the entity's position.
 *
 * The server also keeps its own copy of each player in step every tick between the moves
 * the player's game sends (as vanilla does, with vanilla gravity). That copy gets the planet
 * pull too: with vanilla gravity it fell along world down every tick, away from the ground
 * on a planet's underside or along a side, so the server thought the player was in the air
 * and looked for items to pick up where the player wasn't.
 */
public final class GravityApplier {
    private static final ResourceLocation NO_VANILLA_GRAVITY =
            ResourceLocation.fromNamespaceAndPath(GalaxyGravity.MODID, "planet_gravity");
    private static final AttributeModifier CANCEL_VANILLA = new AttributeModifier(
            NO_VANILLA_GRAVITY, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    /** Share of the speed toward or away from a floating planet lost each tick. */
    private static final double FLOAT_DAMPING = 0.12;
    /** Speed of a jump off a floating planet, in blocks per tick. */
    private static final double FLOAT_JUMP = 0.4;
    /** Share of the pull felt in water, like vanilla's slow sinking (1/16 of gravity). */
    static final double WATER_PULL = 1.0 / 16.0;
    /** Share of the pull felt in lava (vanilla sinks a bit faster there). */
    static final double LAVA_PULL = 1.0 / 4.0;
    /** Share of the pull felt with Slow Falling (vanilla caps gravity at 0.01 of its 0.08). */
    static final double SLOW_FALL_PULL = 0.01 / 0.08;
    /** Levitation's rising speed per level, and how fast you reach it (as in vanilla). */
    private static final double LEVITATION_SPEED = 0.05;
    private static final double LEVITATION_EASE = 0.2;

    private GravityApplier() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(GravityApplier::onEntityTick);
    }

    private static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !io.github.chocodanette.galaxy.core.compat.Compat.isLocalInstanceAuthoritative(entity)
                && !(entity instanceof net.minecraft.server.level.ServerPlayer)) {
            return;
        }
        AttributeInstance gravity = entity.getAttribute(Attributes.GRAVITY);
        if (gravity == null) {
            return;
        }

        GravityFrame anyFrame = GravityFrames.of(entity);
        double takeoff = anyFrame != null ? anyFrame.takeoffDistance() : Double.NaN;
        Optional<GravityMath.Pull> pull = GravityMath.pull(GravityFrames.worldFor(entity), entity.position(), takeoff,
                anyFrame != null ? anyFrame.holdCenterForPull() : null);
        if (pull.isEmpty() || entity.isNoGravity()) {
            gravity.removeModifier(NO_VANILLA_GRAVITY);
            return;
        }

        if (!gravity.hasModifier(NO_VANILLA_GRAVITY)) {
            gravity.addTransientModifier(CANCEL_VANILLA);
        }
        if (SpaceFlight.isFlying(entity)) {
            // Creative flight: nothing pulls you (vanilla gravity stays off too), wherever you
            // fly. Near a planet your down still follows it, as when walking (see SpaceFlight).
            return;
        }
        GravityField field = pull.get().field();
        Vec3 down = pull.get().down();
        double scale = pull.get().scale();
        if (anyFrame != null && pull.get().inField()) {
            if (entity.onGround() || entity.isInLiquid() || entity.onClimbable()) {
                anyFrame.setTakeoffDistance(field.distanceToSurface(entity.position()));
            }
        }
        if (anyFrame != null && !pull.get().floating()) {
            anyFrame.pressFloatJump(true);
        }
        if (pull.get().floating() && !entity.onGround()) {
            // Around a floating planet: pushed out close in, pulled in further out, so you
            // settle at its floating height. Extra drag along the pull stops the bobbing.
            Vec3 motion = entity.getDeltaMovement();
            Vec3 radial = down.scale(motion.dot(down) * FLOAT_DAMPING);
            Vec3 force = pull.get().force();
            if (anyFrame != null && anyFrame.isLaunched()) {
                force = force.scale(Launch.PULL_SHARE);
            }
            Vec3 kick = Vec3.ZERO;
            if (anyFrame != null && anyFrame.pressFloatJump(((LivingEntityAccess) entity).galaxy$isJumping())) {
                // Jumping while floating: push off along your up, to leave for the next planet.
                kick = down.scale(-FLOAT_JUMP);
            }
            entity.setDeltaMovement(motion.subtract(radial).add(force.scale(gravity.getBaseValue())).add(kick));
            return;
        }
        if (anyFrame != null && anyFrame.gravityDown() != null && pull.get().inField()) {
            // Living things are pulled the way their frame update picked (into the ground).
            down = anyFrame.gravityDown();
        }
        GravityFrame frame = GravityFrames.tilted(entity);
        if (frame != null && entity.onGround()) {
            // Standing on a surface, pull straight into the block face you stand on. The true
            // direction can be slanted near a cube's edge or on a small sphere, and its sideways
            // part would make you slide slowly toward the middle of the face.
            down = Vec3.atLowerCornerOf(GravityFrames.boxAxis(frame).getNormal()).scale(-1);
        }
        if (anyFrame != null && anyFrame.isLaunched()) {
            // Flying after a charged jump: half the pull, so you can leave the planet.
            scale *= Launch.PULL_SHARE;
        }
        if (entity.isInWater()) {
            // Swimming: you sink slowly instead of dropping like a stone.
            scale *= WATER_PULL;
        } else if (entity.isInLava()) {
            scale *= LAVA_PULL;
        }
        MobEffectInstance levitation = entity.getEffect(MobEffects.LEVITATION);
        if (levitation != null) {
            // Floats you up off the planet instead of being pulled down. Upright, vanilla already
            // lifts you along world up; tilted, lift along your own up the same way.
            if (GravityFrames.tilted(entity) != null) {
                Vec3 motion = entity.getDeltaMovement();
                double rise = -motion.dot(down);
                double target = LEVITATION_SPEED * (levitation.getAmplifier() + 1);
                entity.setDeltaMovement(motion.add(down.scale(-(target - rise) * LEVITATION_EASE)));
            }
            return;
        }
        if (entity.hasEffect(MobEffects.SLOW_FALLING) && entity.getDeltaMovement().dot(down) >= 0.0) {
            // Drift down gently, as vanilla does with its gravity capped at 0.01.
            scale = Math.min(scale, SLOW_FALL_PULL);
        }
        entity.setDeltaMovement(entity.getDeltaMovement().add(down.scale(gravity.getBaseValue() * scale)));
    }
}
