package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.BiConsumer;
import org.junit.jupiter.api.Test;

class HydeStrainTest {
    private static HydeEffort spent() {
        var effort = new HydeEffort();
        effort.pushable(true);
        for (int i = 0; i < HydeEffort.CAPACITY; i++) effort.tick(true, 1, true, false, false);
        effort.collect();
        return effort;
    }

    private static float second(HydeEffort effort, BiConsumer<HydeEffort, Integer> work) {
        for (int t = 0; t < 20; t++) {
            work.accept(effort, t);
            effort.settle();
        }
        return effort.collect();
    }

    @Test void harderWorkOnAnEmptyReserveCostsMoreHealth() {
        float charge = second(spent(), (e, t) -> e.burn());
        float sprint = second(spent(), (e, t) -> e.tick(true, 1, true, false, false));
        float swim = second(spent(), (e, t) -> e.swim(false, t));
        float hang = second(spent(), (e, t) -> e.grip(false, t));
        assertTrue(charge > sprint && sprint > swim && swim > hang && hang > 0);
        assertTrue(sprint > second(spent(), (e, t) -> e.swim(true, t)));
    }

    @Test void theTollGrowsWithTimeAndStopsWithTheWork() {
        var effort = spent();
        float early = second(effort, (e, t) -> e.burn());
        for (int i = 0; i < 8; i++) second(effort, (e, t) -> e.burn());
        assertTrue(second(effort, (e, t) -> e.burn()) > early * 2);
        second(effort, (e, t) -> {});
        assertEquals(0, second(effort, (e, t) -> {}));
    }
}
