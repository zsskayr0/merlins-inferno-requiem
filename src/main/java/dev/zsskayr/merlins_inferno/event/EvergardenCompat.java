package dev.zsskayr.merlins_inferno.event;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * How other mods reach the Evergarden.
 *
 * <p><b>Profiles.</b> <i>Native</i> is the dimension by itself. <i>Enhanced</i> is the built-in datapack
 * {@code evergarden_enhanced}, on by default and switchable per world: it files the Evergarden's biomes under the
 * vanilla and common biome tags, which is where other mods' biome modifiers look, so their ores, plants and mobs
 * arrive without either side knowing the other. <i>Expanded</i> (whole biomes of other mods inside the Evergarden)
 * needs the biome source itself and is not here yet.
 *
 * <p><b>Diagnostics.</b> When a world starts, one log line says which profile is on and what each other mod ended up
 * adding to the Evergarden's own biomes; a mod from the tested list that is installed but added nothing gets a
 * warning, since that usually means it keys its worldgen on the Overworld dimension instead of on biome tags.
 * See {@code docs/evergarden-compat.md}.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class EvergardenCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceLocation ENHANCED_PACK = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "packs/evergarden_enhanced");
    public static final TagKey<Biome> EVERGARDEN_BIOMES = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "evergarden_biomes"));

    /** Mods whose worldgen has been checked against the Evergarden, by mod id. A test list, not a promise. */
    private static final List<String> TESTED = List.of("create", "ae2", "mekanism", "farmersdelight");

    private EvergardenCompat() {
    }

    /** Registered on the mod bus from the mod's constructor. */
    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.SERVER_DATA) {
            event.addPackFinders(ENHANCED_PACK, PackType.SERVER_DATA, Component.translatable("pack.merlins_inferno.evergarden_enhanced"),
                    PackSource.BUILT_IN, false, Pack.Position.TOP);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        Registry<Biome> biomes = event.getServer().registryAccess().registryOrThrow(Registries.BIOME);
        Map<String, int[]> byMod = new TreeMap<>(); // namespace -> {features, spawns}
        boolean enhanced = false;
        int count = 0;
        for (Holder<Biome> biome : biomes.getTagOrEmpty(EVERGARDEN_BIOMES)) {
            count++;
            enhanced |= biome.is(BiomeTags.IS_OVERWORLD);
            for (HolderSet<PlacedFeature> step : biome.value().getGenerationSettings().features()) {
                for (Holder<PlacedFeature> feature : step) {
                    feature.unwrapKey().ifPresent(key -> tally(byMod, key.location().getNamespace(), 0));
                }
            }
            for (MobCategory category : MobCategory.values()) {
                for (MobSpawnSettings.SpawnerData spawner : biome.value().getMobSettings().getMobs(category).unwrap()) {
                    ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(spawner.type);
                    tally(byMod, id.getNamespace(), 1);
                }
            }
        }
        StringBuilder others = new StringBuilder();
        for (Map.Entry<String, int[]> e : byMod.entrySet()) {
            if (!e.getKey().equals("minecraft") && !e.getKey().equals(Merlins_inferno.MODID)) {
                others.append(others.length() == 0 ? "" : ", ").append(e.getKey()).append(" (").append(e.getValue()[0]).append(" features, ")
                        .append(e.getValue()[1]).append(" spawns)");
            }
        }
        LOGGER.info("Evergarden compat: profile {}, {} native biomes; added by other mods: {}", enhanced ? "Enhanced" : "Native", count,
                others.length() == 0 ? "nothing" : others);
        for (String mod : TESTED) {
            if (ModList.get().isLoaded(mod) && !byMod.containsKey(mod)) {
                LOGGER.warn("Evergarden compat: {} is installed but adds nothing to the Evergarden's biomes{}", mod,
                        enhanced ? "; its worldgen is probably tied to the Overworld dimension rather than to biome tags (see docs/evergarden-compat.md)"
                                : "; the evergarden_enhanced datapack is off in this world");
            }
        }
    }

    private static void tally(Map<String, int[]> byMod, String namespace, int slot) {
        byMod.computeIfAbsent(namespace, n -> new int[2])[slot]++;
    }
}
