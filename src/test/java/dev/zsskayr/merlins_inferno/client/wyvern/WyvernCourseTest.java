package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** A and D lead a wyvern on foot as the mouse would; with the view free they lead it alone. */
class WyvernCourseTest {
    /** As the animal turns on the server: the more the further off it is, to a limit. */
    private static float follow(float heading, float yaw) { return heading + (float) Math.max(-6.6, Math.min(6.6, net.minecraft.util.Mth.wrapDegrees(yaw - heading) * .2)); }

    @Test void theViewGoesAlong() {
        var course = new WyvernCourse();
        float look = 170, heading = 170;
        for (int i = 0; i < 60; i++) {
            look += course.turn(-1, false, false, heading, look);
            heading = follow(heading, course.yaw(look));
        }
        assertTrue(heading - 170 > 200 && heading - 170 < 280, "round to the right in 3 s by " + (heading - 170));
        for (int i = 0; i < 40; i++) {
            look += course.turn(0, false, false, heading, look);
            heading = follow(heading, course.yaw(look));
        }
        assertEquals(look, heading, 1, "and it goes where the view does");
    }
    @Test void aimsOneWayAndGoesAnother() {
        var course = new WyvernCourse();
        float look = 0, heading = 0;
        for (int i = 0; i < 40; i++) {
            assertEquals(0, course.turn(1, true, true, heading, look), "the aim is let be");
            heading = follow(heading, course.yaw(look));
        }
        assertTrue(heading < -90, heading + "");
        look = 90; // whatever it looks at meanwhile, it keeps to its way
        for (int i = 0; i < 40; i++) {
            course.turn(0, true, true, heading, look);
            heading = follow(heading, course.yaw(look));
        }
        float kept = heading;
        for (int i = 0; i < 40; i++) {
            course.turn(0, true, true, heading, look);
            heading = follow(heading, course.yaw(look));
        }
        assertEquals(kept, heading, .5F);
        course.turn(0, true, false, heading, look);
        assertEquals(look, course.yaw(look), "then the view leads again");
    }
    @Test void neverAheadOfWhatItCanFollow() {
        var course = new WyvernCourse();
        float look = 0;
        for (int i = 0; i < 100; i++) look += course.turn(-1, false, false, 0, look);
        assertTrue(look <= WyvernCourse.AHEAD && look > WyvernCourse.AHEAD - 5, look + "");
    }
}
