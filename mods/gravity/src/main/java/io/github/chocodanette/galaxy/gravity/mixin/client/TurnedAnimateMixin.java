package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetFluids;
import io.github.chocodanette.galaxy.gravity.PlantNudges;
import io.github.chocodanette.galaxy.gravity.TurnedAttach;
import io.github.chocodanette.galaxy.gravity.client.TurnedBlockModels;

/**
 * Particles a block makes by itself (torch and candle flames, campfire smoke, furnace fire,
 * redstone dust, fire...) come from the block's own {@code animateTick}, which places them for
 * an upright block: a torch's flame 0.7 above the bottom of its space. A block facing its
 * planet is drawn turned around its center, so while its {@code animateTick} runs, its
 * neighbors are seen in its own frame ({@link TurnedAttach}) and every particle it makes is
 * placed turned the same way around its center, right where the drawn block shows it. Their
 * speed is already read in the planet's frame (ParticleMixin), so only the spot is turned.
 * This covers every block, vanilla or modded.
 */
@Mixin(ClientLevel.class)
public abstract class TurnedAnimateMixin {
    /** The block whose {@code animateTick} runs now, if it is turned. Ticks run on one thread. */
    @Unique
    private @Nullable BlockPos galaxy$turnedPos;
    @Unique
    private Direction galaxy$turnedDown = Direction.DOWN;

    @WrapOperation(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;animateTick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void galaxy$turnedAnimateTick(Block block, BlockState state, Level level, BlockPos pos, RandomSource random,
            Operation<Void> original) {
        Direction down = TurnedBlockModels.downFor(pos, state);
        if (down == Direction.DOWN) {
            original.call(block, state, level, pos, random);
            return;
        }
        Object running = TurnedAttach.enter(level, down);
        galaxy$turnedPos = pos.immutable();
        galaxy$turnedDown = down;
        PlantNudges.startUpright();
        try {
            original.call(block, state, level, pos, random);
        } finally {
            PlantNudges.endUpright();
            galaxy$turnedPos = null;
            galaxy$turnedDown = Direction.DOWN;
            TurnedAttach.leave(running);
        }
    }

    @WrapMethod(method = "doAddParticle")
    private void galaxy$turnedParticleSpot(ParticleOptions particle, boolean overrideLimiter, boolean alwaysShow,
            double x, double y, double z, double xd, double yd, double zd, Operation<Void> original) {
        BlockPos pos = galaxy$turnedPos;
        if (pos != null) {
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 0.5;
            double cz = pos.getZ() + 0.5;
            float[] t = PlanetFluids.turn(galaxy$turnedDown, (float) (x - cx), (float) (y - cy), (float) (z - cz));
            x = cx + t[0];
            y = cy + t[1];
            z = cz + t[2];
        }
        original.call(particle, overrideLimiter, alwaysShow, x, y, z, xd, yd, zd);
    }
}
