package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;

import org.slf4j.Logger;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * Pools of ready-made epitaphs, from {@code data/<namespace>/tomb_epitaph/<name>.json}:
 * <pre>{"entries": [{"script": "ancient", "lines": ["HERE SLEEPS", "THE WARDEN"], "weight": 2}, ...]}</pre>
 * A tomb whose block entity has {@code EpitaphPool: "<namespace>:<name>"} (from a structure template or a command)
 * draws one when it is first loaded and keeps it forever - the same idea as a container's {@code LootTable}.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class TombEpitaphs extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final Logger LOGGER = LogUtils.getLogger();

    private record Entry(TombEpitaph epitaph, int weight) {
    }

    private static volatile Map<ResourceLocation, List<Entry>> pools = Map.of();

    private TombEpitaphs() {
        super(GSON, "tomb_epitaph");
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new TombEpitaphs());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, List<Entry>> loaded = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                List<Entry> entries = new ArrayList<>();
                for (JsonElement e : GsonHelper.getAsJsonArray(GsonHelper.convertToJsonObject(json, "pool"), "entries")) {
                    JsonObject o = GsonHelper.convertToJsonObject(e, "entry");
                    List<String> lines = new ArrayList<>();
                    GsonHelper.getAsJsonArray(o, "lines").forEach(line -> lines.add(line.getAsString()));
                    boolean ancient = "ancient".equals(GsonHelper.getAsString(o, "script", "common"));
                    TombEpitaph epitaph = new TombEpitaph(ancient, lines);
                    if (!epitaph.isEmpty()) {
                        entries.add(new Entry(epitaph, Math.max(1, GsonHelper.getAsInt(o, "weight", 1))));
                    }
                }
                loaded.put(id, List.copyOf(entries));
            } catch (RuntimeException ex) {
                LOGGER.error("Bad tomb epitaph pool {}: {}", id, ex.getMessage());
            }
        });
        pools = Map.copyOf(loaded);
    }

    @Nullable
    public static TombEpitaph pick(ResourceLocation pool, RandomSource random) {
        List<Entry> entries = pools.get(pool);
        if (entries == null || entries.isEmpty()) {
            return null;
        }
        int total = entries.stream().mapToInt(Entry::weight).sum();
        int roll = random.nextInt(total);
        for (Entry entry : entries) {
            roll -= entry.weight();
            if (roll < 0) {
                return entry.epitaph();
            }
        }
        return entries.get(0).epitaph();
    }
}
