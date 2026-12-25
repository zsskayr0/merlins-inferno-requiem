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
}
