package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HydeInputTest {
    private final HydeInputBuffer inputs = new HydeInputBuffer();

    private HydeLocomotion.Jump tick(long now, boolean held, boolean grounded) {
        inputs.offer(new HydeLocomotion.Intent(1, 0, 0, false, false, false, held, false), 0, now);
        return inputs.poll(now, 0, grounded, false).launch();
    }

    @Test void aTapJustAfterLeavingTheGroundStillJumps() {
        tick(0, false, true);
        tick(3, true, false);
        assertEquals(HydeLocomotion.Jump.SHORT, tick(4, false, false));
    }

    @Test void aTapJustBeforeLandingJumpsOnTouchingDown() {
        tick(20, true, false);
        tick(21, false, false);
        assertEquals(HydeLocomotion.Jump.SHORT, tick(23, false, true));
    }

    @Test void oneFootingGivesOneJumpAndAnEarlyTapIsForgotten() {
        tick(0, true, true);
        assertEquals(HydeLocomotion.Jump.SHORT, tick(1, false, true));
        tick(2, true, false);
        assertEquals(HydeLocomotion.Jump.NONE, tick(3, false, false));
        assertEquals(HydeLocomotion.Jump.NONE, tick(20, false, true));
    }
}
