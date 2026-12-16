package io.github.chocodanette.galaxy.gravity.mixin;
//? if >=26.4 {
/*
import java.util.List;
*///?}

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

//? if >=26.4 {
/*import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
*///?} else {
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidType;
//?}

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * Swimming up (jump) and down (sneak) in water or lava go along the planet's up, not world up.
 * These replace NeoForge's default versions, which are the same with world up.
 */
@Mixin(LivingEntity.class)
public abstract class SwimMixin {
    /** How hard one tick of swimming pushes, as in vanilla. */
    @Unique
    private static final double GALAXY$SWIM_PUSH = 0.04F;

    //? if >=26.4 {
    /*// Minecraft 26.4: NeoForge's FluidType is gone; every "jump in liquid" push goes through here.
    public void jumpInLiquid(List<Holder<Fluid>> fluidTypes, double xd, double yd, double zd) {
        LivingEntity self = (LivingEntity) (Object) this;
        double multiplier = 1.0;
        for (Holder<Fluid> fluid : fluidTypes) {
            if (fluid.is(FluidTags.SWIMMABLE)) {
                multiplier = self.getAttributeValue(NeoForgeMod.SWIM_SPEED);
                break;
            }
        }
        // Every caller pushes straight up (x = z = 0): send that push along the planet's up.
        Vec3 push = galaxy$up(self).scale(yd).add(xd, 0.0, zd);
        self.addDeltaMovement(push.scale(multiplier));
    }

    public void goDownInLiquid(Fluid fluid) {
        LivingEntity self = (LivingEntity) (Object) this;
        double multiplier = fluid.builtInRegistryHolder().is(FluidTags.SWIMMABLE)
                ? self.getAttributeValue(NeoForgeMod.SWIM_SPEED)
                : 1.0;
        self.addDeltaMovement(galaxy$up(self).scale(-GALAXY$SWIM_PUSH * multiplier));
    }

    @Unique
    private static Vec3 galaxy$up(LivingEntity self) {
        GravityFrame frame = GravityFrames.tilted(self);
        return frame != null ? frame.up() : new Vec3(0.0, 1.0, 0.0);
    *///?} else {
    public void jumpInFluid(FluidType type) {
        galaxy$swim(type, 1.0);
    }

    public void sinkInFluid(FluidType type) {
        galaxy$swim(type, -1.0);
    }

    @Unique
    private void galaxy$swim(FluidType type, double sign) {
        LivingEntity self = (LivingEntity) (Object) this;
        double multiplier = type == NeoForgeMod.WATER_TYPE.value()
                ? self.getAttributeValue(NeoForgeMod.SWIM_SPEED)
                : 1.0;
        GravityFrame frame = GravityFrames.tilted(self);
        Vec3 up = frame != null ? frame.up() : new Vec3(0.0, 1.0, 0.0);
        self.setDeltaMovement(self.getDeltaMovement().add(up.scale(sign * GALAXY$SWIM_PUSH * multiplier)));
    //?}
    }
}
