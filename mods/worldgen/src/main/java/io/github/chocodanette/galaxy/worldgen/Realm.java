package io.github.chocodanette.galaxy.worldgen;

import java.util.Arrays;
import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/**
 * Which of the pack's three galaxies a world is: the overworld, the Nether or the End. All
 * three are built the same way (endless space full of planets, cut into sectors), but each
 * has its own kinds of planets and its own layout, so the Nether at the same spot as the
 * overworld looks nothing like it.
 */
public enum Realm implements StringRepresentable {
    OVERWORLD("overworld", 0L),
    NETHER("nether", 0x4E37E5C0FFEE1L),
    END("end", 0xE4D0F7A15EEDL);

    public static final Codec<Realm> CODEC = StringRepresentable.fromEnum(Realm::values);

    private final String name;
    private final long salt;

    Realm(String name, long salt) {
        this.name = name;
        this.salt = salt;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /**
     * The seed this realm's galaxy is laid out from. The overworld uses the world seed as it
     * is, so its planets stay where they were before the other realms existed.
     */
    long seed(long worldSeed) {
        return this == OVERWORLD ? worldSeed : Hashing.mix(worldSeed ^ salt, 0x5EA1L, 0x7EA1L);
    }

    /**
     * Whether this realm's middle planet is a giant: the overworld's spawn planet is, so there's
     * plenty of room to start a base (Lucas, 2026-12-04). The Nether's and End's stay normal size.
     */
    public boolean giantHome() {
        return this == OVERWORLD;
    }

    /** The kinds of planets found in this realm. */
    public List<PlanetTheme> themes() {
        return Arrays.stream(PlanetTheme.values()).filter(theme -> theme.realm() == this).toList();
    }

    /**
     * The kind of the planet at the middle of this realm: where players start in the
     * overworld and where they arrive in the End. Never a sea, so nobody lands in one.
     */
    public PlanetTheme homeTheme() {
        return switch (this) {
            case OVERWORLD -> PlanetTheme.VERDANT;
            case NETHER -> PlanetTheme.CRIMSON;
            case END -> PlanetTheme.VOID;
        };
    }
}
