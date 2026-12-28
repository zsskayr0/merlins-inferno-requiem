package dev.zsskayr.merlins_inferno.item.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GaleStrokeTest {
    /** As the game moves whoever is thrown: gravity and air while they are up, the ground's drag after. */
    @Test void itThrowsThemEightBlocks() {
        double x = 0, y = 0, vx = GaleStroke.AWAY, vy = GaleStroke.UP;
        boolean ground = true;
        for (int i = 0; i < 100; i++) {
            double drag = ground ? .6 * .91 : .91;
            x += vx;
            y += vy;
            ground = y <= 0;
            if (ground) { y = 0; vy = 0; }
            vy = (vy - .08) * .98;
            vx *= drag;
        }
        System.out.printf("thrown %.2f m%n", x);
        assertEquals(8, x, .6);
    }
    @Test void onlyWhatIsBeforeIt() {
        Vec3 look = new Vec3(0, 0, 1);
        assertTrue(GaleStroke.before(new Vec3(0, -.5, 7), look, .3));
        assertTrue(GaleStroke.before(new Vec3(3, 0, 5), look, .3));
        assertFalse(GaleStroke.before(new Vec3(0, 0, 9), look, .3));
        assertFalse(GaleStroke.before(new Vec3(5, 0, 1), look, .3));
        assertFalse(GaleStroke.before(new Vec3(0, 0, -3), look, .3));
    }
    /** Stroke after stroke in a glide, where there is next to no drag, must not pile up speed. */
    @Test void itNeverAddsSpeedPastTheMost() {
        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < 200; i++) v = GaleStroke.held(v, v.add(0, 0, .85));
        assertEquals(GaleStroke.FASTEST, v.length(), 1e-9);
        // already faster, as in a dive: it keeps that, and gains nothing
        Vec3 dive = new Vec3(0, -1, 3);
        assertEquals(dive.length(), GaleStroke.held(dive, dive.add(0, 0, .85)).length(), 1e-9);
    }
}
