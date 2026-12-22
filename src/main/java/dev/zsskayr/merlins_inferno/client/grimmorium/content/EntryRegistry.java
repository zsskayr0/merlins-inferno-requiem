package dev.zsskayr.merlins_inferno.client.grimmorium.content;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.slf4j.Logger;

/**
 * Every entry of the guide, read from {@code assets/<namespace>/grimmorium/entries/**} with the other client resources
 * (a resource pack may add or replace entries), and the item index that maps an item to the entry covering it. A file
 * that fails to read is left out and logged once; the rest still load.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class EntryRegistry {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String ROOT = "grimmorium/entries";

    private static Map<ResourceLocation, Entry> entries = Map.of();
    private static Map<Item, Entry> byItem = Map.of();
    private static Trail trail = Trail.NONE;
    private static Cosmology cosmology = Cosmology.NONE;
    private static int generation;

    private EntryRegistry() {}

    public static Entry get(ResourceLocation id) { return entries.get(id); }

    /** Goes up by one with every reload, so pages laid out from the old entries are laid out again. */
    public static int generation() { return generation; }

    /** The Teachings' Trail, from this mod's {@code grimmorium/trail.json}. */
    public static Trail trail() { return trail; }

    /** The Atlas's opening sketch, from this mod's {@code grimmorium/atlas.json}. */
    public static Cosmology cosmology() { return cosmology; }

    /** The entry covering an item, if one does. */
    public static Entry of(Item item) { return byItem.get(item); }

    /** Published entries always; drafts too, but only outside a released game. */
    public static boolean shown(Entry e) {
        return e.status() == Entry.Status.PUBLISHED || e.status() == Entry.Status.DRAFT && !net.neoforged.fml.loading.FMLEnvironment.production;
    }

    /** The entries of a chapter shown in the book, grouped by category in index order, each group in its own order. */
    public static Map<String, List<Entry>> index(Entry.Chapter chapter) {
        Map<String, List<Entry>> groups = new LinkedHashMap<>();
        for (String category : EntryFormat.CATEGORIES) groups.put(category, new ArrayList<>());
        for (Entry e : entries.values())
            if (e.chapter() == chapter && shown(e)) groups.get(e.category()).add(e);
        // The bestiary goes Circle by Circle, each in the order its creatures are usually met.
        Comparator<Entry> order = Comparator.comparingInt((Entry e) -> chapter == Entry.Chapter.BESTIARY ? e.circle() : 0)
                .thenComparingInt(Entry::order).thenComparing(e -> I18n.get(e.titleKey()));
        groups.values().forEach(list -> list.sort(order));
        groups.values().removeIf(List::isEmpty);
        return groups;
    }

    /** Every entry shown in the book, secrets included: what a player may see of them is {@code Known}'s to say. */
    public static List<Entry> shown() {
        return entries.values().stream().filter(EntryRegistry::shown).toList();
    }

    /** Every entry read, whatever its status, for the audit. */
    public static java.util.Collection<Entry> all() { return entries.values(); }

    @SubscribeEvent static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new Loader());
    }

    private record Read(Map<ResourceLocation, Entry> entries, Trail trail, Cosmology cosmology) {}

    private static final class Loader extends SimplePreparableReloadListener<Read> {
        @Override protected Read prepare(ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, Entry> read = new HashMap<>();
            manager.listResources(ROOT, id -> id.getPath().endsWith(".json")).forEach((file, resource) -> {
                String path = file.getPath().substring(ROOT.length() + 1, file.getPath().length() - ".json".length());
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    Entry entry = EntryFormat.read(file.getNamespace(), path, json);
                    read.put(entry.id(), entry);
                } catch (Exception e) {
                    LOG.error("Grimmorium entry {} left out: {}", file, e.getMessage());
                }
            });
            Trail trail = Trail.NONE;
            var file = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium/trail.json");
            var resource = manager.getResource(file);
            if (resource.isPresent()) {
                try (Reader reader = resource.get().openAsReader()) {
                    trail = Trail.read(Merlins_inferno.MODID, JsonParser.parseReader(reader).getAsJsonObject());
                } catch (Exception e) {
                    LOG.error("Grimmorium trail left out: {}", e.getMessage());
                }
            }
            Cosmology cosmology = Cosmology.NONE;
            var sketch = manager.getResource(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium/atlas.json"));
            if (sketch.isPresent()) {
                try (Reader reader = sketch.get().openAsReader()) {
                    cosmology = Cosmology.read(Merlins_inferno.MODID, JsonParser.parseReader(reader).getAsJsonObject());
                } catch (Exception e) {
                    LOG.error("Grimmorium atlas sketch left out: {}", e.getMessage());
                }
            }
            return new Read(read, trail, cosmology);
        }

        @Override protected void apply(Read all, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, Entry> read = all.entries();
            trail = all.trail();
            cosmology = all.cosmology();
            Map<Item, Entry> items = new HashMap<>();
            for (Entry entry : read.values()) {
                if (!shown(entry)) continue;
                for (ResourceLocation id : entry.items()) {
                    var item = BuiltInRegistries.ITEM.getOptional(id);
                    if (item.isEmpty()) {
                        LOG.warn("Grimmorium entry {} covers {}, which is not an item", entry.id(), id);
                        continue;
                    }
                    Entry before = items.putIfAbsent(item.get(), entry);
                    if (before != null && before != entry)
                        LOG.warn("{} is covered by two entries, {} and {}: the first wins", id, before.id(), entry.id());
                }
            }
            entries = Map.copyOf(read);
            byItem = Map.copyOf(items);
            generation++;
            LOG.info("Grimmorium: {} entries", read.size());
        }
    }
}
