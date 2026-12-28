package dev.zsskayr.merlins_inferno.entity.courser;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion.Drive;
import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion.Gait;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Its paces, its breath, its trust and its growing, as numbers. */
class CourserRulesTest {
    private static final CourserTuning HE = new CourserTuning(StatSheet.NONE, 1, false, 1, 0), SHE = new CourserTuning(StatSheet.NONE, 1, true, 1, 0);
    private static CourserTuning of(double days, boolean female, double load) { return new CourserTuning(StatSheet.NONE, CourserAge.scale(days), female, 1, load); }

    @Test void heIsFasterAndSheCarriesMoreForLonger() {
        assertTrue(HE.sprint() > SHE.sprint() && HE.run() > SHE.run());
        assertTrue(SHE.capacity() > HE.capacity());
        assertTrue(CourserTuning.HER_ROWS > CourserTuning.ROWS);
        assertTrue(of(40, false, 1).sprint() < of(40, false, 0).sprint());
        assertEquals(of(40, true, 0).sprint(), of(40, true, 1).sprint(), 1e-9);
    }
    @Test void itGetsToEachPaceAndStops() {
        for (CourserTuning own : new CourserTuning[]{HE, SHE, of(1, true, 0), of(5, false, 0), of(11, true, 0)}) {
            double[] tops = {0, own.walk(), own.trot(), own.run(), own.sprint()};
            for (Gait gait : Gait.values()) {
                var body = new CourserLocomotion();
                int ticks = 0;
                while (ticks++ < 200) body.step(Drive.go(gait, 0), own, true, false, 1, false);
                assertEquals(tops[gait.ordinal()], body.pace(), 1e-6, gait + "");
                for (ticks = 0; body.pace() > 0 && ticks < 100; ticks++) body.step(new Drive(Gait.STAND, false, 0, true, 0), own, true, false, 1, false);
                assertTrue(ticks < 20, gait + " took " + ticks + " ticks to stop");
            }
        }
    }
    @Test void aHardTurnCostsItPace() {
        var straight = new CourserLocomotion();
        var bent = new CourserLocomotion();
        for (int i = 0; i < 120; i++) {
            straight.step(Drive.go(Gait.SPRINT, 0), HE, true, false, 1, false);
            bent.step(Drive.go(Gait.SPRINT, 0), HE, true, false, 1, false);
        }
        for (int i = 0; i < 12; i++) bent.step(Drive.go(Gait.SPRINT, 170), HE, true, false, 1, false);
        assertTrue(bent.pace() < straight.pace() * .85, bent.pace() + " of " + straight.pace());
        for (int i = 0; i < 40; i++) bent.step(Drive.go(Gait.SPRINT, 170), HE, true, false, 1, false);
        assertEquals(170, bent.yaw(), .01);
    }
    @Test void aSprintEndsAndItGetsItsBreathBack() {
        var effort = new CourserEffort();
        effort.initialize(HE);
        int runs = 0;
        while (!effort.tired() && runs < 10_000) {
            effort.tick(HE.sprint(), false, false);
            runs++;
        }
        assertTrue(runs > 200 && runs < 600, "it sprints for " + runs / 20.0 + " s");
        assertFalse(effort.spend(10));
        int rests = 0;
        while (effort.tired() && rests < 10_000) {
            effort.tick(0, false, false);
            rests++;
        }
        assertTrue(rests < 300, "winded for " + rests / 20.0 + " s");
        effort.fill(effort.capacity());
        for (int i = 0; i < 2000; i++) effort.tick(HE.trot(), false, false);
        assertEquals(effort.capacity(), effort.reserve(), "a trot never tires it");
        var read = new CourserEffort();
        read.initialize(HE);
        read.load(effort.save());
        assertEquals(effort.reserve(), read.reserve());
    }
    @Test void sheTrustsSooner() {
        UUID who = new UUID(1, 2);
        int[] bites = new int[2];
        for (int sex = 0; sex < 2; sex++) {
            var trust = new CourserTrust();
            long now = 0;
            while (trust.of(who) < CourserTrust.BACK) {
                assertTrue(trust.open(who, now));
                trust.feeds(who, sex == 1, 50, 1, now);
                assertFalse(trust.open(who, now + 1));
                now += CourserTrust.REST;
                bites[sex]++;
            }
            while (trust.of(who) < CourserTrust.FULL) trust.feeds(who, sex == 1, 50, 1, now);
            assertTrue(trust.keeps(who, sex == 1) > .9);
            var read = new CourserTrust();
            read.load(trust.save());
            assertEquals(trust.of(who), read.of(who), 1e-9);
            trust.struck(who);
            assertEquals(0, trust.of(who));
        }
        assertTrue(bites[1] < bites[0] && bites[0] <= 8, bites[1] + " and " + bites[0]);
    }
    @Test void itGrowsAndIsRiddenFromYoungAdultOn() {
        double was = 0;
        for (int day = 0; day <= CourserAge.OLDEST; day++) {
            assertTrue(CourserAge.scale(day) >= was);
            was = CourserAge.scale(day);
            assertNotEquals(CourserAge.small(day), CourserAge.rideable(day));
        }
        assertFalse(CourserAge.rideable(14.9));
        assertTrue(CourserAge.rideable(15));
        assertEquals(1, CourserAge.scale(25), 1e-9);
    }
}
