package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if <26.2 {
/*import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Slime;
*///?} else {
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
//?}

import io.github.chocodanette.galaxy.gravity.PlanetJumps;

/**
 * Slimes and magma cubes hop along their own "up". Their jump sets world Y speed directly,
 * so on a planet's side they slid along the ground, and upside down (inside a hollow planet)
 * they hopped into the ground.
 */
//? if <26.2 {
/*@Mixin({Slime.class, MagmaCube.class})
*///?} else {
@Mixin({AbstractCubeMob.class, MagmaCube.class})
//?}
public abstract class CubeMobJumpMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void galaxy$hopAlongUp(CallbackInfo ci) {
        //? if <26.2 {
        /*Slime self = (Slime) (Object) this;
        *///?} else {
        AbstractCubeMob self = (AbstractCubeMob) (Object) this;
        //?}
        float power = ((LivingEntityAccess) self).galaxy$jumpPower();
        if ((Object) this instanceof MagmaCube) {
            power += self.getSize() * 0.1F;
        }
        if (PlanetJumps.jump(self, power)) {
            ci.cancel();
        }
    }
}
