package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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
        Direction down = PlanetBlockUp.downFor(level, pos, asState());
        if (down != Direction.DOWN) {
            cir.setReturnValue(PlanetBlockUp.turnShape(cir.getReturnValue(), down));
        }
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN"), cancellable = true)
    private void galaxy$turnCollision(BlockGetter level, BlockPos pos, CollisionContext context,
            CallbackInfoReturnable<VoxelShape> cir) {
        Direction down = PlanetBlockUp.downFor(level, pos, asState());
        if (down != Direction.DOWN) {
            cir.setReturnValue(PlanetBlockUp.turnShape(cir.getReturnValue(), down));
        }
    }

    /** The cached collision shape is the upright one; turned blocks go through the turning path. */
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void galaxy$turnCachedCollision(BlockGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        if (PlanetBlockUp.downFor(level, pos, asState()) != Direction.DOWN) {
            cir.setReturnValue(getCollisionShape(level, pos, CollisionContext.empty()));
        }
    }
}
