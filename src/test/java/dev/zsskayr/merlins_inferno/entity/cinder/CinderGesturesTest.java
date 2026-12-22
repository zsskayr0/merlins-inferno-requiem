package dev.zsskayr.merlins_inferno.entity.cinder;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.cinder.CinderGestures.Channel;
import org.junit.jupiter.api.Test;

class CinderGesturesTest {
    private static CinderBody.State state(CinderAction action, double age, double time, boolean land, boolean alert) {
        return new CinderBody.State(action, age, time, land, 0, alert);
    }

    @Test void curvesPassThroughTheirKeysAndHoldPastTheEnds() {
        double[][] keys = {{0, 0}, {10, 1}, {20, 1}, {30, -2}};
        for (double[] k : keys) assertEquals(k[1], CinderGestures.sample(keys, k[0]), 1e-9);
        assertEquals(0, CinderGestures.sample(keys, -5), 1e-9);
        assertEquals(-2, CinderGestures.sample(keys, 99), 1e-9);
        // A flat stretch between equal keys stays flat (no overshoot into a bump).
        for (double t = 10; t <= 20; t += .5) assertEquals(1, CinderGestures.sample(keys, t), 1e-9);
    }

    @Test void theMouthIsWideOpenWhenEachStrikeLaunches() {
        assertTrue(CinderGestures.clip("leap").value(Channel.JAW, CinderTuning.LEAP_WINDUP) <= -30);
        assertTrue(CinderGestures.clip("dash").value(Channel.JAW, CinderTuning.DASH_WINDUP) <= -30);
        assertTrue(CinderGestures.clip("land_strike").value(Channel.JAW, CinderTuning.LAND_WINDUP + 1) <= -30);
        // And shut again once the strike is over.
        for (String strike : new String[]{"leap", "dash", "land_strike"})
            assertTrue(CinderGestures.clip(strike).value(Channel.JAW, 45) > -6, strike + " closes its mouth");
    }

    @Test void changingActionNeverJumpsAChannel() {
        CinderGestures g = new CinderGestures();
        CinderAction[] plan = {CinderAction.RISE, CinderAction.LAND_IDLE, CinderAction.LAND_ATTACK, CinderAction.LAND_IDLE,
                CinderAction.HURT, CinderAction.LAND_IDLE, CinderAction.COOLING, CinderAction.SWIM, CinderAction.LEAP,
                CinderAction.SWIM, CinderAction.DASH, CinderAction.HURT, CinderAction.DEATH};
        int[] spans = {40, 50, 30, 40, 14, 30, 60, 40, 30, 30, 25, 14, 80};
        boolean[] land = {true, true, true, true, true, true, true, false, false, false, false, false, false};
        double time = 1000;
        double[] last = new double[Channel.values().length];
        boolean first = true;
        for (int i = 0; i < plan.length; i++) {
            for (int age = 0; age < spans[i]; age++, time++) {
                g.tick(state(plan[i], age, time, land[i], true));
                for (double half = 0; half < 1; half += .5) {
                    for (Channel c : Channel.values()) {
                        double v = g.value(c, time + half);
                        double limit = c == Channel.JAW ? 14 : c == Channel.HEAD_PITCH ? 10 : c == Channel.ROLL ? 12 : .3;
                        if (!first) assertTrue(Math.abs(v - last[c.ordinal()]) <= limit,
                                c + " jumped by " + (v - last[c.ordinal()]) + " entering " + plan[i] + " at age " + age);
                        last[c.ordinal()] = v;
                    }
                    first = false;
                }
            }
        }
    }

    @Test void aHitJoltsTheCobraWithoutDroppingIt() {
        CinderGestures g = new CinderGestures();
        double time = 0;
        for (int t = 0; t < 60; t++, time++) g.tick(state(CinderAction.LAND_IDLE, 50 + t, time, true, true));
        double held = g.value(Channel.LIFT, time);
        for (int t = 0; t < 14; t++, time++) {
            g.tick(state(CinderAction.HURT, t, time, true, true));
            assertEquals(held, g.value(Channel.LIFT, time), .2, "Still reared up while it flinches");
        }
        assertTrue(Math.abs(g.value(Channel.RIPPLE, time - 10)) > .1, "The jolt ran");
    }

    @Test void swimmingPlaysNoActionOnceTheLastOneFades() {
        CinderGestures g = new CinderGestures();
        double time = 0;
        for (int t = 0; t < 40; t++, time++) g.tick(state(CinderAction.LAND_IDLE, t, time, true, true));
        for (int t = 0; t < 40; t++, time++) g.tick(state(CinderAction.SWIM, t, time, false, true));
        assertFalse(g.active());
        for (Channel c : Channel.values()) assertEquals(0, g.value(c, time), 1e-9);
    }
}
