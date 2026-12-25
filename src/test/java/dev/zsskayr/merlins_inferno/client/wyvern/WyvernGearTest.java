package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.pose.RiderStance;
import dev.zsskayr.merlins_inferno.client.pose.SaddleStance;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The saddles and loads as they are put on the bodies of the game. */
class WyvernGearTest {
    private static final double[] AGES = {50, 85, 120, 200, 300, 600, 900, 1200};
    private static final double PIXEL = .9375 / 16;

    private static InputStreamReader open(String name) {
        return new InputStreamReader(Objects.requireNonNull(WyvernGearTest.class.getResourceAsStream("/assets/merlins_inferno/wyvern/" + name + ".json"), name), StandardCharsets.UTF_8);
    }
    private record Set(WyvernModel body, WyvernGear gear, double size) {}
    private static Set set(WyvernSpecies kind, String sex) throws Exception {
        try (var m = open(kind.id() + "_" + sex); var g = open(kind.id() + "_" + sex + "_gear")) {
            WyvernModel body = new WyvernModel(m);
            return new Set(body, new WyvernGear(g, body), kind.size(sex.equals("female")));
        }
    }
    private static float[][] floats(double[][] placed) {
        float[][] o = new float[placed.length][12];
        for (int b = 0; b < o.length; b++) for (int i = 0; i < 12; i++) o[b][i] = (float) placed[b][i];
        return o;
    }

    @ParameterizedTest @CsvSource(delimiter = ',', value = {"SOLSTICE,male", "SOLSTICE,female", "TEMPEST,male", "TEMPEST,female", "BOREAL,male", "BOREAL,female", "VERDANT,male", "VERDANT,female"})
    void isRightSideOutAndOfOneSizeAtEveryAge(WyvernSpecies kind, String sex) throws Exception {
        Set set = set(kind, sex);
        for (boolean great : new boolean[]{false, true}) {
            double least = 1e9, most = 0;
            for (double days : AGES) {
                WyvernModel m = new WyvernModel(set.body, new WyvernShape(kind, days));
                double scale = set.size * WyvernAge.size(days);
                double[][] placed = m.place(m.fit(set.body.clip("idle", 0), 1));
                WyvernGear.Worn on = set.gear.on(m, days, scale, great, false);
                float[] d = new float[on.owner.length * 12];
                WyvernRenderer.hang(on, floats(placed), d);
                double volume = 0, x0 = 1e9, x1 = -1e9;
                for (int q = 0; q < on.owner.length; q++) {
                    int i = q * 12;
                    double ax = d[i + 6] - d[i], ay = d[i + 7] - d[i + 1], az = d[i + 8] - d[i + 2], bx = d[i + 9] - d[i + 3], by = d[i + 10] - d[i + 4], bz = d[i + 11] - d[i + 5];
                    volume += ((ay * bz - az * by) * (d[i] + d[i + 6]) + (az * bx - ax * bz) * (d[i + 1] + d[i + 7]) + (ax * by - ay * bx) * (d[i + 2] + d[i + 8])) / 12;
                    if (on.points.length > 0) for (int v = i; v < i + 12; v += 3) { x0 = Math.min(x0, d[v]); x1 = Math.max(x1, d[v]); }
                }
                assertTrue(volume > 0, kind + " " + sex + " " + days + (great ? " great" : "") + " is inside out: " + volume);
                for (WyvernGear.Seat seat : on.seats) {
                    double[] at = WyvernModel.at(placed[seat.bone()], seat.at()[0], seat.at()[1], seat.at()[2]);
                    assertEquals(0, at[0], 1, kind + " sits in the middle at " + days);
                }
                if (on.seats.length == 2) {
                    // both are on the one saddle, and a saddle does not grow
                    double[] a = on.seats[0].hip(), b = on.seats[1].hip();
                    assertArrayEquals(on.seats[0].at(), on.seats[1].at(), 1e-6);
                    double apart = Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
                    least = Math.min(least, apart);
                    most = Math.max(most, apart);
                }
                assertEquals(great ? 2 : 1, on.seats.length);
            }
            if (great) {
                assertTrue(most - least < .12, kind + " " + sex + ": the seats stay as far apart, " + least + " to " + most + " m");
                assertEquals(kind.apart(), (least + most) / 2, .15, kind + ": as the server has them");
            }
        }
    }

