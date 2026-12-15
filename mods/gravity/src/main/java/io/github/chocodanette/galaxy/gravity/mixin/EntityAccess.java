package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

/** Calls Entity's protected fall check (overridden by living entities and players). */
@Mixin(Entity.class)
public interface EntityAccess {
    @Invoker("checkFallDamage")
    //? if >=26.4 {
    /*void galaxy$checkFallDamage(boolean onGround, BlockState state, BlockPos pos);
    *///?} else {
    void galaxy$checkFallDamage(double ya, boolean onGround, BlockState state, BlockPos pos);
    //?}
}
