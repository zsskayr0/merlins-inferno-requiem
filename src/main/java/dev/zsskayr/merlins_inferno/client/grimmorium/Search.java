package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The search strip's state: what has been typed and what it finds. Only pages found and not sealed are searched. An entry is found by its title or by the name of any
 * item it covers, accents and case ignored; titles that begin with the words typed come first.
 */
public final class Search {
    public static final int MAX = 8;
    private String query = "";
    private List<Entry> found = List.of();
    private int chosen;

    public String query() { return query; }

    public List<Entry> found() { return found; }

    public int chosen() { return chosen; }

    public Entry choice() { return found.isEmpty() ? null : found.get(chosen); }

    public void type(char c) {
        if (query.length() < 32) set(query + c);
    }

    public void erase() {
        if (!query.isEmpty()) set(query.substring(0, query.length() - 1));
    }

    public void move(int by) {
        if (!found.isEmpty()) chosen = Math.floorMod(chosen + by, found.size());
    }

    public void choose(int i) { if (i >= 0 && i < found.size()) chosen = i; }

    private void set(String q) {
        query = q;
        chosen = 0;
        String wanted = fold(q);
        if (wanted.isBlank()) {
            found = List.of();
            return;
        }
        List<Entry> hits = new ArrayList<>();
        for (Entry e : EntryRegistry.shown()) if (Known.findable(e) && matches(e, wanted)) hits.add(e);
        hits.sort(Comparator.<Entry>comparingInt(e -> fold(I18n.get(e.titleKey())).startsWith(wanted) ? 0 : 1)
                .thenComparing(Entry::chapter).thenComparing(e -> I18n.get(e.titleKey())));
        found = List.copyOf(hits.subList(0, Math.min(MAX, hits.size())));
    }

    private static boolean matches(Entry e, String wanted) {
        if (fold(I18n.get(e.titleKey())).contains(wanted)) return true;
        for (ResourceLocation id : e.items()) {
            var item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isPresent() && fold(I18n.get(item.get().getDescriptionId())).contains(wanted)) return true;
        }
        return false;
    }

    /** Lower case, without accents: "Ébano" and "ebano" are the same word to the search. */
    public static String fold(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }
}
