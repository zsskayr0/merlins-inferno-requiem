package dev.zsskayr.merlins_inferno.entity.creature.ties;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes;
import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Blood.Reader;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Blood.Word;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernWild;
import java.util.ArrayList;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class LineageTest {
    private static final UUID OWNER = new UUID(9, 9);
    private static UUID id(int i) { return new UUID(1, i); }
    private static Lineage.Entry one(int i, UUID owner, UUID mother, UUID father, long died) { return new Lineage.Entry(id(i), "N" + i, "solstice", i % 2 == 0, owner, mother, father, died); }

    @Test void theTreeIsReadUpwards() {
        var all = new Lineage();
        all.puts(one(1, OWNER, id(2), id(3), -1));
        all.puts(one(2, OWNER, id(4), id(5), 12));
        all.puts(one(3, null, null, id(7), -1));
        assertArrayEquals(new UUID[]{id(2), id(3), id(4), id(5), null, id(7)}, LineagePage.above(all, id(2), id(3)));
        assertArrayEquals(new UUID[6], LineagePage.above(all, null, null));
    }
    @Test void brothersAndSistersAreKnownByTheirParents() {
        var all = new Lineage();
        all.puts(one(1, OWNER, id(8), id(9), -1));
        all.puts(one(2, OWNER, id(8), id(9), -1));
        all.puts(one(3, OWNER, id(8), id(7), -1));
        all.puts(one(4, OWNER, null, null, -1));
        all.puts(one(5, OWNER, null, null, -1));
        assertEquals(List.of(id(2), id(3)), all.siblings(all.of(id(1))).stream().map(Lineage.Entry::id).toList());
        assertFalse(LineagePage.half(all.of(id(1)), all.of(id(2))));
        assertTrue(LineagePage.half(all.of(id(1)), all.of(id(3))));
        assertTrue(all.siblings(all.of(id(4))).isEmpty(), "two of whom nothing is known are no kin");
        assertEquals(3, all.children(id(8)).size());
    }
    @Test void theDeadStayInItForAsLongAsSomebodyComesFromThem() {
        var all = new Lineage();
        all.puts(one(0, OWNER, id(1), null, -1));
        all.puts(one(1, OWNER, null, null, -1));
        all.died(id(1), 3);
        for (int i = 2; i < Lineage.MOST + 40; i++) {
            all.puts(one(i, OWNER, null, null, -1));
            all.died(id(i), 100 + i);
        }
        assertEquals(Lineage.MOST, all.size());
        assertNotNull(all.of(id(1)));
        assertNull(all.of(id(2)), "the longest dead goes first");
        var read = Lineage.load(all.save(new CompoundTag(), null), null);
        assertEquals(all.of(id(1)), read.of(id(1)));
        assertEquals(3, read.of(id(1)).died());
    }
    @Test void bloodIsReadAsItIs() {
        String plain = "00000000".repeat(4) + "00" + "0+" + "++";
        var plainly = WyvernCoat.byId("solstice.charcoal.ash.wine.bone.jet.ember_eyes");
        Blood blood = Blood.of(Reader.GLASSES, Genes.decode(plain), plainly);
        assertTrue(blood.marks().stream().allMatch(mark -> mark.word() == Word.PLAIN && mark.tenths() == 0 && mark.percent().equals("0.0%")));
        assertEquals(List.of(Genes.Flaw.SPARSE), blood.flaws());
        assertEquals(List.of(Genes.Flaw.BREATHLESS), blood.hidden());
        assertTrue(blood.colours().isEmpty() && blood.pigments().isEmpty());
        Blood best = Blood.of(Reader.GLASSES, Genes.decode("++++++++" + "+++00000" + "--------" + "++++0000" + "000000"), plainly);
        assertEquals(List.of(Word.SUPERB, Word.GOOD, Word.POOR, Word.STRONG), best.marks().stream().map(Blood.Mark::word).toList());
        assertEquals(List.of("+15.0%", "+5.6%", "-15.0%", "+3.0%"), best.marks().stream().map(Blood.Mark::percent).toList());
        var bytes = Unpooled.buffer();
        Blood.CODEC.encode(bytes, best);
        assertEquals(best, Blood.CODEC.decode(bytes));
    }
    private static List<String> told(Coat coat) { return coat.hides().stream().map(one -> one.part().substring("part.merlins_inferno.".length()) + "=" + one.colour().substring(one.colour().lastIndexOf('.') + 1)).toList(); }
    @Test void coloursThatDoNotShowAreRead() {
        assertEquals(List.of("wyvern.body=umber", "wyvern.membrane=plum"), told(WyvernCoat.byId("solstice.charcoal-umber.ash.wine-plum.bone.jet.ember_eyes")));
        assertEquals(List.of("hyde.coat=dun", "hyde.belly=chestnut"), told(HydeCoat.byId("umber-dun.01.2.1.-35")));
        assertEquals("krandal.markings=terracotta", told(KrandalCoat.byId("mire-terracotta" + KrandalCoat.byId("slate").id().substring(KrandalCoat.byId("slate").id().indexOf('.')))).getLast());
        // one that is all white shows none of its colours, and may hand on all of them
        assertEquals(List.of("wyvern.body=charcoal", "wyvern.body=umber", "wyvern.belly=ash", "wyvern.membrane=wine", "wyvern.horn=bone", "wyvern.marks=jet", "wyvern.eyes=ember_eyes"),
                told(WyvernCoat.byId("solstice.charcoal-umber.ash.wine.bone.jet.ember_eyes+aa")));
    }
    @Test void whiteAndBlackAreReadWhereTheyHide() {
        assertEquals(List.of(), Melanin.NONE.hides());
        assertEquals(List.of(), Melanin.ALBINO.hides());
        assertEquals(List.of(), Melanin.MELANISTIC.hides());
        assertEquals(List.of(Pigment.ALBINO, Pigment.MELANISTIC), new Melanin(1, 1).hides());
        assertEquals(List.of(Pigment.MELANISTIC), new Melanin(2, 2).hides());
        assertEquals(List.of(Pigment.ALBINO), new Melanin(1, 2).hides());
    }
    /** The lens tells nothing of what is hidden, not even to a client that looks for it. */
    @Test void theLensTellsLessThanTheGlasses() {
        var coat = WyvernCoat.byId("solstice.charcoal-umber.ash.wine.bone.jet.ember_eyes+am");
        var genes = Genes.decode("++++++++" + "+++00000" + "--------" + "++++0000" + "0+" + "++" + "00");
        Blood lens = Blood.of(Reader.LENS, genes, coat), glasses = Blood.of(Reader.GLASSES, genes, coat);
        assertEquals(glasses.marks().stream().map(Blood.Mark::word).toList(), lens.marks().stream().map(Blood.Mark::word).toList());
        assertTrue(lens.marks().stream().allMatch(mark -> mark.tenths() == 0));
        assertEquals(List.of(Genes.Flaw.BREATHLESS), lens.flaws());
        assertTrue(lens.hidden().isEmpty() && lens.colours().isEmpty() && lens.pigments().isEmpty());
        assertEquals(List.of(Genes.Flaw.FRAIL), glasses.hidden());
        assertEquals(1, glasses.colours().size());
        assertEquals(2, glasses.pigments().size());
        for (Blood one : List.of(lens, glasses)) {
            var bytes = Unpooled.buffer();
            Blood.CODEC.encode(bytes, one);
            assertEquals(one, Blood.CODEC.decode(bytes));
        }
    }
    /** A lens tells the one who used it, for good, and nobody else. */
    @Test void whoReadItIsKept() {
        UUID one = UUID.randomUUID(), other = UUID.randomUUID();
        assertTrue(Life.load(new Life().save()).readers.isEmpty());
        Life life = new Life();
        life.readers.add(one);
        assertEquals(java.util.Set.of(one), Life.load(life.save()).readers);
        life.readers.add(other);
        assertEquals(java.util.Set.of(one, other), Life.load(life.save()).readers);
    }
    /** Whatever is born in the wild or of two of them, each part and each colour has a name in both languages. */
    @Test void everythingItCanHideHasAName() throws Exception {
        var random = net.minecraft.util.RandomSource.create(5);
        List<Coat> all = new ArrayList<>();
        int[] even = new int[dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype.values().length];
        java.util.Arrays.fill(even, 1);
        for (int i = 0; i < 1500; i++) {
            Melanin white = i % 3 == 0 ? Melanin.ALBINO : Melanin.NONE;
            for (WyvernSpecies kind : WyvernSpecies.values()) all.add(WyvernWild.roll(kind, random).with(white));
            all.add(HydeCoat.wild(even, random).with(white));
            all.add(KrandalCoat.young(dev.zsskayr.merlins_inferno.entity.krandal.KrandalWild.roll(random), dev.zsskayr.merlins_inferno.entity.krandal.KrandalWild.roll(random), random).with(white));
        }
        for (String language : List.of("en_us", "pt_br")) try (var in = new java.io.InputStreamReader(LineageTest.class.getResourceAsStream("/assets/merlins_inferno/lang/" + language + ".json"), java.nio.charset.StandardCharsets.UTF_8)) {
            var words = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
            for (Coat coat : all) for (var one : coat.hides()) {
                assertTrue(words.has(one.part()), language + " " + one.part());
                assertTrue(words.has(one.colour()), language + " " + one.colour());
            }
        }
    }
}
