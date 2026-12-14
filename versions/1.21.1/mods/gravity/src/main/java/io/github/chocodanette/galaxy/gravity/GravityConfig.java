package io.github.chocodanette.galaxy.gravity;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Your own settings for Galaxy Gravity (each player's game, not the server). Change them in
 * the game: Mods, Galaxy Gravity, Config.
 */
public final class GravityConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /** Keep looking at the same spot when gravity turns you, instead of the view sweeping round. */
    public static final ModConfigSpec.BooleanValue STEADY_CAMERA = BUILDER
            .comment("When gravity turns you (over a planet's edge, onto a wall), keep looking at the same spot:",
                    "the world turns around your view instead of your view sweeping with your body.")
            .translation("galaxy_gravity.configuration.steady_camera")
            .define("steady_camera", false);

    /** How gravity range bubbles are drawn (also in Options, Video Settings). */
    public enum Bubbles {
        /** A plain see-through light blue shell (the original look). */
        FAST,
        /** A soft glow at the bubble's outline with a slow shimmer, nearly clear in the middle. */
        FANCY
    }

    public static final ModConfigSpec.EnumValue<Bubbles> BUBBLES = BUILDER
            .comment("How gravity range bubbles look: FAST is a plain see-through shell,",
                    "FANCY a subtle glow at the outline with a slow shimmer.")
            .translation("galaxy_gravity.configuration.bubbles")
            .defineEnum("bubbles", Bubbles.FANCY);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private GravityConfig() {
    }
}
