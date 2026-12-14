package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HydeRoadTest {
    private static final double SPRINT = HydeEffort.Build.BALANCED.sprintSpeed;
    private static final HydeLocomotion.Intent SPRINTING =
            new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false);

    private static HydeLocomotion.Motion still() {
        return new HydeLocomotion.Motion(0, -.08, 0, 0, HydeMovementState.IDLE, false, 0);
    }

    private static double pace(HydeLocomotion.Motion motion) { return Math.hypot(motion.x(), motion.z()); }

    private static HydeLocomotion.Motion run(HydeLocomotion.Motion motion, HydeLocomotion.Intent intent, boolean road, int ticks) {
        for (int i = 0; i < ticks; i++) {
            motion = HydeLocomotion.step(motion, intent, true, 1, 1, HydeLocomotion.Jump.NONE, SPRINT, road);
        }
        return motion;
    }

    @Test void roadRaisesTheSprintAndTheChargeByDifferentAmounts() {
        assertEquals(SPRINT * 1.8, pace(run(still(), SPRINTING, true, 100)), 1e-6);
        assertEquals(SPRINT, pace(run(still(), SPRINTING, false, 100)), 1e-6);
        var charging = still();
        for (int i = 0; i < 100; i++) charging = HydeLocomotion.charge(charging, 0, SPRINT, 1, true);
        assertEquals(SPRINT * 1.4 * 1.4, pace(charging), 1e-6);
    }

    @Test void stoppingFromRoadPaceTakesAsLongAsFromASprintElsewhere() {
        var release = new HydeLocomotion.Intent(0, 0, 0, false, false, false, false, false);
        assertEquals(ticksToStop(run(still(), SPRINTING, false, 100), release, false),
                ticksToStop(run(still(), SPRINTING, true, 100), release, true));
    }

    private static int ticksToStop(HydeLocomotion.Motion motion, HydeLocomotion.Intent intent, boolean road) {
        int ticks = 0;
        while (pace(motion) > 1e-6 && ticks < 200) {
            motion = run(motion, intent, road, 1);
            ticks++;
        }
        return ticks;
    }

    @Test void roadHalvesTheBreathOfASprintAndOfACharge() {
        var effort = new HydeEffort();
        effort.road(true);
        effort.tick(true, 2, true, false, false);
        effort.burn();
        assertEquals(HydeEffort.CAPACITY - 1 - HydeEffort.CHARGE_BURN / 2, effort.reserve());
    }
}
