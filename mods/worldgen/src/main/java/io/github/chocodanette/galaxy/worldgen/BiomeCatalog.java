package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/**
 * Every biome a galaxy's planets can be: all biomes of the dimension, read from the
 * {@code minecraft:is_overworld}, {@code is_nether} and {@code is_end} tags (and the
 * {@code c:} ones), so a mod that adds biomes (Biomes O' Plenty...) gets planets of them.
 * Each biome's tags decide its kind of planet: oceans and rivers get seas, deep oceans are
 * water planets, the rest is land.
 *
 * Until the server loads the real list, a fixed list of vanilla biomes stands in (the unit
 * tests use it too).
 */
public final class BiomeCatalog {
    private static final Logger LOGGER = LogUtils.getLogger();

    private BiomeCatalog() {
    }

    private static volatile Map<Realm, List<PlanetBiome>> current = defaults();

    /** The biomes the planets of a dimension can be, in a fixed order. */
    public static List<PlanetBiome> of(Realm realm) {
        return current.get(realm);
    }

    /** This biome as the catalog knows it (a land biome with no traits when it isn't listed). */
    static PlanetBiome find(ResourceKey<Biome> key) {
        for (List<PlanetBiome> list : current.values()) {
            for (PlanetBiome biome : list) {
                if (biome.key().equals(key)) {
                    return biome;
                }
            }
        }
        return new PlanetBiome(key, PlanetKind.LAND, 0);
    }

    /** Biomes of one kind of planet (a lava sea covers any Nether biome). */
    static List<PlanetBiome> ofKind(PlanetKind kind) {
        PlanetKind wanted = kind.biomeKind();
        List<PlanetBiome> list = new ArrayList<>();
        for (PlanetBiome biome : of(kind.realm())) {
            if (biome.kind() == wanted) {
                list.add(biome.as(kind));
            }
        }
        return list;
    }

    /** The biome of the planet at the middle of a realm, where players start or arrive. */
    static PlanetBiome arrival(Realm realm) {
        String name = switch (realm) {
            case OVERWORLD -> "plains";
            case NETHER -> "crimson_forest";
            case END -> "end_highlands";
        };
        PlanetBiome biome = find(PlanetBiome.vanilla(name));
        return biome.kind().realm() == realm ? biome : ofKind(realm.homeKind()).getFirst();
    }

    /** Whether a kind of planet has any biome to be (a pack might remove all oceans). */
    static boolean hasBiomes(PlanetKind kind) {
        return !ofKind(kind).isEmpty();
    }

    /** How many biomes each sector favors: they're much more common there. */
    static final int FAVORITES = 3;
    /** How much more often a sector's favorite biomes come up. */
    static final int FAVORITE_BOOST = 6;

    /**
     * Picks a biome for a planet of this kind. Each sector favors a few biomes (see
     * {@link Sector}), so crossing into the next sector changes the scenery.
     *
     * @param roll a number from 0 to 1 from the planet's seed
     */
    static PlanetBiome pick(PlanetKind kind, Sector sector, double roll) {
        List<PlanetBiome> list = ofKind(kind);
        if (list.isEmpty()) {
            return arrival(kind.realm()).as(kind);
        }
        int[] weights = new int[list.size()];
        int total = 0;
        for (int i = 0; i < list.size(); i++) {
            weights[i] = list.get(i).weight() * (sector.favors(i, list.size()) ? FAVORITE_BOOST : 1);
            total += weights[i];
        }
        double pick = roll * total;
        for (int i = 0; i < weights.length; i++) {
            pick -= weights[i];
            if (pick < 0) {
                return list.get(i);
            }
        }
        return list.getLast();
    }

    // ---------------------------------------------------------------- loading

    private static final TagKey<Biome> C_OVERWORLD = common("is_overworld");
    private static final TagKey<Biome> C_NETHER = common("is_nether");
    private static final TagKey<Biome> C_END = common("is_end");
    private static final TagKey<Biome> C_CAVE = common("is_cave");
    private static final TagKey<Biome> C_UNDERGROUND = common("is_underground");
    private static final TagKey<Biome> C_RARE = common("is_rare");
    private static final TagKey<Biome> C_MOUNTAIN = common("is_mountain");
    private static final TagKey<Biome> C_DRY = common("is_dry");

