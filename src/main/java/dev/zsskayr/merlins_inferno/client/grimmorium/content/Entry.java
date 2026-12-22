package dev.zsskayr.merlins_inferno.client.grimmorium.content;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * One page of the guide as written in {@code assets/<namespace>/grimmorium/entries/<chapter>/<name>.json}: where it sits
 * (chapter, category, Circle, road), what it covers (its items) and what it says (its blocks). The words themselves are
 * lang keys, {@code grimmorium.entry.<name>} for the title and {@code grimmorium.entry.<name>.<part>} for the rest.
 *
 * @param id       {@code <namespace>:<chapter>/<name>}
 * @param name     the file's name, which the lang keys are made from
 * @param chapter  the chapter it belongs to
 * @param category its group in the chapter's index ({@link EntryFormat#CATEGORIES})
 * @param status   who sees it
 * @param secret   kept out of the index, the search and the counts until found; then a recovered page
 * @param circle   1 to 3, or 0 for none
 * @param route    {@code infernal}, {@code mundane}, {@code angelical}, or empty for none
 * @param icon     the item it is drawn with in the index and the heading
 * @param items    the items it covers: the G key and the item index open it from any of them
 * @param discover what makes it known to a player
 * @param order    its place among the entries of its category, lowest first, then by title
 * @param blocks   what is written on it, in order
 */
public record Entry(ResourceLocation id, String name, Chapter chapter, String category, Status status, boolean secret,
                    int circle, String route, ResourceLocation icon, List<ResourceLocation> items, Discover discover,
                    int order, List<EntryBlock> blocks) {

    /**
     * What makes an entry known: {@code always}; {@code items}, any of them obtained; {@code entity}, the creature seen
     * (and then fought, then mastered); {@code dimension}, {@code biome} or {@code structure}, stood in; {@code fragment}, read.
     */
    public record Discover(Kind kind, List<ResourceLocation> ids) {
        public enum Kind { ALWAYS, ITEMS, ENTITY, DIMENSION, BIOME, STRUCTURE, FRAGMENT }

        public static final Discover ALWAYS = new Discover(Kind.ALWAYS, List.of());
    }

    public enum Status { PUBLISHED, HIDDEN, DRAFT }

    /** The guide's chapters, in bookmark order. Self and Fragments are written from the game, never from entries. */
    public enum Chapter {
        SELF, TEACHINGS, CODEX, BESTIARY, ATLAS, FRAGMENTS;

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Chapter of(String id) {
            for (Chapter c : values()) if (c.id().equals(id)) return c;
            return null;
        }

        /** Whether entries may be written for it. */
        public boolean written() { return this != SELF && this != FRAGMENTS; }
    }

    public String titleKey() { return "grimmorium.entry." + name; }

    public String key(String part) { return titleKey() + "." + part; }

    /** Shown in the book: drafts are for the author's eyes only (see {@code EntryRegistry#shown}), hidden ones wait for their content. */
    public boolean shown() { return status == Status.PUBLISHED; }
}
