package dev.zsskayr.merlins_inferno.entity.krandal;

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

class KrandalNatureTest {
    private static final String KRANDAL = CreatureTraits.KRANDAL;

    @Test void oneSavedBeforeTheScalesKeepsItsWordAndItsTraits() {
        var random = RandomSource.create(7);
        for (Personality p : Personality.values()) for (int i = 0; i < 400; i++) {
            Individuality old = Individuality.load(new Individuality(p, List.of(CreatureTraits.ROBUST)).save(), KRANDAL);
            assertNull(old.temperament());
            Individuality now = KrandalNature.tempered(old, random);
            assertNotNull(now.temperament());
            assertSame(p, now.personality());
            assertSame(TemperWord.of(p), now.shown());
            assertEquals(old.traits(), now.traits());
            assertSame(now, KrandalNature.tempered(now, random), "drawn once");
        }
    }
    @Test void theScalesAreSavedAndLoaded() {
        Individuality one = KrandalNature.tempered(new Individuality(Personality.CURIOUS, List.of(CreatureTraits.TIRELESS)), RandomSource.create(3));
        one = one.with(one.temperament().felt(Scale.COURAGE, 7).felt(Scale.PLAY, -4));
        assertEquals(one, Individuality.load(one.save(), KRANDAL));
        assertEquals(one, KrandalNature.tempered(Individuality.load(one.save(), KRANDAL), RandomSource.create(9)));
    }
    @Test void companyHungerAndAbsenceTellOnIt() {
        Temperament t = Temperament.chosen(50, 50, 50, 50, 50);
        assertEquals(t, KrandalNature.minute(t, false, Double.NaN), "its owner is not in the game");
        assertEquals(t, KrandalNature.minute(t, false, 200));
        assertTrue(KrandalNature.minute(t, false, 10).now(Scale.COMPANIONSHIP) > 50);
        assertTrue(KrandalNature.minute(t, false, 600).now(Scale.COMPANIONSHIP) < 50);
        assertTrue(KrandalNature.minute(t, false, Double.POSITIVE_INFINITY).now(Scale.COMPANIONSHIP) < 50);
        Temperament hungry = KrandalNature.minute(t, true, Double.NaN);
        assertTrue(hungry.now(Scale.AGGRESSION) > 50 && hungry.now(Scale.PLAY) < 50);
    }
}
