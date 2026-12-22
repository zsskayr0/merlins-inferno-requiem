package dev.zsskayr.merlins_inferno.client.grimmorium;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryBlock;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryFormat;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Paginator;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.TextWrap;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class GrimmoriumLayoutTest {
    private static final java.util.function.ToIntFunction<String> CHARS = String::length;

    // ---- wrapping

    @Test void wrapsByWords() {
        assertEquals(List.of("one two", "three"), TextWrap.wrap("one two three", i -> 7, CHARS));
    }

    @Test void narrowFirstLinesBesideTheCapital() {
        assertEquals(List.of("aa", "bb", "cc dd"), TextWrap.wrap("aa bb cc dd", i -> i < 2 ? 3 : 10, CHARS));
    }

    @Test void longWordStandsAlone() {
        assertEquals(List.of("a", "enormous", "b"), TextWrap.wrap("a enormous b", i -> 4, CHARS));
    }

    @Test void lineBreaksAreKept() {
        assertEquals(List.of("a", "b"), TextWrap.wrap("a\nb", i -> 50, CHARS));
    }

    // ---- links in text

    @Test void linksAreReadFromTheText() {
        var words = dev.zsskayr.merlins_inferno.client.grimmorium.layout.LinkedText.parse("Dropped by [the Flesh Golem](bestiary:flesh_golem), rarely.");
        assertEquals(List.of("Dropped", "by", "the", "Flesh", "Golem", ",", "rarely."), words.stream().map(w -> w.text()).toList());
        assertEquals("bestiary:flesh_golem", words.get(3).link());
        assertNull(words.get(5).link());
        assertEquals("Dropped by the Flesh Golem, rarely.",
                dev.zsskayr.merlins_inferno.client.grimmorium.layout.LinkedText.plainText("Dropped by [the Flesh Golem](bestiary:flesh_golem), rarely."));
    }

    @Test void punctuationStaysWithItsLink() {
        var words = dev.zsskayr.merlins_inferno.client.grimmorium.layout.LinkedText.parse("aa [bb](x:y), cc");
        var lines = dev.zsskayr.merlins_inferno.client.grimmorium.layout.LinkedText.lines(words, i -> 4, CHARS);
        assertEquals(List.of(List.of("aa"), List.of("bb", ","), List.of("cc")),
                lines.stream().map(l -> l.stream().map(w -> w.text()).toList()).toList());
    }

    // ---- pages

    private static List<int[]> pages(int height, Paginator.Size... sizes) { return Paginator.paginate(List.of(sizes), height); }

    private static Paginator.Size s(int h) { return new Paginator.Size(h, false); }

    @Test void fillsThenTurns() {
        List<int[]> p = pages(30, s(10), s(10), s(10), s(10));
        assertEquals(2, p.size());
        assertArrayEquals(new int[] {0, 3}, p.get(0));
        assertArrayEquals(new int[] {3, 4}, p.get(1));
    }

    @Test void headingGoesOverWithWhatFollows() {
        List<int[]> p = pages(30, s(15), new Paginator.Size(5, true), s(15));
        assertArrayEquals(new int[] {0, 1}, p.get(0));
        assertArrayEquals(new int[] {1, 3}, p.get(1));
    }

    @Test void tallPieceGetsItsOwnPage() {
        List<int[]> p = pages(30, s(5), s(100), s(5));
        assertEquals(3, p.size());
        assertArrayEquals(new int[] {1, 2}, p.get(1));
    }

    @Test void nothingIsOneBarePage() {
        List<int[]> p = pages(30);
        assertEquals(1, p.size());
        assertArrayEquals(new int[] {0, 0}, p.get(0));
    }

    // ---- history

    @Test void historyGoesBackAndForward() {
        var h = new Location.History();
        Location a = Location.of(Entry.Chapter.CODEX), b = a.page(1), c = Location.of(Entry.Chapter.BESTIARY);
        h.left(a);
        h.left(b);
        assertEquals(b, h.back(c));
        assertEquals(a, h.back(b));
        assertNull(h.back(a));
        assertEquals(b, h.forward(a));
        h.left(b);
        assertNull(h.forward(c));
    }

    @Test void historyIsBounded() {
        var h = new Location.History();
        for (int i = 0; i < 50; i++) h.left(Location.of(Entry.Chapter.CODEX).page(i));
        int steps = 0;
        Location here = Location.of(Entry.Chapter.SELF);
        for (Location l; (l = h.back(here)) != null; here = l) steps++;
        assertEquals(Location.History.LIMIT, steps);
    }

    // ---- search

    @Test void searchIgnoresAccentsAndCase() {
        assertEquals("ebano", Search.fold(" Ébano "));
    }

    // ---- the format

    @Test void readsAnEntry() {
        Entry e = EntryFormat.read("merlins_inferno", "codex/ebony", JsonParser.parseString("""
                {"category": "core_materials", "circle": 2, "route": "infernal", "icon": "merlins_inferno:ebony_bar",
                 "items": ["merlins_inferno:ebony_scrap"],
                 "blocks": [{"type": "prose"}, {"type": "rubric", "title": "t", "key": "k"}, {"type": "related", "entries": ["codex:eldren"]}]}
                """).getAsJsonObject());
        assertEquals(Entry.Chapter.CODEX, e.chapter());
        assertEquals("grimmorium.entry.ebony", e.titleKey());
        assertEquals(ResourceLocation.parse("merlins_inferno:ebony_bar"), e.items().getFirst());
        assertEquals(new EntryBlock.Prose("prose"), e.blocks().getFirst());
        assertEquals(List.of(ResourceLocation.parse("merlins_inferno:codex/eldren")), ((EntryBlock.Related) e.blocks().get(2)).entries());
    }

    @Test void rejectsWhatIsWrong() {
        assertThrows(IllegalArgumentException.class, () -> EntryFormat.read("merlins_inferno", "codex/x",
                JsonParser.parseString("{\"category\": \"bosses\", \"icon\": \"minecraft:stone\"}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> EntryFormat.read("merlins_inferno", "codex/x",
                JsonParser.parseString("{\"category\": \"materials\", \"icon\": \"minecraft:stone\", \"blocks\": [{\"type\": \"poem\"}]}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> EntryFormat.read("merlins_inferno", "nowhere/x",
                JsonParser.parseString("{\"category\": \"materials\", \"icon\": \"minecraft:stone\"}").getAsJsonObject()));
    }
}
