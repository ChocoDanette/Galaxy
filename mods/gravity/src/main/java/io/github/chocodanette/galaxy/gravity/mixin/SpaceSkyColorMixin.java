package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
//? if >=26.3 {
import net.minecraft.world.level.LevelAccessor;
//?}
//? if <26.4 {
import net.minecraft.world.level.biome.BiomeManager;
//?}

import io.github.chocodanette.galaxy.gravity.Space;

/**
 * Space keeps its own black sky and dark fog, even near a planet whose biome has a blue sky
 * (planets are vanilla biomes, so their plants and colors match). Other things a biome brings,
 * like its music, particles and water color, still apply.
 */
@Mixin(EnvironmentAttributeSystem.class)
public abstract class SpaceSkyColorMixin {
    @Unique
    private static final ThreadLocal<Boolean> galaxy$buildingSpace = ThreadLocal.withInitial(() -> false);

    //? if >=26.3 {
    @Inject(method = "addStaticLayers", at = @At("HEAD"))
    private static void galaxy$startLayers(EnvironmentAttributeSystem.Builder builder, LevelAccessor level, CallbackInfo ci) {
        galaxy$buildingSpace.set(level instanceof Level real && Space.isSpace(real));
    //?} else {
    /*@Inject(method = "addDefaultLayers", at = @At("HEAD"))
    private static void galaxy$startLayers(EnvironmentAttributeSystem.Builder builder, Level level, CallbackInfo ci) {
        galaxy$buildingSpace.set(Space.isSpace(level));
    *///?}
    }

    //? if >=26.3 {
    @Inject(method = "addStaticLayers", at = @At("RETURN"))
    private static void galaxy$endLayers(EnvironmentAttributeSystem.Builder builder, LevelAccessor level, CallbackInfo ci) {
    //?} else {
    /*@Inject(method = "addDefaultLayers", at = @At("RETURN"))
    private static void galaxy$endLayers(EnvironmentAttributeSystem.Builder builder, Level level, CallbackInfo ci) {
    *///?}
        galaxy$buildingSpace.set(false);
    }

    @Inject(method = "addBiomeLayerForAttribute", at = @At("HEAD"), cancellable = true)
    private static void galaxy$keepSpaceSky(EnvironmentAttributeSystem.Builder builder, EnvironmentAttribute<?> attribute,
            //? if >=26.4 {
            /*net.minecraft.world.level.biome.BiomeResolver biomes, CallbackInfo ci) {
            *///?} else {
            BiomeManager biomeManager, CallbackInfo ci) {
            //?}
        if (galaxy$buildingSpace.get()
                && (attribute == EnvironmentAttributes.SKY_COLOR || attribute == EnvironmentAttributes.FOG_COLOR)) {
            ci.cancel();
        }
    }
}