    private static TagKey<Biome> common(String path) {
        return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    /**
     * Reads every biome of each dimension from the biome tags. Called when a server starts,
     * once the tags are known, before any planet is built.
     */
    public static void load(HolderGetter<Biome> biomes) {
        Map<Realm, List<PlanetBiome>> loaded = new EnumMap<>(Realm.class);
        Map<ResourceKey<Biome>, Holder<Biome>> seen = new LinkedHashMap<>();
        for (Realm realm : Realm.values()) {
            Map<ResourceKey<Biome>, Holder<Biome>> members = new LinkedHashMap<>();
            for (TagKey<Biome> tag : switch (realm) {
                case OVERWORLD -> List.of(BiomeTags.IS_OVERWORLD, C_OVERWORLD);
                case NETHER -> List.of(BiomeTags.IS_NETHER, C_NETHER);
                case END -> List.of(BiomeTags.IS_END, C_END);
            }) {
                biomes.get(tag).ifPresent(set -> addAll(set, members));
            }
            List<PlanetBiome> list = new ArrayList<>();
            for (Map.Entry<ResourceKey<Biome>, Holder<Biome>> entry : members.entrySet()) {
                ResourceKey<Biome> key = entry.getKey();
                // A biome in two dimensions' tags belongs to the first; our own space biome never counts.
                if (seen.containsKey(key) || key.location().getNamespace().equals(GalaxyWorldgen.MODID)) {
                    continue;
                }
                seen.put(key, entry.getValue());
                list.add(describe(realm, key, entry.getValue()));
            }
            list.sort(Comparator.comparing(biome -> biome.key().location()));
            if (list.isEmpty()) {
                LOGGER.warn("No biomes tagged for the {} galaxy, using vanilla's", realm.getSerializedName());
                list = current.get(realm);
            }
            loaded.put(realm, List.copyOf(list));
        }
        current = loaded;
        GalaxyLayout.clearCaches();
        PlanetOres.clear();
        LOGGER.info("Planet biomes: {} overworld, {} nether, {} end", loaded.get(Realm.OVERWORLD).size(),
                loaded.get(Realm.NETHER).size(), loaded.get(Realm.END).size());
    }

    private static void addAll(HolderSet<Biome> set, Map<ResourceKey<Biome>, Holder<Biome>> into) {
        for (Holder<Biome> holder : set) {
            holder.unwrapKey().ifPresent(key -> into.putIfAbsent(key, holder));
        }
    }

    private static PlanetBiome describe(Realm realm, ResourceKey<Biome> key, Holder<Biome> holder) {
        PlanetKind kind = switch (realm) {
            case NETHER -> PlanetKind.NETHER;
            case END -> PlanetKind.END;
            case OVERWORLD -> holder.is(BiomeTags.IS_DEEP_OCEAN) ? PlanetKind.DEEP_OCEAN
                    : holder.is(BiomeTags.IS_OCEAN) || holder.is(BiomeTags.IS_RIVER) ? PlanetKind.OCEAN
                    : PlanetKind.LAND;
        };
        int traits = 0;
        if (!holder.value().hasPrecipitation() || holder.is(C_DRY)) {
            traits |= PlanetBiome.DRY;
        }
        if (holder.is(BiomeTags.IS_MOUNTAIN) || holder.is(BiomeTags.IS_BADLANDS) || holder.is(BiomeTags.IS_HILL)
                || holder.is(C_MOUNTAIN)) {
            traits |= PlanetBiome.ROCKY;
        }
        if (holder.is(C_CAVE) || holder.is(C_UNDERGROUND)) {
            traits |= PlanetBiome.CAVE;
        }
        if (holder.is(C_RARE)) {
            traits |= PlanetBiome.RARE;
        }
        return new PlanetBiome(key, kind, traits);
    }

    // ---------------------------------------------------------------- vanilla stand-in

    private static Map<Realm, List<PlanetBiome>> defaults() {
        Map<Realm, List<PlanetBiome>> map = new EnumMap<>(Realm.class);
        List<PlanetBiome> overworld = new ArrayList<>();
        int dry = PlanetBiome.DRY;
        int rocky = PlanetBiome.ROCKY;
        int cave = PlanetBiome.CAVE;
        int rare = PlanetBiome.RARE;
        add(overworld, PlanetKind.LAND, 0, "plains", "sunflower_plains", "snowy_plains", "swamp", "mangrove_swamp",
                "forest", "flower_forest", "birch_forest", "dark_forest", "pale_garden", "old_growth_birch_forest",
                "old_growth_pine_taiga", "old_growth_spruce_taiga", "taiga", "snowy_taiga", "jungle",
                "sparse_jungle", "bamboo_jungle", "meadow", "cherry_grove", "beach", "snowy_beach");
        add(overworld, PlanetKind.LAND, rare, "ice_spikes", "mushroom_fields");
        add(overworld, PlanetKind.LAND, dry, "desert", "savanna");
        add(overworld, PlanetKind.LAND, dry | rocky, "savanna_plateau", "windswept_savanna", "badlands",
                "eroded_badlands", "wooded_badlands");
        add(overworld, PlanetKind.LAND, rocky, "windswept_hills", "windswept_gravelly_hills", "windswept_forest",
                "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks", "stony_peaks", "stony_shore");
        add(overworld, PlanetKind.LAND, cave, "dripstone_caves", "lush_caves", "deep_dark");
        add(overworld, PlanetKind.OCEAN, 0, "ocean", "cold_ocean", "frozen_ocean", "lukewarm_ocean", "warm_ocean",
                "river", "frozen_river");
        add(overworld, PlanetKind.DEEP_OCEAN, 0, "deep_ocean", "deep_cold_ocean", "deep_frozen_ocean",
                "deep_lukewarm_ocean");
        List<PlanetBiome> nether = new ArrayList<>();
        add(nether, PlanetKind.NETHER, dry, "nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest",
                "basalt_deltas");
        List<PlanetBiome> end = new ArrayList<>();
        add(end, PlanetKind.END, 0, "the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens");
        for (List<PlanetBiome> list : List.of(overworld, nether, end)) {
            list.sort(Comparator.comparing(biome -> biome.key().location()));
        }
        map.put(Realm.OVERWORLD, List.copyOf(overworld));
        map.put(Realm.NETHER, List.copyOf(nether));
        map.put(Realm.END, List.copyOf(end));
        return map;
    }

    private static void add(List<PlanetBiome> list, PlanetKind kind, int traits, String... names) {
        for (String name : names) {
            list.add(new PlanetBiome(PlanetBiome.vanilla(name), kind, traits));
        }
    }
}
