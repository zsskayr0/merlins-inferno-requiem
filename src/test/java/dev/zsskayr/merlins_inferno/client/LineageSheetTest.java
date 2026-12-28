package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Blood;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage.Relative;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class LineageSheetTest {
    private static final Optional<Relative> NONE = Optional.empty();
    private static Relative one(String name) { return new Relative("solstice", Component.literal(name), "burnt_black", true, 0, "", false, false); }
    private static LineagePage page(List<Optional<Relative>> parents, int siblings, int young) {
        return new LineagePage(parents, Collections.nCopies(siblings, one("S")), Collections.nCopies(young, one("Y")), Optional.empty());
    }

    @Test void oneNobodyKnowsAnythingOfHasNoTree() {
        var page = page(Collections.nCopies(6, NONE), 0, 0);
        assertFalse(LineageSheet.grows(page));
        assertTrue(LineageSheet.rows(page).isEmpty());
        var young = page(Collections.nCopies(6, NONE), 0, 1);
        assertTrue(LineageSheet.grows(young));
        assertEquals(2, LineageSheet.rows(young).size());
    }
    @Test void onlyTheParentsOfOneThatIsKnownAreAskedAfter() {
        var rows = LineageSheet.rows(page(List.of(Optional.of(one("M")), NONE, NONE, Optional.of(one("G")), NONE, NONE), 0, 0));
        assertEquals(List.of(false, false, true, true, false, false), rows.stream().map(LineageSheet.Row::under).toList());
        assertEquals("G", rows.get(3).of().name().getString());
    }
    @Test void everyLineCanBeScrolledTo() {
        var rows = LineageSheet.rows(page(List.of(Optional.of(one("M")), Optional.of(one("F")), NONE, NONE, NONE, NONE), 24, 24));
        int most = LineageSheet.most(rows, 231);
        assertEquals(rows.size(), most + LineageSheet.room(rows, most, 231));
        assertTrue(LineageSheet.room(rows, 0, 231) < rows.size());
    }
    @Test void theMarksAreWhereTheWordChanges() throws Exception {
        var of = Blood.Word.class.getDeclaredMethod("of", double.class);
        of.setAccessible(true);
        for (int i = 1; i < LineageSheet.EDGES.length - 1; i++) {
            double edge = LineageSheet.EDGES[i];
            assertNotEquals(of.invoke(null, edge - .001), of.invoke(null, edge + .001));
            assertEquals(of.invoke(null, edge + .001), of.invoke(null, LineageSheet.EDGES[i + 1] - .001));
        }
    }
    @Test void theBarEndsAtTheMostThereIs() {
        assertEquals(68, LineageSheet.reach(new Blood.Mark(Genes.Gift.PACE, Blood.Word.SUPERB, 60)));
        assertEquals(-68, LineageSheet.reach(new Blood.Mark(Genes.Gift.HEALTH, Blood.Word.POOR, -150)));
        assertEquals(0, LineageSheet.reach(new Blood.Mark(Genes.Gift.HEALTH, Blood.Word.PLAIN, 0)));
    }
    @Test void itselfStandsInTheMiddleOfItsRow() {
        assertEquals(280, FamilyTree.places(4, 2)[2]);
        int[] three = FamilyTree.places(3, -1);
        assertEquals(280, three[1]);
        assertEquals(0, FamilyTree.kept(three, 500), "a short row stays");
    }
    @Test void aLongRowGoesAsideUntilItsLast() {
        int[] many = FamilyTree.places(24, 0);
        assertEquals(490, many[23] + FamilyTree.kept(many, -1e6F), 1e-3);
        assertEquals(0, FamilyTree.kept(many, 1e6F));
    }
    private static Blood blood(Blood.Reader by, int colours) {
        return new Blood(by, List.of(), List.of(), colours == 0 ? List.of() : List.of(Genes.Flaw.SPARSE), Collections.nCopies(colours, new Coat.Hidden("part", "colour", 0)), List.of());
    }
    private static LineagePage read(Optional<Blood> blood) { return new LineagePage(Collections.nCopies(6, NONE), List.of(), List.of(), blood); }
    @Test void whatIsToldGoesByWhatItWasReadWith() {
        assertEquals(0, LineageSheet.parts(read(Optional.empty())));
        assertEquals(2, LineageSheet.parts(read(Optional.of(blood(Blood.Reader.LENS, 0)))));
        assertEquals(3, LineageSheet.parts(read(Optional.of(blood(Blood.Reader.GLASSES, 0)))));
    }
    @Test void theStretchesOfTheWordsFillTheBarSideBySide() {
        int at = 82 - 68;
        for (var word : Blood.Word.values()) {
            int[] on = LineageSheet.stretch(word);
            assertEquals(at, on[0]);
            assertTrue(on[1] > on[0]);
            at = on[1];
        }
        assertEquals(82 + 68, at);
    }
    @Test void allThatAnAlbinoHidesCanBeScrolledTo() {
        assertTrue(LineageSheet.secrets(blood(Blood.Reader.GLASSES, 0)).isEmpty());
        var all = LineageSheet.secrets(blood(Blood.Reader.GLASSES, 18));
        assertEquals(21, all.size());
        int most = LineageSheet.most(all, 231);
        assertTrue(most > 0);
        assertEquals(all.size(), most + LineageSheet.room(all, most, 231));
    }
}
