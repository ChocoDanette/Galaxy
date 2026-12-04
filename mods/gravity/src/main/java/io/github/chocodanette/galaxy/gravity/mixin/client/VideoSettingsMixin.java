package io.github.chocodanette.galaxy.gravity.mixin.client;

import java.util.Arrays;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.serialization.Codec;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;

import io.github.chocodanette.galaxy.gravity.GravityConfig;

/**
 * Adds "Gravity Bubbles: Fast / Fancy" to Options, Video Settings, with the other quality
 * settings. It is the same setting as in the mod's own config ({@link GravityConfig#BUBBLES}).
 */
@Mixin(VideoSettingsScreen.class)
public abstract class VideoSettingsMixin extends OptionsSubScreen {
    private VideoSettingsMixin(Screen lastScreen, Options options, Component title) {
        super(lastScreen, options, title);
    }

    @Inject(method = "addOptions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/OptionsList;addSmall([Lnet/minecraft/client/OptionInstance;)V",
            ordinal = 1, shift = At.Shift.AFTER))
    private void galaxy$addBubbles(CallbackInfo ci) {
        if (this.list == null) {
            return;
        }
        OptionInstance<GravityConfig.Bubbles> bubbles = new OptionInstance<>(
                "galaxy_gravity.options.bubbles",
                OptionInstance.cachedConstantTooltip(Component.translatable("galaxy_gravity.options.bubbles.tooltip")),
                (caption, value) -> Options.genericValueLabel(caption,
                        Component.translatable("galaxy_gravity.options.bubbles." + value.name().toLowerCase(java.util.Locale.ROOT))),
                new OptionInstance.Enum<>(Arrays.asList(GravityConfig.Bubbles.values()),
                        Codec.STRING.xmap(GravityConfig.Bubbles::valueOf, GravityConfig.Bubbles::name)),
                GravityConfig.BUBBLES.get(),
                value -> {
                    GravityConfig.BUBBLES.set(value);
                    GravityConfig.BUBBLES.save();
                });
        this.list.addSmall(new OptionInstance<?>[] {bubbles});
    }
}
