package io.github.chocodanette.galaxy.gravity.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * The block you stand on, measured along your own "down". Vanilla looks for it under your
 * feet along world down, so on a planet's side or underside it found nothing: no footstep
 * sounds, and no block effects like a magma block's burn, soul sand's slowness or a slime
 * block's bounce. Every one of those asks {@code getOnPos}, so turning that one question
 * (and how the supporting block is found) fixes them all, for blocks from other mods too.
 */
@Mixin(Entity.class)
public abstract class EntityGroundMixin {
    @Shadow
    public Optional<BlockPos> mainSupportingBlockPos;

    @Shadow
    private boolean onGroundNoBlocks;

    @Shadow
    public abstract AABB getBoundingBox();

    @Shadow
    public abstract Vec3 position();

    @Unique
    private Entity galaxy$self() {
        return (Entity) (Object) this;
    }

    /** The entity's down while it stands on a planet's side or underside, or null when upright. */
    @Unique
    private @Nullable Direction galaxy$down() {
        GravityFrame frame = GravityFrames.tilted(galaxy$self());
        return frame == null ? null : GravityFrames.boxAxis(frame).getOpposite();
    }

    /**
     * Vanilla decides "on ground" in the middle of a move from world down; the footstep and
     * fall checks right after it read that. Decide it along the entity's down instead.
     */
    @WrapOperation(method = "move", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;setOnGroundWithMovement(ZZLnet/minecraft/world/phys/Vec3;)V"))
    private void galaxy$onGroundAlongDown(Entity self, boolean onGround, boolean horizontalCollision, Vec3 movement,
            Operation<Void> original, MoverType type, Vec3 delta) {
        Direction down = galaxy$down();
        if (down != null) {
            Vec3 d = down.getUnitVec3();
            double wanted = delta.dot(d);
            onGround = wanted > 1.0E-5 && movement.dot(d) < wanted - 1.0E-5;
        }
        original.call(self, onGround, horizontalCollision, movement);
    }

    @Unique
    private Vec3 galaxy$fallStart = Vec3.ZERO;

    @Inject(method = "move", at = @At("HEAD"))
    private void galaxy$rememberStart(MoverType type, Vec3 delta, CallbackInfo ci) {
        galaxy$fallStart = position();
    }

    /**
     * Falls count along the entity's own down, so dropping onto a planet's side hurts like
     * dropping onto its top. Vanilla is told the move along down as if it were world y.
     */
    //? if >=26.4 {
    /*@WrapOperation(method = "applyEffectsFromBlocks(Ljava/util/List;Z)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;updateFallDistanceAndCheckFallDamage(DZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V"))
    private void galaxy$fallAlongDown(Entity self, double ya, boolean onGround,
            net.minecraft.world.level.block.state.BlockState state, BlockPos pos, Operation<Void> original,
            java.util.List<?> movements, boolean accumulate) {
        // Minecraft 26.4: the fall is counted from this tick's moves, after block effects.
        Direction down = galaxy$down();
        if (down != null) {
            Vec3 d = down.getUnitVec3();
            ya = 0.0;
            for (Object part : movements) {
                EntityMovementAccess move = (EntityMovementAccess) part;
                ya -= move.galaxy$to().subtract(move.galaxy$from()).dot(d);
            }
    *///?} else {
    @WrapOperation(method = "move", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;checkFallDamage(DZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V"))
    private void galaxy$fallAlongDown(Entity self, double ya, boolean onGround,
            net.minecraft.world.level.block.state.BlockState state, BlockPos pos, Operation<Void> original) {
        Direction down = galaxy$down();
        if (down != null) {
            ya = -position().subtract(galaxy$fallStart).dot(down.getUnitVec3());
    //?}
        }
        galaxy$checkFall(self, ya, onGround, state, pos, original);
    }

    /** Same for players on the server, which get their moves from the player's game. */
    //? if >=26.4 {
    /*@WrapOperation(method = "updateFallDistanceAndCheckFallDamageForClientControlledEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;updateFallDistanceAndCheckFallDamage(DZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V"))
    private void galaxy$playerFallAlongDown(Entity self, double ya, boolean onGround,
            net.minecraft.world.level.block.state.BlockState state, BlockPos pos, Operation<Void> original, Vec3 movement,
            boolean onGroundArg) {
        Direction down = galaxy$down();
        if (down != null) {
            ya = -movement.dot(down.getUnitVec3());
    *///?} else {
    @WrapOperation(method = "doCheckFallDamage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;checkFallDamage(DZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V"))
    private void galaxy$playerFallAlongDown(Entity self, double ya, boolean onGround,
            net.minecraft.world.level.block.state.BlockState state, BlockPos pos, Operation<Void> original, double xa, double yaArg, double za,
            boolean onGroundArg) {
        Direction down = galaxy$down();
        if (down != null) {
            ya = -new Vec3(xa, yaArg, za).dot(down.getUnitVec3());
    //?}
        }
        galaxy$checkFall(self, ya, onGround, state, pos, original);
    }

    @Unique
    private void galaxy$checkFall(Entity self, double ya, boolean onGround,
            net.minecraft.world.level.block.state.BlockState state, BlockPos pos, Operation<Void> original) {
        GravityFrame frame = GravityFrames.of(self);
        if (frame != null && frame.isArriving()) {
            // Down from space or a charged jump: no fall until you've touched ground.
            self.resetFallDistance();
            ya = 0.0;
            if (onGround) {
                frame.setArriving(false);
            }
        }
        original.call(self, ya, onGround, state, pos);
    }

    /** The block holding you up: the one touching the bottom of your hitbox, along your down. */
    @Inject(method = "checkSupportingBlock", at = @At("HEAD"), cancellable = true)
    private void galaxy$supportAlongDown(boolean onGround, @Nullable Vec3 movement, CallbackInfo ci) {
        Direction down = galaxy$down();
        if (down == null) {
            return;
        }
        ci.cancel();
        if (!onGround) {
            onGroundNoBlocks = false;
            mainSupportingBlockPos = Optional.empty();
            return;
        }
        AABB box = getBoundingBox();
        double eps = 1.0E-6;
        AABB area = switch (down) {
            case DOWN -> new AABB(box.minX, box.minY - eps, box.minZ, box.maxX, box.minY, box.maxZ);
            case UP -> new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + eps, box.maxZ);
            case NORTH -> new AABB(box.minX, box.minY, box.minZ - eps, box.maxX, box.maxY, box.minZ);
            case SOUTH -> new AABB(box.minX, box.minY, box.maxZ, box.maxX, box.maxY, box.maxZ + eps);
            case WEST -> new AABB(box.minX - eps, box.minY, box.minZ, box.minX, box.maxY, box.maxZ);
            case EAST -> new AABB(box.maxX, box.minY, box.minZ, box.maxX + eps, box.maxY, box.maxZ);
        };
        Optional<BlockPos> support = galaxy$self().level().findSupportingBlock(galaxy$self(), area);
        if (support.isEmpty() && movement != null && !onGroundNoBlocks) {
            // Walked off an edge this tick: vanilla looks where you just were.
            Vec3 flat = movement.subtract(down.getUnitVec3().scale(movement.dot(down.getUnitVec3())));
            support = galaxy$self().level().findSupportingBlock(galaxy$self(), area.move(flat.scale(-1)));
        }
        mainSupportingBlockPos = support;
        onGroundNoBlocks = support.isEmpty();
    }

    /** The block {@code offset} below your feet, along your down. */
    @Inject(method = "getOnPos(F)Lnet/minecraft/core/BlockPos;", at = @At("HEAD"), cancellable = true)
    private void galaxy$onPosAlongDown(float offset, CallbackInfoReturnable<BlockPos> cir) {
        Direction down = galaxy$down();
        if (down == null) {
            return;
        }
        Vec3 probe = position().add(down.getUnitVec3().scale(offset));
        if (mainSupportingBlockPos.isEmpty()) {
            cir.setReturnValue(BlockPos.containing(probe));
            return;
        }
        BlockPos support = mainSupportingBlockPos.get();
        if (offset <= 1.0E-5F) {
            cir.setReturnValue(support);
            return;
        }
        // Like vanilla: the support's column, at the depth of the probe (a carpet on a block
        // gives the carpet for sounds and the block for effects).
        Direction.Axis axis = down.getAxis();
        int depth = (int) Math.floor(probe.get(axis));
        cir.setReturnValue(switch (axis) {
            case X -> new BlockPos(depth, support.getY(), support.getZ());
            case Y -> new BlockPos(support.getX(), depth, support.getZ());
            case Z -> new BlockPos(support.getX(), support.getY(), depth);
        });
    }

    /**
     * A player's "on ground" on the server comes from their game, which judges it its own
     * way. Before block effects (magma, soul sand...), a tilted player whose box touches solid
     * ground right along their down counts as standing on it, whatever the game said.
     */
    //? if >=26.4 {
    /*@Inject(method = "applyEffectsFromBlocks(Ljava/util/List;Z)V", at = @At("HEAD"))
    private void galaxy$playerGroundOnServer(java.util.List<?> movements, boolean accumulateFallDistance, CallbackInfo ci) {
    *///?} else {
    @Inject(method = "applyEffectsFromBlocks(Ljava/util/List;)V", at = @At("HEAD"))
    private void galaxy$playerGroundOnServer(java.util.List<?> movements, CallbackInfo ci) {
    //?}
        Entity self = galaxy$self();
        if (!(self instanceof net.minecraft.world.entity.player.Player) || self.level().isClientSide()
                || self.onGround()) {
            return;
        }
        Direction down = galaxy$down();
        if (down == null) {
            return;
        }
        AABB box = getBoundingBox();
        if (self.level().noCollision(self, box.deflate(1.0E-7))
                && !self.level().noCollision(self, box.move(down.getUnitVec3().scale(1.0E-3)).deflate(1.0E-7))) {
            self.setOnGroundWithMovement(true, self.horizontalCollision, Vec3.ZERO);
        }
    }

    /**
     * When a player is hurt, the server sends them its own idea of their motion so knockback
     * shows. For players the server doesn't move, that idea is stale: lava, fire and magma
     * (which give no knockback) then flung the player off the planet. Use the motion their game
     * last reported instead; knockback, when there is any, is added on top afterwards.
     */
    @Inject(method = "markHurt", at = @At("HEAD"))
    private void galaxy$hurtWithKnownMotion(CallbackInfo ci) {
        if (galaxy$self() instanceof net.minecraft.server.level.ServerPlayer player
                && !GravityFrames.worldFor(player).fields().isEmpty()) {
            player.setDeltaMovement(player.getKnownMovement());
        }
    }

    /** Footsteps count the distance walked across the ground under you, not across world x and z. */
    @WrapOperation(method = "applyMovementEmissionAndPlaySound", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;horizontalDistance()D"))
    private double galaxy$distanceAcrossGround(Vec3 movement, Operation<Double> original) {
        Direction down = galaxy$down();
        if (down == null) {
            return original.call(movement);
        }
        Vec3 d = down.getUnitVec3();
        return movement.subtract(d.scale(movement.dot(d))).length();
    }
}
