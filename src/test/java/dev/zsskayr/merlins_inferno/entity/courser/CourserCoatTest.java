package dev.zsskayr.merlins_inferno.entity.courser;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.courser.CourserDye.Part;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class CourserCoatTest {
    @Test void aBreedInItsFirstCoatIsWrittenByItsName() {
        for (var kind : CourserKind.values()) {
            var coat = CourserCoat.byId(kind.id());
            assertEquals(kind.id(), coat.id());
            assertSame(kind, coat.first());
            assertSame(kind, coat.breed);
            assertEquals(kind.id(), coat.cloth());
        }
        for (String id : new String[]{"", "future", "winter.slate", "spring.jet.jet.jet.jet.jet", "spring.jet.jet.jet.jet.amber_eyes.jet"}) assertEquals("spring", CourserCoat.byId(id).id(), id);
    }
    @Test void eachIsReadBackAsItWasWritten() {
        var random = RandomSource.create(3);
        int whole = 0, rare = 0, n = 20_000;
        int[] breeds = new int[4];
        for (int i = 0; i < n; i++) {
            var coat = CourserWild.roll(random);
            assertTrue(coat.id().length() <= 200, "fits what the editor sends");
            assertEquals(coat, CourserCoat.read(coat.id()));
            for (Part part : Part.values()) assertTrue(coat.shown(part).covers(coat.carried(part), part));
            breeds[coat.breed.ordinal()]++;
            if (coat.first() != null) whole++;
            if (coat.shown(Part.COAT).rare()) rare++;
        }
        assertEquals(.22, whole / (double) n, .02);
        assertTrue(rare < n / 50, "rare ones are rare: " + rare);
        for (int one : breeds) assertTrue(one > n / 10, "every breed is met: " + one);
    }
    /** What a note alone remembers of one is its coat's colour. */
    @Test void aColoursNameIsAlwaysTheSameOne() {
        for (var dye : CourserDye.of(Part.COAT)) {
            var coat = CourserCoat.read(dye.id());
            assertEquals(dye.id(), coat.cloth());
            assertEquals(coat, CourserCoat.read(coat.id()));
        }
    }
    @Test void aChangeTouchesNothingElse() {
        var dye = CourserDye.of(Part.FEATHERS).getFirst();
        var coat = CourserCoat.of(CourserKind.SPRING).with(Part.FEATHERS, dye).with(CourserKind.WINTER);
        assertEquals("winter.spring.spring." + dye.id() + ".spring.spring", coat.id());
        assertNull(coat.first());
    }
    @Test void theYoungHasOneGeneOfEitherForEachPart() {
        var random = RandomSource.create(22);
        int stray = 0, parts = 0;
        for (int i = 0; i < 1500; i++) {
            CourserCoat a = CourserWild.roll(random), b = CourserWild.roll(random), young = CourserCoat.young(a, b, random);
            assertEquals(young, CourserCoat.read(young.id()));
            assertTrue(young.breed == a.breed || young.breed == a.carriedBreed || young.breed == b.breed || young.breed == b.carriedBreed);
            for (var part : Part.values()) {
                var one = young.shown(part);
                var other = young.carried(part);
                boolean ab = (one == a.shown(part) || one == a.carried(part)) && (other == b.shown(part) || other == b.carried(part)),
                        ba = (one == b.shown(part) || one == b.carried(part)) && (other == a.shown(part) || other == a.carried(part));
                parts++;
                if (!ab && !ba) stray++;
            }
        }
        assertTrue(stray > 0 && stray < parts * .03, stray + " of " + parts);
    }
}