    /** Only what fits its age is on it, and only with a chest. */
    @ParameterizedTest @CsvSource({"SOLSTICE", "TEMPEST", "BOREAL", "VERDANT"})
    void theLoadGrowsWithIt(WyvernSpecies kind) throws Exception {
        Set set = set(kind, "male");
        int before = 0;
        for (double days : new double[]{50, 120, 300}) {
            WyvernModel m = new WyvernModel(set.body, new WyvernShape(kind, days));
            double scale = set.size * WyvernAge.size(days);
            int bare = set.gear.on(m, days, scale, false, false).owner.length, full = set.gear.on(m, days, scale, false, true).owner.length;
            assertTrue(full - bare > before, kind + " at " + days);
            before = full - bare;
        }
    }

    /** The hands are on their hold and the feet go where the saddle has them, whoever sits there. */
    @ParameterizedTest @CsvSource({"SOLSTICE", "TEMPEST", "BOREAL", "VERDANT"})
    void theRiderReachesIt(WyvernSpecies kind) throws Exception {
        Set set = set(kind, "male");
        for (double days : AGES) for (boolean great : new boolean[]{false, true}) {
            WyvernModel m = new WyvernModel(set.body, new WyvernShape(kind, days));
            for (WyvernGear.Seat seat : set.gear.on(m, days, set.size * WyvernAge.size(days), great, false).seats) {
                float asked = (float) Math.toRadians(seat.lean()), lean = SaddleStance.lean(seat.hip(), seat.hand(), asked);
                String who = kind + " at " + days + (great ? " great" : "") + ", leaning " + Math.toDegrees(lean);
                assertTrue(lean - asked < .36, who + " instead of " + seat.lean());
                for (int side : new int[]{1, -1}) {
                    RiderStance.Arm arm = SaddleStance.arm(seat.hip(), seat.hand(), side, lean, -5 * side, 2, 0);
                    Vector3f hand = new Vector3f(-side, 4 + 6 * (float) Math.cos(arm.bend()), 6 * (float) Math.sin(arm.bend()));
                    Vector3f at = drawn(arm, hand, -5 * side, 2, lean);
                    double x = -side * (seat.hand()[0] - seat.hip()[0]) / PIXEL, y = 12 - (seat.hand()[1] - seat.hip()[1]) / PIXEL, z = (seat.hand()[2] - seat.hip()[2]) / PIXEL;
                    assertEquals(0, at.distance((float) x, (float) y, (float) z), 1.2, who + ": hand " + at + " for " + x + " " + y + " " + z);
                    RiderStance.Arm leg = SaddleStance.leg(seat.leg(), side, lean);
                    Vector3f knee = new Vector3f(0, 6, 0), foot = new Vector3f(0, 6 + 6 * (float) Math.cos(leg.bend()), 6 * (float) Math.sin(leg.bend()));
                    Vector3f down = drawn(leg, foot, 0, 12, lean).sub(0, 12, 0), mid = drawn(leg, knee, 0, 12, lean).sub(0, 12, 0);
                    Vector3f want = new Vector3f(-side * (float) seat.leg()[0], (float) -seat.leg()[1], (float) seat.leg()[2]).normalize();
                    assertEquals(11.5, down.length(), .05, who);
                    assertTrue(new Vector3f(down).normalize().dot(want) > .999, who + ": foot " + down + " for " + want);
                    // the knee is out or to the front, never folded the wrong way
                    Vector3f off = mid.sub(want.mul(mid.dot(want), new Vector3f()));
                    assertTrue(-side * off.x + -off.z * Math.cos(lean) + off.y * Math.sin(lean) > 0, who + ": knee " + off);
                }
            }
        }
    }
    private static Vector3f drawn(RiderStance.Arm part, Vector3f local, float x, float y, float lean) {
        return new Quaternionf().rotationZYX(part.zRot(), part.yRot(), part.xRot()).transform(local).add(x, y, 0).sub(0, 12, 0).rotateX(lean).add(0, 12, 0);
    }
}
