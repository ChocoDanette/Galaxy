package io.github.chocodanette.galaxy.gravity.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import io.github.chocodanette.galaxy.gravity.PlanetBlockUp;
import io.github.chocodanette.galaxy.gravity.PlantNudges;
import io.github.chocodanette.galaxy.gravity.TurnedView;

/**
 * The outline and collision box of a block that faces its planet are turned with it, so a
 * crop on a planet's side is selected where it is drawn and farmland is short on its tilled side.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockShapeMixin {
    @Shadow
    protected abstract BlockState asState();

    @Shadow
    public abstract VoxelShape getCollisionShape(BlockGetter level, BlockPos pos, CollisionContext context);

    @Inject(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN"), cancellable = true)
    private void galaxy$turnShape(BlockGetter level, BlockPos pos, CollisionContext context,
            CallbackInfoReturnable<VoxelShape> cir) {
        if (GALAXY$MAKING_COLLISION.get() > 0) {
            return;
        }
        if (level instanceof TurnedView view) {
            cir.setReturnValue(galaxy$fromView(view, pos, cir.getReturnValue()));
            return;
        }
        Direction down = PlanetBlockUp.downFor(level, pos, asState());
        if (down != Direction.DOWN) {
            cir.setReturnValue(PlanetBlockUp.turnShape(cir.getReturnValue(), down));
        }
    }

    /**
     * The collision box, turned once. Most blocks build it from their outline
     * ({@code state.getShape}), which is turned on its own; while the collision box is being
     * made that inner outline is left upright, or it would be turned twice (open doors lay
     * flat on a planet's side and stairs turned sideways, so you couldn't walk through or onto them).
     */
    @WrapMethod(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;")
    private VoxelShape galaxy$turnCollision(BlockGetter level, BlockPos pos, CollisionContext context,
            Operation<VoxelShape> original) {
        VoxelShape shape;
        GALAXY$MAKING_COLLISION.set(GALAXY$MAKING_COLLISION.get() + 1);
        BlockPos nudge = galaxy$nudgeKey(level, pos);
        BlockPos before = nudge == null ? null : PlantNudges.start(nudge);
        try {
            shape = original.call(level, pos, context);
        } finally {
            GALAXY$MAKING_COLLISION.set(GALAXY$MAKING_COLLISION.get() - 1);
            if (nudge != null) {
                PlantNudges.end(before);
            }
        }
        if (level instanceof TurnedView view) {
            return galaxy$fromView(view, pos, shape);
        }
        Direction down = PlanetBlockUp.downFor(level, pos, asState());
        return down == Direction.DOWN ? shape : PlanetBlockUp.turnShape(shape, down);
    }

    /** A nudged plant's outline is made with the nudge of its own upright frame (see {@link PlantNudges}). */
    @WrapMethod(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;")
    private VoxelShape galaxy$nudgedShape(BlockGetter level, BlockPos pos, CollisionContext context,
            Operation<VoxelShape> original) {
        BlockPos nudge = galaxy$nudgeKey(level, pos);
        if (nudge == null) {
            return original.call(level, pos, context);
        }
        BlockPos before = PlantNudges.start(nudge);
        try {
            return original.call(level, pos, context);
        } finally {
            PlantNudges.end(before);
        }
    }

    /**
     * Where a nudged plant's nudge is picked from, or null for any block without a nudge.
     */
    @Unique
    private BlockPos galaxy$nudgeKey(BlockGetter level, BlockPos pos) {
        BlockState state = asState();
        if (!state.hasOffsetFunction()) {
            return null;
        }
        if (level instanceof TurnedView view) {
            // Seen from a turned neighbor: the nudge still comes from the plant's own real place.
            BlockPos real = view.real(pos);
            Direction own = PlanetBlockUp.canTurn(state) ? PlanetBlockUp.downFor(view.level(), real, state) : Direction.DOWN;
            return PlantNudges.uprightPos(real, own);
        }
        // Always set while an outline is made, even upright: the drawing hook must not be asked
        // from inside an outline (working out whether a block turns makes its outline: endless loop).
        return PlantNudges.uprightPos(pos, PlanetBlockUp.downFor(level, pos, state));
    }

    /** How deep this thread is in making collision boxes (see {@link #galaxy$turnCollision}). */
    @Unique
    private static final ThreadLocal<Integer> GALAXY$MAKING_COLLISION = ThreadLocal.withInitial(() -> 0);

    /**
     * A block seen from a turned neighbor (through its {@link TurnedView}): its real shape,
     * turned into the neighbor's upright frame.
     */
    @Unique
    private VoxelShape galaxy$fromView(TurnedView view, BlockPos pos, VoxelShape shape) {
        BlockState state = asState();
        Direction own = PlanetBlockUp.canTurn(state) ? PlanetBlockUp.downFor(view.level(), view.real(pos), state) : Direction.DOWN;
        return PlanetBlockUp.reshape(shape, own, view.down());
    }

    /** The cached collision shape is the upright one; turned blocks go through the turning path. */
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void galaxy$turnCachedCollision(BlockGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        if (level instanceof TurnedView || PlanetBlockUp.downFor(level, pos, asState()) != Direction.DOWN) {
            cir.setReturnValue(getCollisionShape(level, pos, CollisionContext.empty()));
        }
    }
}
