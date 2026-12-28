package dev.zsskayr.merlins_inferno.entity.creature;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PluckingTest {
    private static final int MINUTE = 1200;
    private static final Temperament MILD = Temperament.chosen(0, 50, 50, 50, 50), FIERCE = Temperament.chosen(100, 50, 50, 50, 50);

    @Test void oneNowAndThenIsLetPass() {
        var mild = new Plucking();
        for (int i = 0; i < 10; i++) assertEquals(0, mild.take(MILD, i * 20L * MINUTE));
        var fierce = new Plucking();
        fierce.take(FIERCE, 0);
        assertEquals(1, fierce.take(FIERCE, 20 * MINUTE), 1e-9, "half healed, half the cost");
    }
    @Test void oneAfterAnotherCostsMoreEachTimeAndThenItIsEnough() {
        var one = new Plucking();
        assertEquals(0, one.take(MILD, 0));
        assertEquals(2, one.take(MILD, 0));
        assertTrue(one.lets(MILD, 0));
        assertEquals(4, one.take(MILD, 0));
        assertFalse(one.lets(MILD, 0));
        assertFalse(one.lets(MILD, 19 * MINUTE));
        assertTrue(one.lets(MILD, 20 * MINUTE));
    }
    /** Taking all it lets costs more than the best care gives back. */
    @Test void whoeverLivesOffItLosesIt() {
        var bond = new CreatureBond();
        bond.begin(new UUID(1, 2));
        bond.add(70);
        var one = new Plucking();
        for (long now = 0; now < 10 * CreatureBond.DAY; now += MINUTE) {
            for (var what : CreatureBond.Experience.values()) bond.live(what, 1, null, now);
            if (one.lets(MILD, now)) bond.harm(one.take(MILD, now), now);
        }
        assertTrue(bond.points() < 60, "it is at " + bond.points());
    }
    @Test void isKeptWithIt() {
        var one = new Plucking();
        one.take(MILD, 500);
        one.take(MILD, 500);
        var tag = new CompoundTag();
        one.save(tag);
        var again = new Plucking();
        again.load(tag);
        assertEquals(2, again.sore(MILD, 500));
        again.forget();
        assertEquals(0, again.sore(MILD, 0));
    }
    @Test void aClockThatWentBackDoesNotHoldItForever() {
        var one = new Plucking();
        one.take(MILD, 900_000);
        assertEquals(1, one.sore(MILD, 0));
        assertEquals(2, one.take(MILD, 0));
        assertEquals(0, one.sore(MILD, 41 * MINUTE));
    }
}
