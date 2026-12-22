package dev.zsskayr.merlins_inferno.grimmorium.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * What a player has come to know that the vanilla statistics do not keep: the mod's items held (taken from a chest
 * counts too), creatures seen, bosses fought and beaten, places stood in, and whether the whole book was opened to them.
 * Kept through death. Ids are written as strings; places carry their kind, as {@code biome:merlins_inferno:blighthollow}.
 * Pages are the book's entries filled in by a Loose Page, by entry id; notes, how many Torn Notes of each entry were read.
 */
public record KnowledgeData(Set<String> items, Set<String> seen, Set<String> faced, Set<String> mastered, Set<String> places,
                            Set<String> pages, Map<String, Integer> notes, boolean revealed) {
    public static final KnowledgeData EMPTY = new KnowledgeData(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Map.of(), false);

    private static final Codec<Set<String>> SET = Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf);
    public static final Codec<KnowledgeData> CODEC = RecordCodecBuilder.create(i -> i.group(
            SET.optionalFieldOf("items", Set.of()).forGetter(KnowledgeData::items),
            SET.optionalFieldOf("seen", Set.of()).forGetter(KnowledgeData::seen),
            SET.optionalFieldOf("faced", Set.of()).forGetter(KnowledgeData::faced),
            SET.optionalFieldOf("mastered", Set.of()).forGetter(KnowledgeData::mastered),
            SET.optionalFieldOf("places", Set.of()).forGetter(KnowledgeData::places),
            SET.optionalFieldOf("pages", Set.of()).forGetter(KnowledgeData::pages),
            Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(Map::copyOf, m -> m).optionalFieldOf("notes", Map.of()).forGetter(KnowledgeData::notes),
            Codec.BOOL.optionalFieldOf("revealed", false).forGetter(KnowledgeData::revealed)
    ).apply(i, KnowledgeData::new));

    public static final AttachmentType<KnowledgeData> TYPE = AttachmentType.builder(() -> EMPTY)
            .serialize(CODEC)
            .copyOnDeath()
            .build();

    /** The lists a discovery can go into. */
    public enum Kind { ITEMS, SEEN, FACED, MASTERED, PLACES, PAGES }

    public static KnowledgeData of(Player player) { return player.getData(TYPE); }

    /** Adds an id to one of the lists; true when it was not there before. */
    public static boolean add(Player player, Kind list, String id) {
        KnowledgeData d = of(player);
        Set<String> into = switch (list) {
            case ITEMS -> d.items;
            case SEEN -> d.seen;
            case FACED -> d.faced;
            case MASTERED -> d.mastered;
            case PLACES -> d.places;
            case PAGES -> d.pages;
        };
        if (into.contains(id)) return false;
        Set<String> grown = new HashSet<>(into);
        grown.add(id);
        Set<String> g = Set.copyOf(grown);
        player.setData(TYPE, new KnowledgeData(list == Kind.ITEMS ? g : d.items, list == Kind.SEEN ? g : d.seen,
                list == Kind.FACED ? g : d.faced, list == Kind.MASTERED ? g : d.mastered, list == Kind.PLACES ? g : d.places,
                list == Kind.PAGES ? g : d.pages, d.notes, d.revealed));
        return true;
    }

    public static void reveal(Player player, boolean revealed) {
        KnowledgeData d = of(player);
        player.setData(TYPE, new KnowledgeData(d.items, d.seen, d.faced, d.mastered, d.places, d.pages, d.notes, revealed));
    }

    /** One more Torn Note of an entry read, up to {@code most}; the count it reached, or 0 when it was already there. */
    public static int note(Player player, String entry, int most) {
        KnowledgeData d = of(player);
        int had = d.notes.getOrDefault(entry, 0);
        if (had >= most) return 0;
        Map<String, Integer> grown = new java.util.HashMap<>(d.notes);
        grown.put(entry, had + 1);
        player.setData(TYPE, new KnowledgeData(d.items, d.seen, d.faced, d.mastered, d.places, d.pages, Map.copyOf(grown), d.revealed));
        return had + 1;
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID)
    static final class Registration {
        @SubscribeEvent static void register(RegisterEvent event) {
            event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
                    ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium_knowledge"), () -> TYPE);
        }
    }
}
