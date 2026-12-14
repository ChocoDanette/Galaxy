package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.MagmaCube;

import io.github.chocodanette.galaxy.gravity.PlanetJumps;

/**
 * Slimes and magma cubes hop along their own "up". Their jump sets world Y speed directly,
 * so on a planet's side they slid along the ground, and upside down (inside a hollow planet)
 * they hopped into the ground.
 */
@Mixin({Slime.class, MagmaCube.class})
public abstract class CubeMobJumpMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void galaxy$hopAlongUp(CallbackInfo ci) {
        Slime self = (Slime) (Object) this;
        float power = ((LivingEntityAccess) self).galaxy$jumpPower();
        if ((Object) this instanceof MagmaCube) {
            power += self.getSize() * 0.1F;
        }
        if (PlanetJumps.jump(self, power)) {
            ci.cancel();
        }
    }
}
