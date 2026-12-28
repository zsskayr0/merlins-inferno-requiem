package dev.zsskayr.merlins_inferno.entity.krandal;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye.Part;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class KrandalCoatTest {
    @Test void theFirstOnesAreReadByTheNameTheyWereSavedWith() {
        for (var kind : KrandalVariant.values()) {
            var coat = KrandalCoat.byId(kind.id());
            assertEquals(kind.id(), coat.id());
            assertSame(kind, coat.first());
            assertEquals(kind.id(), coat.cloth());
            assertSame(kind == KrandalVariant.MIRE ? KrandalVariant.MIRE : KrandalVariant.TERRACOTTA, coat.markings);
        }
        for (String id : new String[]{"", "future", "mire.slate", "blight.jet.jet.jet.jet.jet.jet.jet.amber_eyes", "mire.jet.jet.jet.jet.jet.jet.jet.jet"})
            assertEquals("blight", KrandalCoat.byId(id).id(), id);
    }
    @Test void eachIsReadBackAsItWasWritten() {
        var random = RandomSource.create(3);
        int whole = 0, rare = 0, n = 20_000;
        for (int i = 0; i < n; i++) {
            var coat = KrandalWild.roll(random);
            assertTrue(coat.id().length() <= 200, "fits what the editor sends");
            assertEquals(coat, KrandalCoat.read(coat.id()));
            for (Part part : Part.values()) assertTrue(coat.shown(part).covers(coat.carried(part), part));
            if (coat.first() != null) whole++;
            if (coat.shown(Part.HIDE).rare()) rare++;
        }
        assertEquals(.2, whole / (double) n, .015);
        assertTrue(rare < n / 50, "rare ones are rare: " + rare);
    }
    /** What a note alone remembers of one is its hide. */
    @Test void aHidesNameIsAlwaysTheSameOne() {
        for (var dye : KrandalDye.of(Part.HIDE)) {
            var coat = KrandalCoat.read(dye.id());
            assertEquals(dye.id(), coat.cloth());
            assertEquals(coat, KrandalCoat.read(coat.id()));
        }
    }
    @Test void aChangeTouchesNothingElse() {
        var coat = KrandalCoat.of(KrandalVariant.BLIGHT).with(Part.WEBS, KrandalDye.of(Part.WEBS).getFirst()).with(KrandalVariant.MIRE);
        assertEquals("mire.blight.blight.blight.blight.blight.jet.blight.blight", coat.id());
        assertNull(coat.first());
    }

    @Test void theYoungHasOneGeneOfEitherForEachPart() {
        var random = net.minecraft.util.RandomSource.create(22);
        int stray = 0, parts = 0;
        for (int i = 0; i < 1500; i++) {
            KrandalCoat a = KrandalWild.roll(random), b = KrandalWild.roll(random), young = KrandalCoat.young(a, b, random);
            assertEquals(young, KrandalCoat.read(young.id()));
            assertTrue(young.markings == a.markings || young.markings == a.carriedMarkings || young.markings == b.markings || young.markings == b.carriedMarkings);
            for (var part : KrandalDye.Part.values()) {
                var one = young.shown(part);
                var other = young.carried(part);
                boolean ab = (one == a.shown(part) || one == a.carried(part)) && (other == b.shown(part) || other == b.carried(part)),
                        ba = (one == b.shown(part) || one == b.carried(part)) && (other == a.shown(part) || other == a.carried(part));
                parts++;
                if (!ab && !ba) stray++;
            }
        }
        assertTrue(stray > 0 && stray < parts * .025, stray + " of " + parts);
    }
}
