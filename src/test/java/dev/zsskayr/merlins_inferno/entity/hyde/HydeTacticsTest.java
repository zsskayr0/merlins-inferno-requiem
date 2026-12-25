package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Intent;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Motion;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTactics;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class HydeTacticsTest {
    private static final HydeTactics.Room OPEN = (ahead, height) -> true;
    private static final double MOST = HydeTactics.PACE * HydeLocomotion.CHARGE_BOOST;

    /** Land whose height goes by how far ahead it is; NaN where there is none. */
    private static HydeFooting.Ground land(DoubleUnaryOperator height) {
        return (aside, ahead, around, span) -> {
            double y = height.applyAsDouble(ahead);
            return Double.isNaN(y) || Math.abs(y - around) > span ? around - span : y;
        };
    }
    private static double clear(DoubleUnaryOperator height) { return HydeTactics.clear(20, .6, 0, land(height), OPEN); }

    private static boolean worth(double health, double armor, double damage, double wide, double tall, int about) {
        return HydeTactics.worth(WyvernTactics.mighty(WyvernTactics.might(health, armor, damage, wide, tall, 18)), about);
    }

    @Test void itBitesTheWeakAndChargesTheStrongAndTheMany() {
        assertFalse(worth(20, 2, 3, .6, 1.95, 1), "zombie");
        assertFalse(worth(16, 0, 2, 1.4, .9, 2), "two spiders");
        assertTrue(worth(20, 2, 3, .6, 1.95, 3), "three zombies");
        assertTrue(worth(100, 0, 15, 1.4, 2.7, 1), "iron golem");
        assertTrue(worth(100, 0, 12, 1.95, 2.2, 1), "ravager");
        assertTrue(worth(500, 0, 30, .9, 2.9, 1), "warden");
    }

    @Test void itChargesOverLevelAndSteppedGroundOnly() {
        assertEquals(20, clear(z -> 0), "level");
        assertEquals(20, clear(z -> Math.floor(z / 2)), "steps up");
        assertEquals(20, clear(z -> -Math.floor(z / 2)), "steps down");
        for (double from : new double[]{3, 8, 14.5}) {
            assertTrue(clear(z -> z < from ? 0 : Double.NaN) <= from, "over an abyss at " + from);
            assertTrue(clear(z -> z < from ? 0 : -2) <= from, "off a ledge two blocks high at " + from);
            assertTrue(clear(z -> z < from ? 0 : 2) <= from, "into a wall at " + from);
            assertTrue(HydeTactics.clear(20, .6, 0, land(z -> 0), (ahead, height) -> ahead < from) <= from, "under a low roof at " + from);
        }
    }

    @Test void bothFlanksNeedTheGroundToo() {
        HydeFooting.Ground bridge = (aside, ahead, around, span) -> Math.abs(aside) < .5 ? 0 : around - span;
        assertEquals(0, HydeTactics.clear(20, .6, 0, bridge, OPEN));
        assertEquals(20, HydeTactics.clear(20, .4, 0, bridge, OPEN), "a smaller one fits on it");
    }

    @Test void aSpotLowerDownIsReadFromItsOwnHeight() {
        assertEquals(20, HydeTactics.clear(20, .6, -3, land(z -> -3), OPEN));
    }

    /** By the game's own physics: from a stand, through the foe and to a stand again, within the way that was looked at. */
    @Test void itStopsWithinTheWayItLookedAtAndStrikesAtItsHardest() {
        for (double braking : new double[]{.85, 1, 1.15}) for (double away : new double[]{HydeTactics.NEAR, HydeTactics.RUN_UP, 15, HydeTactics.FAR}) {
            var handling = new HydeLocomotion.Handling(1, braking, 1, 1);
            var m = new Motion(0, 0, 0, 0, HydeMovementState.IDLE, false, 0);
            double z = 0, struck = 0;
            int ticks = 0;
            while (z < away + 1) {
                m = HydeLocomotion.charge(m, 0, HydeTactics.PACE, 1, false, handling);
                z += m.z();
                if (z < away) struck = m.z();
                assertTrue(++ticks < 45, "too slow to get there");
            }
            while (Math.hypot(m.x(), m.z()) > .05) {
                m = HydeLocomotion.step(m, Intent.idle(0), true, 1, 1, Jump.NONE, HydeLocomotion.SPRINT_SPEED, false, handling);
                z += m.z();
                assertEquals(0, m.x(), 1e-9);
            }
            double way = HydeTactics.way(away, MOST, braking, 1);
            String what = "braking " + braking + ", foe " + away + " blocks off: stood after " + z + ", looked at " + way;
            assertTrue(z <= way, what);
            assertTrue(way < z + 5, "asks for far more room than it needs, " + what);
            assertEquals(HydeAttack.MAX_DAMAGE, HydeAttack.damage(struck), what);
        }
    }

    @Test void theBolderTheMoreItCharges() {
        var aggressive = HydeTactics.nerve(Personality.AGGRESSIVE);
        var bold = HydeTactics.nerve(Personality.BOLD);
        var calm = HydeTactics.nerve(Personality.CALM);
        var cautious = HydeTactics.nerve(Personality.CAUTIOUS);
        assertTrue(aggressive.passes() > bold.passes() && bold.passes() > calm.passes() && calm.passes() > cautious.passes());
        assertTrue(aggressive.keeps() < bold.keeps() && bold.keeps() < calm.keeps() && calm.keeps() < cautious.keeps());
        assertTrue(aggressive.rest() < bold.rest() && bold.rest() < calm.rest() && calm.rest() < cautious.rest());
    }

    /** It costs a charge of its own what it costs one under a rider, and it never spends itself on it. */
    @Test void itKeepsBreathForTheRestOfTheFight() {
        for (Personality one : Personality.values()) {
            var effort = new HydeEffort();
            var nerve = HydeTactics.nerve(one);
            int passes = 0;
            while (HydeTactics.breath(effort.reserve(), effort.capacity(), effort.chargeCost(), nerve.keeps()) && passes < 20) {
                var attack = new HydeAttack();
                assertTrue(attack.startCharge(effort));
                for (int i = 0; i < 15; i++) effort.burn();
                passes++;
            }
            assertFalse(effort.tired(), one + " ran itself out of breath");
            assertTrue(passes >= Math.min(3, nerve.passes()), one + " has no breath for its own passes: " + passes);
        }
    }

    @Test void aChargeIsFollowedByTheSameRecoveryAsUnderARider() {
        var attack = new HydeAttack();
        var effort = new HydeEffort();
        assertTrue(attack.startCharge(effort));
        attack.stopCharge();
        assertEquals(20, attack.cooldown());
        assertFalse(attack.startCharge(effort));
    }

    /** Its own charges have to stop within a few blocks, whatever one under a rider comes to. */
    @Test void withNobodyOnItItChargesNoFasterThanItDid() { assertEquals(25.6, MOST * 20, 1e-9); }
}
