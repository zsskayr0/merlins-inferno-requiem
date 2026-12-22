package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.grimmorium.LoreReading;
import dev.zsskayr.merlins_inferno.grimmorium.knowledge.Knowledge;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * The client's copy of what its player knows ({@link Knowledge}, from the server), read against the entries: how far
 * each one is known, whether its Circle is still sealed, whether it may be listed at all.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class Known {
    /** How far an entry is known: not at all, a creature only seen, known, and a creature mastered. */
    public static final int UNKNOWN = 0, SEEN = 1, KNOWN = 2, MASTERED = 3;
    /** Kills of a common creature after which it counts as mastered. Bosses are mastered when beaten. */
    public static final int MASTER_KILLS = 10;

    private static Knowledge now = Knowledge.NONE;
    private static int generation;

    private Known() {}

    public static Knowledge now() { return now; }

    /** Goes up whenever the knowledge changes, so pages drawn from it are laid out again. */
    public static int generation() { return generation; }

    public static int circle() { return now.circle(); }

    /** From the server. */
    public static void receive(Knowledge knowledge, boolean learned) {
        Map<ResourceLocation, Integer> before = levels();
        now = knowledge;
        generation++;
        List<Entry> found = new ArrayList<>();
        for (var e : levels().entrySet()) {
            Entry entry = EntryRegistry.get(e.getKey());
            if (e.getValue() >= KNOWN && before.getOrDefault(e.getKey(), UNKNOWN) < KNOWN && !sealed(entry)) found.add(entry);
        }
        Unread.arrived(knowledge);
        if (learned && !found.isEmpty()) GrimmoriumToast.noted(found);
    }

    private static Map<ResourceLocation, Integer> levels() {
        Map<ResourceLocation, Integer> out = new HashMap<>();
        for (Entry e : EntryRegistry.shown()) out.put(e.id(), level(e));
        return out;
    }

    public static int level(Entry e) {
        if (now.revealed()) return e.discover().kind() == Entry.Discover.Kind.ENTITY ? MASTERED : KNOWN;
        int found = found(e.discover());
        // A Loose Page fills the entry in, as known as one met; a creature already mastered stays so.
        return now.pages().contains(e.id().toString()) ? Math.max(KNOWN, found) : found;
    }

    private static int found(Entry.Discover discover) {
        var ids = discover.ids();
        return switch (discover.kind()) {
            case ALWAYS -> KNOWN;
            case ITEMS -> ids.stream().anyMatch(Known::hasItem) ? KNOWN : UNKNOWN;
            case ENTITY -> ids.stream().mapToInt(Known::creature).max().orElse(UNKNOWN);
            case DIMENSION -> place("dimension", ids);
            case BIOME -> place("biome", ids);
            case STRUCTURE -> place("structure", ids);
            case FRAGMENT -> {
                var player = Minecraft.getInstance().player;
                if (player == null) yield UNKNOWN;
                var read = LoreReading.read(player);
                yield ids.stream().anyMatch(id -> read.contains(id.toString())) ? KNOWN : UNKNOWN;
            }
        };
    }

    /** Whether the reader has met a requirement: a creature counts once beaten, a list once any of it is. */
    public static boolean met(dev.zsskayr.merlins_inferno.client.grimmorium.content.Requirement r) {
        var ids = r.ids();
        return switch (r.kind()) {
            case CIRCLE -> now.circle() >= r.circle();
            case ITEMS -> ids.stream().anyMatch(Known::hasItem);
            case ENTITY -> ids.stream().anyMatch(id -> creature(id) == MASTERED);
            case DIMENSION -> place("dimension", ids) == KNOWN;
            case BIOME -> place("biome", ids) == KNOWN;
            case STRUCTURE -> place("structure", ids) == KNOWN;
        };
    }

    /** How many Torn Notes of the entry have been read. */
    public static int notes(Entry e) { return now.notes().getOrDefault(e.id().toString(), 0); }

    /** Written only from Torn Notes, not yet whole: part of it is lost ({@link TornPage}). */
    public static boolean torn(Entry e) { return notes(e) > 0 && level(e) < KNOWN; }

    /** How far the page is written: a torn page as far as one known, less what its notes lost. */
    public static int pageLevel(Entry e) { return torn(e) ? KNOWN : level(e); }

    /** Known at all, a creature only seen and a torn page included. */
    public static boolean found(Entry e) { return level(e) > UNKNOWN || torn(e); }

    /** Its Circle has not opened for the world yet: it shows as a seal and nothing more. */
    public static boolean sealed(Entry e) { return e.circle() > now.circle(); }

    /** In the index at all: a secret is not, until it is found. */
    public static boolean listed(Entry e) { return !e.secret() || found(e); }

    /** Found by the search: only what is found and not sealed. */
    public static boolean findable(Entry e) { return found(e) && !sealed(e); }

    /** A secret that has been found is a recovered page. */
    public static boolean recovered(Entry e) { return e.secret() && found(e); }

    private static boolean hasItem(ResourceLocation id) {
        if (id.getNamespace().equals(Merlins_inferno.MODID)) return now.items().contains(id.toString());
        // Others' items are not tracked: one in the inventory counts.
        var player = Minecraft.getInstance().player;
        var item = BuiltInRegistries.ITEM.getOptional(id);
        return player != null && item.isPresent() && player.getInventory().contains(new net.minecraft.world.item.ItemStack(item.get()));
    }

    private static int creature(ResourceLocation id) {
        String key = id.toString();
        int kills = now.kills().getOrDefault(key, 0);
        boolean boss = BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                .map(t -> t.is(ModTags.EntityTypes.REWARD_CHEST_BOSSES) || t.is(ModTags.EntityTypes.BOSS_COMPASS_TARGETS)).orElse(false);
        if (now.mastered().contains(key) || kills >= (boss ? 1 : MASTER_KILLS)) return MASTERED;
        if (kills > 0 || now.faced().contains(key)) return KNOWN;
        return now.seen().contains(key) ? SEEN : UNKNOWN;
    }

    private static int place(String kind, List<ResourceLocation> ids) {
        return ids.stream().anyMatch(id -> now.places().contains(kind + ":" + id)) ? KNOWN : UNKNOWN;
    }

    @SubscribeEvent static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        now = Knowledge.NONE;
        generation++;
        Unread.forget();
    }
}
