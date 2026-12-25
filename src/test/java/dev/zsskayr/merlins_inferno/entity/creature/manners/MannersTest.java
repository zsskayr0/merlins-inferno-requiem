package dev.zsskayr.merlins_inferno.entity.creature.manners;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MannersTest {
    @Test void eachPersonalityHasItsOwn() {
        for (Personality p : Personality.values()) {
            Manners m = Manners.of(p);
            assertEquals(p.name(), m.name());
            for (double likely : new double[]{m.tends, m.shows, m.leads, m.spins, m.triumph, m.alarm}) {
                double last = 0;
                for (Friendship f : Friendship.values()) {
                    double now = Manners.by(f, likely);
                    assertTrue(now >= last && now <= .9, p + " " + f);
                    last = now;
                }
            }
            double show = 0, spin = 0;
            for (int i = 0; i < 100; i++) {
                show += m.nextShow((i + .5) / 100) / 2000.0;
                spin += m.nextSpin((i + .5) / 100) / 2000.0;
            }
            System.out.printf(Locale.ROOT, "%-10s points something out every %4.0f s, rolls every %s, looks back after a blow %2.0f%%, roars at one %2.0f%%, over one %2.0f%%%n", p, show / Manners.by(Friendship.FRIENDS, m.shows),
                    m.spins == 0 ? "never" : Math.round(spin / m.spins) + " s", m.tends * 100, m.alarm * 100, m.triumph * 100);
            assertTrue(show / m.shows > 40, "it would never be still");
        }
        assertEquals(0, Manners.CAUTIOUS.spins);
        assertTrue(Manners.CAUTIOUS.warnsQuietly());
        assertTrue(Manners.AGGRESSIVE.triumph > Manners.CALM.triumph && Manners.CAUTIOUS.tends > Manners.AGGRESSIVE.tends);
        assertTrue(Manners.CURIOUS.fond(Sight.Kind.PLACE) > Manners.CURIOUS.fond(Sight.Kind.HOME));
    }
    /** From nothing, back to nothing, and never by a jump. */
    @Test void aSignComesAndGoesSoftly() {
        assertTrue(Sign.values().length <= 16); // it is told in four bits
        for (Sign sign : Sign.values()) {
            assertSame(sign, Sign.of(sign.ordinal()));
            assertEquals(Sign.NONE, sign.at(0.0));
            assertEquals(Sign.NONE, sign.at(sign.seconds));
            Sign.Pose was = Sign.NONE;
            double most = 0;
            for (double t = 0; t <= sign.seconds + .02; t += 1 / 60.0) {
                Sign.Pose now = sign.at(t);
                assertTrue(now.toward() >= 0 && now.toward() <= 1 && Math.abs(now.pitch()) < .5 && Math.abs(now.yaw()) < .4 && Math.abs(now.roll()) < .5 && now.jaw() >= 0 && now.jaw() < .8, sign + " " + now);
                assertTrue(Math.abs(now.toward() - was.toward()) < .12 && Math.abs(now.pitch() - was.pitch()) < .12 && Math.abs(now.yaw() - was.yaw()) < .05
                        && Math.abs(now.roll() - was.roll()) < .06 && Math.abs(now.jaw() - was.jaw()) < .09, sign + " jumps at " + t);
                most = Math.max(most, now.toward());
                was = now;
            }
            assertTrue(most > .95, sign + " " + most);
        }
    }
    @Test void itPointsAtWhatIsAhead() {
        Vec3 here = Vec3.ZERO, on = new Vec3(0, 0, -1);
        assertTrue(Sights.ahead(here, on, new Vec3(5, 30, -60)));
        assertTrue(Sights.ahead(here, on, new Vec3(60, 0, -20)));
        assertFalse(Sights.ahead(here, on, new Vec3(10, 0, 60)));
        assertFalse(Sights.ahead(here, on, new Vec3(3, 0, -5)), "at their feet");
    }
}
