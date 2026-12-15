package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Where wild Hydes live and how many, read from {@code data/<namespace>/hyde_habitat/*.json}. Every field is optional and
 * falls back to {@link #DEFAULT}, which describes Oblivion. Another mod's biomes join by tag, without code: add them to
 * {@code #merlins_inferno:hyde_habitat} (wanderers) and {@code #merlins_inferno:has_structure/hyde_den} (dens), or ship a
 * habitat file of their own. All values are provisional design numbers, kept here so playtests can move them.
 */
public record HydeHabitat(
        ResourceLocation id,
        Set<ResourceLocation> dimensions,
        TagKey<Biome> biomeTag,
        Set<ResourceLocation> biomeIds,
        TagKey<Block> surfaces,
        int minY, int maxY, int maxBlockLight, int minCircle,
        float wandererChance, float juvenileChance, int wandererSpacing, int tamedClearance,
        int[] socialWeights, float twinChance, float vacantDenChance,
        int[] phenotypeWeights, float inheritChance,
        int territoryRadius, int rangeRadius,
        long recolonizeCooldown, float recolonizeChance, int settlerMinDistance, int settlerMaxDistance,
        int disturbanceLimit, long residentTimeout,
        int wildMaturity, int gestation, long birthCooldown, int maxResidents, float conceiveChance,
        int satietyMin, int satietyMax, int chaseTicks) {

    public static final String DIRECTORY = "hyde_habitat";
    private static final ResourceLocation OBLIVION = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "oblivion");
    public static final TagKey<Biome> HABITAT_TAG = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_habitat"));
    public static final TagKey<Block> SURFACE_TAG = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_spawn_surface"));

    /** One in-game day, in ticks. */
    private static final int DAY = 24000;

    public static final HydeHabitat DEFAULT = new HydeHabitat(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "oblivion"), Set.of(OBLIVION), HABITAT_TAG, Set.of(),
            SURFACE_TAG, 132, 290, 7, 2,
            .45F, .25F, 64, 48,
            new int[] {0, 0, 25, 20, 40, 15}, .35F, .1F,
            new int[] {1, 1, 1}, .9F,
            20, 40,
            3L * DAY, .35F, 40, 112,
            6, 7L * DAY,
            4 * DAY, DAY, 4L * DAY, 4, .25F,
            3600, 9600, 240);

    public boolean inDimension(ResourceKey<Level> dimension) { return dimensions.contains(dimension.location()); }

    public boolean inBiome(Holder<Biome> biome) {
        return (biomeTag != null && biome.is(biomeTag)) || biome.unwrapKey().map(k -> biomeIds.contains(k.location())).orElse(false);
    }

    public HydeSocial rollSocial(RandomSource random) { return HydeSocial.roll(socialWeights, random); }

    /** No coat is better or rarer by default: every weight is 1 until design decides otherwise. */
    public HydePhenotype rollPhenotype(RandomSource random) {
        var coats = HydePhenotype.values();
        int total = 0;
        for (int i = 0; i < coats.length; i++) total += i < phenotypeWeights.length ? Math.max(0, phenotypeWeights[i]) : 0;
        if (total <= 0) return coats[random.nextInt(coats.length)];
        int pick = random.nextInt(total);
        for (int i = 0; i < coats.length; i++) {
            pick -= i < phenotypeWeights.length ? Math.max(0, phenotypeWeights[i]) : 0;
            if (pick < 0) return coats[i];
        }
        return coats[0];
    }

    /**
     * Provisional heredity, until a genetic model exists: a cub takes one parent's coat (either, evenly) with
     * {@code inheritChance}, otherwise the habitat's roll. Keeps families coherent without fixing any rule.
     */
    public HydePhenotype cubPhenotype(HydePhenotype mother, HydePhenotype father, RandomSource random) {
        if (random.nextFloat() >= inheritChance) return rollPhenotype(random);
        if (father == null) return mother;
        return random.nextBoolean() ? mother : father;
    }

    // ---- loading

    private static volatile List<HydeHabitat> loaded = List.of(DEFAULT);

    public static List<HydeHabitat> all() { return loaded; }

    /** The habitat for this place, or {@code null}: matching is by dimension, then biome. */
    public static HydeHabitat at(ResourceKey<Level> dimension, Holder<Biome> biome) {
        for (HydeHabitat h : loaded) if (h.inDimension(dimension) && h.inBiome(biome)) return h;
        return null;
    }

    /** The habitat that governs life in a dimension regardless of biome (dens, territories), or the default. */
    public static HydeHabitat of(ResourceKey<Level> dimension) {
        for (HydeHabitat h : loaded) if (h.inDimension(dimension)) return h;
        return DEFAULT;
    }

    public static void set(List<HydeHabitat> habitats) { loaded = habitats.isEmpty() ? List.of(DEFAULT) : List.copyOf(habitats); }

    public static HydeHabitat parse(ResourceLocation id, JsonObject json) {
        HydeHabitat d = DEFAULT;
        Set<ResourceLocation> dims = new HashSet<>();
        if (json.has("dimensions")) for (JsonElement e : GsonHelper.getAsJsonArray(json, "dimensions")) dims.add(ResourceLocation.parse(e.getAsString()));
        else dims.addAll(d.dimensions);
        TagKey<Biome> tag = d.biomeTag;
        Set<ResourceLocation> ids = new HashSet<>();
        if (json.has("biomes")) {
            JsonElement biomes = json.get("biomes");
            tag = null;
            List<JsonElement> entries = new ArrayList<>();
            if (biomes.isJsonArray()) biomes.getAsJsonArray().forEach(entries::add); else entries.add(biomes);
            for (JsonElement e : entries) {
                String s = e.getAsString();
                if (s.startsWith("#")) tag = TagKey.create(Registries.BIOME, ResourceLocation.parse(s.substring(1)));
                else ids.add(ResourceLocation.parse(s));
            }
        }
        TagKey<Block> surfaces = json.has("surfaces")
                ? TagKey.create(Registries.BLOCK, ResourceLocation.parse(GsonHelper.getAsString(json, "surfaces").replace("#", "")))
                : d.surfaces;
        JsonObject wander = GsonHelper.getAsJsonObject(json, "wanderers", new JsonObject());
        JsonObject groups = GsonHelper.getAsJsonObject(json, "groups", new JsonObject());
        JsonObject territory = GsonHelper.getAsJsonObject(json, "territory", new JsonObject());
        JsonObject life = GsonHelper.getAsJsonObject(json, "life", new JsonObject());
        JsonObject hunt = GsonHelper.getAsJsonObject(json, "hunting", new JsonObject());
        int[] social = d.socialWeights.clone();
        JsonObject socialJson = GsonHelper.getAsJsonObject(groups, "social_weights", new JsonObject());
        if (social.length < HydeSocial.values().length) social = java.util.Arrays.copyOf(social, HydeSocial.values().length);
        for (HydeSocial s : HydeSocial.values()) {
            social[s.ordinal()] = GsonHelper.getAsInt(socialJson, s.id(), social[s.ordinal()]);
        }
        int[] coats = d.phenotypeWeights.clone();
        JsonObject coatJson = GsonHelper.getAsJsonObject(groups, "phenotype_weights", new JsonObject());
        for (HydePhenotype p : HydePhenotype.values()) coats[p.ordinal()] = GsonHelper.getAsInt(coatJson, p.id(), coats[p.ordinal()]);
        return new HydeHabitat(id, Set.copyOf(dims), tag, Set.copyOf(ids), surfaces,
                GsonHelper.getAsInt(json, "min_y", d.minY), GsonHelper.getAsInt(json, "max_y", d.maxY),
                GsonHelper.getAsInt(json, "max_block_light", d.maxBlockLight), GsonHelper.getAsInt(json, "min_circle", d.minCircle),
                GsonHelper.getAsFloat(wander, "chance", d.wandererChance), GsonHelper.getAsFloat(wander, "juvenile_chance", d.juvenileChance),
                GsonHelper.getAsInt(wander, "spacing", d.wandererSpacing), GsonHelper.getAsInt(wander, "tamed_clearance", d.tamedClearance),
                social, GsonHelper.getAsFloat(groups, "twin_chance", d.twinChance),
                GsonHelper.getAsFloat(groups, "vacant_den_chance", d.vacantDenChance),
                coats, GsonHelper.getAsFloat(groups, "inherit_chance", d.inheritChance),
                GsonHelper.getAsInt(territory, "den_radius", d.territoryRadius), GsonHelper.getAsInt(territory, "range_radius", d.rangeRadius),
                GsonHelper.getAsLong(territory, "recolonize_cooldown", d.recolonizeCooldown),
                GsonHelper.getAsFloat(territory, "recolonize_chance", d.recolonizeChance),
                GsonHelper.getAsInt(territory, "settler_min_distance", d.settlerMinDistance),
                GsonHelper.getAsInt(territory, "settler_max_distance", d.settlerMaxDistance),
                GsonHelper.getAsInt(territory, "disturbance_limit", d.disturbanceLimit),
                GsonHelper.getAsLong(territory, "resident_timeout", d.residentTimeout),
                GsonHelper.getAsInt(life, "wild_maturity", d.wildMaturity), GsonHelper.getAsInt(life, "gestation", d.gestation),
                GsonHelper.getAsLong(life, "birth_cooldown", d.birthCooldown), GsonHelper.getAsInt(life, "max_residents", d.maxResidents),
                GsonHelper.getAsFloat(life, "conceive_chance", d.conceiveChance),
                GsonHelper.getAsInt(hunt, "satiety_min", d.satietyMin), GsonHelper.getAsInt(hunt, "satiety_max", d.satietyMax),
                GsonHelper.getAsInt(hunt, "chase_ticks", d.chaseTicks));
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID)
    public static final class Loader extends SimpleJsonResourceReloadListener {
        public Loader() { super(new com.google.gson.Gson(), DIRECTORY); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            List<HydeHabitat> habitats = new ArrayList<>();
            files.forEach((id, json) -> {
                try {
                    if (json.isJsonObject() && GsonHelper.getAsBoolean(json.getAsJsonObject(), "enabled", true))
                        habitats.add(parse(id, json.getAsJsonObject()));
                } catch (RuntimeException e) {
                    com.mojang.logging.LogUtils.getLogger().error("Skipping Hyde habitat {}: {}", id, e.getMessage());
                }
            });
            set(habitats);
        }

        @SubscribeEvent
        static void register(AddReloadListenerEvent event) { event.addListener(new Loader()); }
    }
}
