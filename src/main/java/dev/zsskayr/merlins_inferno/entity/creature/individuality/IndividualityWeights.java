package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * How a species' individuals are drawn, from {@code data/<namespace>/creature_individuality/<species>.json}. Every field
 * is optional. The first trait is always a strength; the second, when there is one, may be a flaw. Weights are about
 * what is common, never about coat: a phenotype has no say here.
 */
public record IndividualityWeights(Map<Personality, Integer> personalities, Map<String, Integer> traits,
                                   float secondTraitChance, float flawChance) {
    public static final String DIRECTORY = "creature_individuality";
    public static final IndividualityWeights DEFAULT = new IndividualityWeights(Map.of(), Map.of(), .4F, .35F);
    private static volatile Map<String, IndividualityWeights> loaded = Map.of();

    public static IndividualityWeights of(String species) { return loaded.getOrDefault(species, DEFAULT); }

    static void set(Map<String, IndividualityWeights> weights) { loaded = Map.copyOf(weights); }

    public int weight(Personality p) { return Math.max(0, personalities.getOrDefault(p, 10)); }

    public int weight(Trait t) { return Math.max(0, traits.getOrDefault(t.id(), 10)); }

    /** One new individual. Rolled once in its life. */
    public Individuality roll(String species, RandomSource random) {
        Personality personality = Personality.CALM;
        int total = 0;
        for (Personality p : Personality.values()) total += weight(p);
        if (total > 0) {
            int pick = random.nextInt(total);
            for (Personality p : Personality.values()) if ((pick -= weight(p)) < 0) { personality = p; break; }
        }
        List<Trait> traits = new ArrayList<>(CreatureTraits.MAX);
        Trait first = pick(traits, species, false, random);
        if (first != null) traits.add(first);
        if (random.nextFloat() < secondTraitChance) {
            Trait second = pick(traits, species, random.nextFloat() < flawChance, random);
            if (second != null) traits.add(second);
        }
        return new Individuality(personality, traits).with(Genes.wild(random));
    }

    /**
     * A trait of the given kind that may join those held, by weight; null if none can. The young draw through
     * here too, so its rules and the spawn's are the same.
     */
    public Trait pick(List<Trait> held, String species, boolean flaw, RandomSource random) {
        List<Trait> candidates = new ArrayList<>();
        int total = 0;
        for (Trait t : CreatureTraits.forSpecies(species)) {
            if (t.negative() != flaw || weight(t) == 0 || !CreatureTraits.compatible(held, t, species)) continue;
            candidates.add(t);
            total += weight(t);
        }
        if (total == 0) return null;
        int pick = random.nextInt(total);
        for (Trait t : candidates) if ((pick -= weight(t)) < 0) return t;
        return null;
    }

    static IndividualityWeights parse(JsonObject json) {
        Map<Personality, Integer> personalities = new EnumMap<>(Personality.class);
        JsonObject p = GsonHelper.getAsJsonObject(json, "personality_weights", new JsonObject());
        for (Personality value : Personality.values())
            if (p.has(value.id())) personalities.put(value, GsonHelper.getAsInt(p, value.id()));
        Map<String, Integer> traits = new HashMap<>();
        JsonObject t = GsonHelper.getAsJsonObject(json, "trait_weights", new JsonObject());
        for (String id : t.keySet()) {
            if (CreatureTraits.byId(id) == null) throw new IllegalArgumentException("unknown trait " + id);
            traits.put(id, GsonHelper.getAsInt(t, id));
        }
        return new IndividualityWeights(personalities, traits,
                GsonHelper.getAsFloat(json, "second_trait_chance", DEFAULT.secondTraitChance),
                GsonHelper.getAsFloat(json, "flaw_chance", DEFAULT.flawChance));
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID)
    public static final class Loader extends SimpleJsonResourceReloadListener {
        public Loader() { super(new com.google.gson.Gson(), DIRECTORY); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, IndividualityWeights> weights = new HashMap<>();
            files.forEach((id, json) -> {
                try {
                    if (json.isJsonObject()) weights.put(id.getPath(), parse(json.getAsJsonObject()));
                } catch (RuntimeException e) {
                    com.mojang.logging.LogUtils.getLogger().error("Skipping creature individuality {}: {}", id, e.getMessage());
                }
            });
            set(weights);
        }

        @SubscribeEvent
        static void register(AddReloadListenerEvent event) { event.addListener(new Loader()); }
    }
}
