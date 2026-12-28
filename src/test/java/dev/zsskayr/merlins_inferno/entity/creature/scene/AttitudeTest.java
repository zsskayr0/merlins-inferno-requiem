package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AttitudeTest {
    private static final double[] SO = {50, 50};
    private static Attitude of(double[] aggression, double[] courage, double[] curiosity) { return Attitude.of(aggression, courage, curiosity, true); }

    @Test void theFierceStandBeforeTheirOwner() {
        assertEquals(new Attitude(Scene.GUARD, 0), of(new double[]{70, 50}, SO, new double[]{90, 90}));
        assertEquals(new Attitude(Scene.GUARD, 1), of(new double[]{50, 65}, SO, SO));
        assertEquals(new Attitude(Scene.DISPUTE, 0), of(new double[]{70, 80}, SO, SO));
    }
    @Test void nobodyFightsAYoungOne() { assertEquals(Scene.GUARD, Attitude.of(new double[]{70, 80}, SO, SO, false).scene()); }
    @Test void theRestGoByWhatIsStrongestInEither() {
        assertEquals(new Attitude(Scene.GREET, 0), of(SO, SO, SO));
        assertEquals(new Attitude(Scene.CIRCLE, 1), of(SO, SO, new double[]{65, 80}));
        assertEquals(new Attitude(Scene.HIDE, 0), of(SO, new double[]{5, 50}, new double[]{50, 80}));
        assertEquals(new Attitude(Scene.CIRCLE, 0), of(SO, new double[]{34, 50}, new double[]{90, 50}));
    }
}
