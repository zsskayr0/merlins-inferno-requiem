package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn;
import org.junit.jupiter.api.Test;

class HydeFlameTest {
    private static Burn press(HydeFlame flame, int ticks, boolean bonded) {
        for (int i = 0; i < ticks; i++) assertEquals(Burn.FULL, flame.tick(true, bonded));
        return flame.tick(false, bonded);
    }

    @Test void aClickKeepsItBurningLowUntilTheNext() {
        var flame = new HydeFlame();
        assertEquals(Burn.LOW, press(flame, 1, true));
        for (int i = 0; i < 200; i++) assertEquals(Burn.LOW, flame.tick(false, true));
        assertEquals(Burn.OFF, press(flame, HydeFlame.CLICK, true));
    }

    @Test void heldItIsTheFullChargeAndFallsBackToWhatItWas() {
        var flame = new HydeFlame();
        assertEquals(Burn.OFF, press(flame, HydeFlame.CLICK + 1, true));
        press(flame, 1, true);
        assertEquals(Burn.LOW, press(flame, 60, true));
    }

    @Test void onlyABondedOneAnswersAClick() {
        var flame = new HydeFlame();
        assertEquals(Burn.OFF, press(flame, 1, false));
        press(flame, 1, true);
        assertEquals(Burn.OFF, flame.tick(false, false));
        assertFalse(flame.kept());
    }

    @Test void whatFollowsCatchesFromALowFireAndGoesOutWithIt() {
        assertTrue(HydeFlame.kindles(false, Burn.LOW, 2000, 2000));
        assertFalse(HydeFlame.kindles(false, Burn.FULL, 2000, 2000), "a charge alone does not light it");
        assertTrue(HydeFlame.kindles(true, Burn.FULL, 2000, 2000), "but does not put it out either");
        assertFalse(HydeFlame.kindles(true, Burn.OFF, 2000, 2000));
    }

    @Test void whatFollowsBurnsItsBreathDownToAFifthAndNeverBleeds() {
        var effort = new HydeEffort();
        int ticks = 0;
        for (; HydeFlame.kindles(true, Burn.LOW, effort.reserve(), effort.capacity()); ticks++) effort.smoulder();
        assertEquals(80, ticks / 20);
        assertFalse(effort.tired() || effort.bleeding());
        assertFalse(HydeFlame.kindles(false, Burn.LOW, effort.capacity() / 2, effort.capacity()));
        assertTrue(HydeFlame.kindles(false, Burn.LOW, effort.capacity() / 2 + 1, effort.capacity()));
    }

    /** From well behind it draws up to its place and keeps it, for as long as its breath lasts. */
    @Test void whatFollowsKeepsUpWithALowFire() {
        for (double most : new double[]{HydeLocomotion.LOW_SPEED, HydeLocomotion.LOW_SPEED * 1.05}) {
            double off = 14, pace = HydeLocomotion.RUN_SPEED;
            for (int i = 0; i < 1600; i++) {
                pace += Math.clamp(HydeFlame.follows(HydeLocomotion.LOW_SPEED, off, most) - pace, -.12, .12);
                off += HydeLocomotion.LOW_SPEED - pace;
                assertTrue(off > 5 && off < 32, "off " + off);
            }
        }
        assertEquals(0, HydeFlame.follows(0, 8, 2.5), 1e-9);
    }

    private static int breath(boolean low) {
        var effort = new HydeEffort();
        int ticks = 0;
        for (; effort.reserve() > 0; ticks++) if (low) effort.smoulder(); else effort.burn();
        return ticks / 20;
    }

    @Test void breathLastsFiftySecondsOfAChargeAndTwiceThatBurningLow() {
        assertEquals(50, breath(false));
        assertEquals(100, breath(true));
    }

    private static double top(boolean road, boolean low) {
        var m = new HydeLocomotion.Motion(0, -.08, 0, 0, HydeMovementState.IDLE, false, 0);
        for (int i = 0; i < 100; i++) m = HydeLocomotion.charge(m, 0, HydeTuning.BASE_SPRINT, 1, road, HydeLocomotion.Handling.NEUTRAL, low);
        return Math.hypot(m.x(), m.z());
    }

    @Test void burningLowIsSlowerThanAChargeAndNoSlowerThanASprint() {
        for (boolean road : new boolean[]{false, true}) {
            double sprint = HydeTuning.BASE_SPRINT * (road ? HydeLocomotion.ROAD_SPRINT : 1);
            assertTrue(top(road, false) > top(road, true) && top(road, true) >= sprint - 1e-9);
        }
        assertEquals(60, top(false, false) * 20, 1e-6);
        assertEquals(50, top(false, true) * 20, 1e-6);
    }

    /** Blood fire is told by this alone. */
    @Test void itBleedsOnlyWhileItWorksPastEmpty() {
        var effort = new HydeEffort();
        effort.pushable(true);
        while (effort.reserve() > 0) { effort.burn(); effort.settle(); }
        assertFalse(new HydeEffort().bleeding());
        for (int i = 0; i < 20; i++) { effort.burn(); effort.settle(); assertTrue(effort.bleeding()); }
        for (int i = 0; i < 6; i++) effort.settle();
        assertFalse(effort.bleeding());
        assertTrue(effort.collect() > 0);
    }

    @Test void alightAlreadyItPaysNothingToSetOffAndSlowsDownWithoutARest() {
        var attack = new HydeAttack();
        var effort = new HydeEffort();
        assertTrue(attack.startCharge(effort, true));
        assertEquals(HydeEffort.CAPACITY, effort.reserve());
        attack.easeCharge();
        assertEquals(0, attack.cooldown());
        assertTrue(attack.startCharge(effort, true));
        attack.stopCharge();
        assertTrue(attack.cooldown() > 0);
    }
    @Test void byItselfItBurnsAsItsReinsSayAndNoClickCounts() {
        var f = new HydeFlame();
        assertEquals(HydeFlame.Burn.LOW, f.led(false, true, true));
        assertTrue(f.kept());
        assertEquals(HydeFlame.Burn.FULL, f.led(true, true, true));
        assertEquals(HydeFlame.Burn.LOW, f.led(false, true, true), "letting go of the key is no click");
        assertEquals(HydeFlame.Burn.OFF, f.led(false, false, true));
        assertEquals(HydeFlame.Burn.OFF, f.led(false, true, false), "only a Bonded one");
    }
    @Test void keptAtAPaceItGoesAtAShareOfItsFire() {
        var m = new HydeLocomotion.Motion(0, 0, 0, 0, HydeMovementState.RUN, false, 0);
        for (boolean road : new boolean[]{false, true}) {
            var on = m;
            for (int i = 0; i < 100; i++) on = HydeLocomotion.charge(on, 0, HydeTuning.BASE_SPRINT, 1, road, HydeLocomotion.Handling.NEUTRAL, true, .5);
            assertEquals(HydeLocomotion.LOW_BOOST * HydeTuning.BASE_SPRINT / 2, Math.hypot(on.x(), on.z()), 1e-6);
        }
    }
}
