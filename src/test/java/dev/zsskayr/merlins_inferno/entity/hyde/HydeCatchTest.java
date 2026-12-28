package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** An owner on the run, taken up as they jump: from wherever it comes, soon, and going their way. */
class HydeCatchTest {
    private static final double HALF = 1.35 / 2, THEIRS = .36;
    /** On its own legs over open land, as the game has a mob run: the pace is what it covers in a tick. */
    private static final class Legs {
        double x, z, vx, vz;
        float yaw;
        void step(double toX, double toZ, double pace) {
            double dx = toX - x, dz = toZ - z, far = Math.max(.01, Math.hypot(dx, dz));
            vx = vx * .546 + dx / far * pace * .454;
            vz = vz * .546 + dz / far * pace * .454;
            x += vx;
            z += vz;
            yaw = HydeJourney.yaw(dx, dz);
        }
    }

    /** Ticks until it has them; -1 for never. {@code jumps}: from that tick on they leap as they run, a bound of twelve ticks. */
    private static int caught(double angle, double far, double turn, int jumps, double[] out) {
        var hyde = new Legs();
        double px = .5, pz = .5, course = 0;
        hyde.x = px + Math.cos(angle) * far;
        hyde.z = pz + Math.sin(angle) * far;
        hyde.yaw = HydeJourney.yaw(px - hyde.x, pz - hyde.z);
        int near = 0;
        for (int t = 0; t < 400; t++) {
            course += turn;
            double gx = Math.cos(course) * THEIRS, gz = Math.sin(course) * THEIRS;
            px += gx;
            pz += gz;
            double off = Math.hypot(hyde.x - px, hyde.z - pz), turned = HydeLocomotion.wrap(HydeJourney.yaw(gx, gz) - hyde.yaw);
            near = off < HydeCatch.NEAR ? near + 1 : 0;
            boolean leaping = t >= jumps, aloft = leaping && t % 12 < 10;
            if (aloft && HydeCatch.takes(off, HALF, turned, near)) {
                out[0] = Math.abs(turned);
                out[1] = off;
                return t;
            }
            var lead = HydeCatch.lead(hyde.x, hyde.z, px, pz, gx, gz, leaping, HydeLocomotion.SPRINT_SPEED);
            hyde.step(lead.x(), lead.z(), lead.pace());
        }
        return -1;
    }
    @Test void fromEverySideItComesOntoTheirCourseAndTakesThem() {
        for (double far : new double[]{8, 30, 60}) for (int i = 0; i < 8; i++) for (double turn : new double[]{0, .02}) {
            var out = new double[2];
            int t = caught(i * Math.PI / 4, far, turn, 0, out);
            System.out.printf("from %d degrees, %.0f m, turning %.2f: %d ticks, faces %.0f degrees off%n", i * 45, far, turn, t, out[0]);
            assertTrue(t >= 0 && t < 40 + far * 1.6, "from " + i * 45 + " degrees at " + far + " m: " + t);
        }
    }
    @Test void itRunsAlongUntilTheyJump() {
        for (int i = 0; i < 8; i++) {
            var out = new double[2];
            int t = caught(i * Math.PI / 4, 30, 0, 200, out);
            assertTrue(t >= 200 && t < 215, "from " + i * 45 + " degrees: " + t);
            assertTrue(out[0] < HydeCatch.ALONG, "faces " + out[0]);
        }
    }
    @Test void itDoesNotTakeThemFarOffOrFacingAwayAtOnce() {
        assertFalse(HydeCatch.takes(6, HALF, 0, 0));
        assertFalse(HydeCatch.takes(2, HALF, 150, 0));
        assertTrue(HydeCatch.takes(2, HALF, 150, HydeCatch.PATIENCE));
        assertTrue(HydeCatch.takes(2, HALF, 20, 0));
    }
}
