package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.TemperWord;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class HydeTemperTest {
    private static Individuality saved(Personality its) { return new Individuality(its, List.of()); }

    @Test void oneSavedBeforeTheScalesKeepsItsWord() {
        for (Personality its : Personality.values()) for (int seed = 0; seed < 200; seed++) {
            var old = saved(its);
            assertNull(old.temperament());
            var next = HydeTemper.tempered(old, RandomSource.create(seed));
            assertNotNull(next.temperament());
            assertEquals(its, next.personality());
            assertEquals(TemperWord.of(its), next.shown(), its + " of seed " + seed);
        }
    }
    @Test void oneThatHasScalesIsLeftAsItIsAndComesBackFromASaveTheSame() {
        var one = HydeTemper.tempered(saved(Personality.CURIOUS), RandomSource.create(4));
        one = one.with(one.temperament().felt(Scale.COURAGE, 9));
        assertSame(one, HydeTemper.tempered(one, RandomSource.create(5)));
        var loaded = Individuality.load(one.save(), CreatureTraits.HYDE);
        assertEquals(one.temperament(), loaded.temperament());
        assertEquals(one.personality(), HydeTemper.tempered(loaded, RandomSource.create(6)).personality());
    }
    @Test void itsNumbersAreMixedFromThoseOfThePersonalities() {
        double least = Double.MAX_VALUE, most = 0;
        for (Personality p : Personality.values()) {
            least = Math.min(least, p.pursuit);
            most = Math.max(most, p.pursuit);
            assertEquals(p.pursuit, saved(p).mix(q -> q.pursuit), 1e-9, "with no scales it is its personality's");
        }
        for (Personality p : Personality.values()) for (int seed = 0; seed < 50; seed++) {
            double its = HydeTemper.tempered(saved(p), RandomSource.create(seed)).mix(q -> q.pursuit);
            assertTrue(its >= least - 1e-9 && its <= most + 1e-9);
        }
    }
    @Test void itsNerveIsMixedAsWell() {
        var plain = HydeTactics.nerve(saved(Personality.BOLD));
        assertEquals(HydeTactics.nerve(Personality.BOLD).keeps(), plain.keeps(), 1e-9);
        assertEquals(HydeTactics.nerve(Personality.BOLD).rest(), plain.rest(), 1e-9);
        var one = HydeTemper.tempered(saved(Personality.AGGRESSIVE), RandomSource.create(1));
        var tame = one.with(one.temperament().felt(Scale.AGGRESSION, -30).felt(Scale.COURAGE, -30));
        assertTrue(HydeTactics.nerve(tame).keeps() > HydeTactics.nerve(one).keeps(), "it keeps back more breath once its life has cowed it");
    }
    /** Wild life with its owner changes it, only so far, and a quiet one brings half of that back in three hours. */
    @Test void whatItLivesMovesItSoFarAndNoFurther() {
        var born = HydeTemper.tempered(saved(Personality.CALM), RandomSource.create(2)).temperament();
        var t = born;
        for (int kill = 0; kill < 500; kill++) t = t.felt(Scale.AGGRESSION, .4);
        assertEquals(born.now(Scale.AGGRESSION) + Temperament.LIMIT, t.now(Scale.AGGRESSION), .1);
        for (int minute = 0; minute < Temperament.HALF_LIFE_MINUTES; minute++) t = t.settled(1);
        assertEquals(born.now(Scale.AGGRESSION) + Temperament.LIMIT / 2, t.now(Scale.AGGRESSION), .5);
    }
}
