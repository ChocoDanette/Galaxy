package io.github.chocodanette.galaxy.gravity.mixin.client;

import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=26.3 {
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
//?} else {
/*import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.world.entity.player.Player;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
//? if >=26.3 {
import net.minecraft.world.phys.AABB;
//?}
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrame;
import io.github.chocodanette.galaxy.gravity.GravityFrames;

/**
 * The "head inside a block" overlay tests points around the eyes, measured along world up
 * from the feet. On a planet's side or underside those points land inside the planet, which
 * covered the screen with the block's texture. Test around the real, tilted eyes instead.
 */
//? if >=26.3 {
@Mixin(LevelExtractor.class)
//?} else {
/*@Mixin(ScreenEffectRenderer.class)
*///?}
public abstract class LevelExtractorMixin {
    //? if >=26.2 {
    @Inject(method = "getViewBlockingStateAndPos", at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "getOverlayBlock", at = @At("HEAD"), cancellable = true)
    *///?}
    //? if >=26.3 {
    private static void galaxy$tiltedViewBlocking(LocalPlayer player, Frustum frustum,
    //?} else {
    /*private static void galaxy$tiltedViewBlocking(Player player,
    *///?}
            CallbackInfoReturnable<Pair<BlockState, BlockPos>> cir) {
        GravityFrame frame = GravityFrames.tilted(player);
        if (frame == null) {
            return;
        }
        if (player.noPhysics) {
            cir.setReturnValue(null);
            return;
        }
        // Test like vanilla, but around the hitbox as it really stands: the points must stay
        // inside the box. (Turning them with the frame let them poke out of the box's corners
        // into any wall you stood against, covering the screen with that wall's texture.)
        Vec3 eyes = player.getEyePosition();
        //? if >=26.3 {
        AABB nearPlane = frustum.getNearPlaneBounds().move(eyes);
        //?}
        Direction.Axis upAxis = GravityFrames.boxAxis(frame).getAxis();
        Vec3 center = player.getBoundingBox().getCenter();
        double side = player.getBbWidth() * 0.8;
        double vertical = 0.1 * player.getScale();
        for (int i = 0; i < 8; i++) {
            double a = ((i >> 0) % 2 - 0.5) * side;
            double v = ((i >> 1) % 2 - 0.5) * vertical;
            double b = ((i >> 2) % 2 - 0.5) * side;
            Vec3 point = switch (upAxis) {
                case X -> new Vec3(eyes.x + v, center.y + a, center.z + b);
                case Y -> new Vec3(center.x + a, eyes.y + v, center.z + b);
                case Z -> new Vec3(center.x + a, center.y + b, eyes.z + v);
            };
            BlockPos pos = BlockPos.containing(point);
            BlockState state = player.level().getBlockState(pos);
            //? if >=26.3 {
            if (state.getRenderShape() != RenderShape.INVISIBLE && state.isViewBlocking(player.level(), pos, nearPlane)) {
            //?} else {
            /*if (state.getRenderShape() != RenderShape.INVISIBLE && state.isViewBlocking(player.level(), pos)) {
            *///?}
                cir.setReturnValue(Pair.of(state, pos));
                return;
            }
        }
        cir.setReturnValue(null);
    }
}
