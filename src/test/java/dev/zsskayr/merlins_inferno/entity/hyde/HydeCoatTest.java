package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype.Part;
import java.util.stream.Stream;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class HydeCoatTest {
    private static final int[] ODDS = Stream.of(HydePhenotype.values()).mapToInt(c -> c.odds).toArray();

    @Test void theThreeFirstOnesAreAsTheyWereSaved() {
        for (String id : new String[]{"basalt", "quartz", "carmite"}) {
            var coat = HydeCoat.byId(id);
            assertTrue(coat.first(), id);
            assertEquals(id, coat.id());
            assertEquals(0, coat.shade);
        }
        assertSame(HydePhenotype.QUARTZ, HydeCoat.byId("ashen").coat);
        assertSame(HydePhenotype.CARMITE, HydeCoat.byId("FAWN").coat);
    }
    @Test void whatIsNoCoatIsBasalt() {
        for (String id : new String[]{"", "future:coat", "basalt.0.0.0", "umber-dun", "umber.3.0.0.0", "umber.0.0.0.x", "umber-dun-ash.0.0.0.0", "umber.000.0.0.0"})
            assertEquals("basalt", HydeCoat.byId(id).id(), id);
    }
    @Test void eachIsReadBackAsItWasWritten() {
        var random = RandomSource.create(7);
        int first = 0, n = 20_000;
        for (int i = 0; i < n; i++) {
            var coat = HydeCoat.wild(ODDS, random);
            assertEquals(coat, HydeCoat.read(coat.id()));
            assertEquals(coat.look(), HydeCoat.read(coat.id()).look());
            assertTrue(coat.coat.compareTo(coat.carried) <= 0 && Math.abs(coat.shade) <= 100);
            for (Part part : Part.values()) assertTrue(coat.shown(part) <= coat.carried(part));
            if (coat.first()) first++;
        }
        assertEquals(.151, first / (double) n, .015, "about as many of the first three as in the preview");
    }
    @Test void theYoungHaveAGeneOfEach() {
        var random = RandomSource.create(9);
        for (int i = 0; i < 5000; i++) {
            HydeCoat a = HydeCoat.wild(ODDS, random), b = HydeCoat.wild(ODDS, random), c = HydeCoat.young(a, b, random);
            assertTrue(from(c.coat, a.coat, a.carried) && from(c.carried, b.coat, b.carried) || from(c.carried, a.coat, a.carried) && from(c.coat, b.coat, b.carried));
            for (Part part : Part.values())
                assertTrue(from(c.shown(part), a.shown(part), a.carried(part)) && from(c.carried(part), b.shown(part), b.carried(part))
                        || from(c.carried(part), a.shown(part), a.carried(part)) && from(c.shown(part), b.shown(part), b.carried(part)));
            assertTrue(Math.abs(c.shade - (a.shade + b.shade) / 2.0) <= 31);
        }
        for (int i = 0; i < 50; i++) assertEquals("quartz", HydeCoat.young(HydeCoat.byId("quartz"), HydeCoat.byId("quartz"), random).id());
    }
    private static boolean from(Object gene, Object a, Object b) { return gene.equals(a) || gene.equals(b); }

    @Test void aChangeTouchesNothingElse() {
        var coat = HydeCoat.byId("umber-dun.01.2.1.-35");
        assertEquals("umber-dun.01.2.1.-35", coat.id());
        assertEquals("umber-dun.01.0.1.-35", coat.with(Part.MUZZLE, 0).id());
        assertEquals("slate.01.2.1.-35", coat.with(HydePhenotype.SLATE).id());
        assertEquals("umber-dun.01.2.1.0", coat.with(0).id());
    }
}
