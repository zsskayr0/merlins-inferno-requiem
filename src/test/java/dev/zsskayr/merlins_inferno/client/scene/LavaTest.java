package dev.zsskayr.merlins_inferno.client.scene;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Pools;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Scene;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The scenes of Krandals in the lava: they find their place in a lake, stay in it, and neither goes through the other. {@link LavaTrial} plays many more. */
class LavaTest {
    private record Try(Scene scene, String a, String b, double wide, int rocks, int seed, double into) {}
    private static void plays(List<Try> all) {
        all.parallelStream().forEach(t -> {
            var found = LavaTrial.run(t.scene, DuetTrial.Who.of("krandal:" + t.a), DuetTrial.Who.of("krandal:" + t.b), t.wide, 16, t.rocks, t.seed);
            assertNotNull(found, t + "");
            assertTrue(found.keeps(), t + " leaves the lava");
            assertTrue(found.into().deep() < t.into, t + " " + found.into());
            assertTrue(found.fast().deep() < 16, t + " " + found.fast());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
            assertTrue(found.seconds() < 100, t + " " + found.seconds());
        });
    }
    @Test void thoseWithAPup() {
        plays(List.of(new Try(Scene.SWIM, "f260", "f3", 36, 0, 1, .5), new Try(Scene.RIDE, "f260", "f3", 36, 0, 2, .5), new Try(Scene.LEAP, "f260", "f3", 58, 0, 2, .6), new Try(Scene.BED, "f260", "f3", 36, 6, 2, .5), new Try(Scene.TAG, "m4", "f3", 36, 5, 1, .4)));
    }
    @Test void thoseOfGrownOnes() {
        plays(List.of(new Try(Scene.TAG, "m260", "f260", 58, 0, 1, .9), new Try(Scene.ROAM, "m260", "f260", 58, 0, 1, .95), new Try(Scene.ROAM, "m200", "f400", 58, 0, 1, .95), new Try(Scene.DRIFT, "m260", "f260", 36, 6, 2, .7)));
    }
    @Test void aPondIsTooSmallForThem() {
        for (Scene scene : List.of(Scene.LEAP, Scene.ROAM)) assertNull(scene.take(Pools.cast(DuetTrial.Who.of("krandal:m260").figure(), DuetTrial.Who.of(scene == Scene.LEAP ? "krandal:f3" : "krandal:f260").figure(), 12, 4, 0, 1)), scene + "");
    }
    /** The pup is up there for the world as well, and those that stay go on floating with neither moving in the other. */
    @Test void itIsCarriedAndTheyFloatOn() {
        var ride = Scene.RIDE.take(Pools.cast(DuetTrial.Who.of("krandal:f260").figure(), DuetTrial.Who.of("krandal:f3").figure(), 36, 16, 0, 2));
        assertNotNull(ride);
        double over = -9;
        for (int f = 0; f < ride.frames; f++) over = Math.max(over, ride.feet(1, f, 0, .5).y - ride.feet(0, f, 0, .5).y);
        assertTrue(over > .8, over + "");
        var bed = Scene.BED.take(Pools.cast(DuetTrial.Who.of("krandal:f260").figure(), DuetTrial.Who.of("krandal:f3").figure(), 36, 16, 0, 2));
        assertNotNull(bed);
        assertTrue(bed.stays);
        int end = bed.frames - 1;
        double apart = bed.at(0, end).y() - bed.at(1, end).y(), was = bed.at(0, end).y(), most = 0;
        for (int f = end; f < end + 400; f++) {
            Take.Moment a = bed.at(0, f), b = bed.at(1, f);
            assertEquals(apart, a.y() - b.y(), 1e-6);
            assertTrue(Math.abs(a.y() - was) < .01, "never with a jerk");
            most = Math.max(most, Math.abs(a.y() - bed.at(0, end).y()));
            was = a.y();
        }
        assertTrue(most > .04 && most < .07, most + "");
        assertEquals(bed.feet(0, end, 0, .5), bed.feet(0, end + 200, 0, .5));
    }

    /** A ring is whole, in few pieces, and brightest where it is. */
    @Test void ringsOnTheSurface() {
        for (double radius : new double[]{.2, 1, 2.5, 6}) for (double far : new double[]{3, 20, 60}) {
            double cell = LavaWake.cell(radius, far);
            int[] n = {0};
            double[] most = {0, 0};
            LavaWake.pieces(3.3, -7.1, radius, .8, cell, (x0, z0, x1, z1, much) -> {
                n[0]++;
                assertTrue(x1 > x0 && z1 > z0 && much > .1 && much <= .8, "a piece");
                assertEquals(0, x0 / cell - Math.round(x0 / cell), 1e-6);
                double out = Math.hypot((x0 + x1) / 2 - 3.3, (z0 + z1) / 2 + 7.1);
                assertTrue(out < radius * 1.3 + 1.5, "far out");
                if (much > most[0]) {
                    most[0] = much;
                    most[1] = out;
                }
            });
            assertTrue(n[0] > 1 && n[0] < 900, radius + " m from " + far + " m: " + n[0] + " pieces");
        }
    }

    private static final class Heard implements LavaTrail.Does {
        final List<double[]> splashes = new ArrayList<>(), wakes = new ArrayList<>();
        @Override public void splash(double x, double z, double v, double size, double vx, double vz) { splashes.add(new double[]{x, z, v, size, vx, vz}); }
        @Override public void wake(double x, double z, double v, double size) { wakes.add(new double[]{x, z, v, size}); }
    }
    /** Every part at the same place: along x at so many blocks a second, and up and down through a surface at 40. */
    private static double[][] body(double t, double along, double up) {
        double[][] all = new double[LavaTrail.POINTS.length][];
        for (int i = 0; i < all.length; i++) all[i] = i == 1 ? null : new double[]{along * t, 40 + up * Math.sin(t * 2), 0};
        return all;
    }
    /** It throws up as much at any number of frames a second, however those fall between the ticks. */
    @Test void aSwimmerIsTheSameAtAnyFrameRate() {
        for (double fps : new double[]{9, 24, 60, 144}) {
            Heard heard = new Heard();
            LavaTrail trail = new LavaTrail();
            double frame = 0;
            for (int tick = 1; tick <= 200; tick++) {
                while (frame + 20 / fps <= tick) frame += 20 / fps;
                trail.look(body(frame / 20, 6, 2), frame, 40, 1, true, heard);
            }
            // sin(2t) goes through nought every 1.57 s: six times in ten seconds, by six parts
            assertEquals(36, heard.splashes.size(), fps + " a second");
            for (double[] s : heard.splashes) {
                assertEquals(4, s[2], .35, "how fast it breaks through");
                assertEquals(6, s[4], .01);
                assertTrue(s[3] == 1 || s[3] == 1.2 || s[3] == .6);
            }
            for (double[] w : heard.wakes) assertEquals(6, w[2], .01);
            // with fewer frames than ticks there are fewer looks at it
            assertTrue(heard.wakes.size() > (fps < 20 ? 30 : 45), fps + ": " + heard.wakes.size());
        }
    }
    @Test void whatStirsNothing() {
        Heard heard = new Heard();
        LavaTrail trail = new LavaTrail();
        for (int t = 0; t < 100; t++) trail.look(body(t / 20.0, .3, .2), t, 40, 1, true, heard); // it floats
        for (int t = 100; t < 200; t++) trail.look(body(t / 20.0, 8, 0), t, 47, 1, true, heard); // it goes deep down
        trail.forget();
        trail.look(body(500, 6, 0), 201, 40, 1, true, heard); // it was put somewhere else
        trail.look(body(0, 6, 0), 230, 40, 1, true, heard); // it was out of sight
        assertTrue(heard.splashes.isEmpty() && heard.wakes.isEmpty(), heard.splashes.size() + " " + heard.wakes.size());
        for (int t = 231; t < 291; t++) trail.look(body(t / 20.0, 6, 0), t, 40, 1, false, heard);
        assertEquals(20, heard.wakes.size(), "from afar only its body draws rings");
    }
    /** Ten that swim close by at once are still cheap to draw. */
    @Test void aCrowdIsNotHeavy() {
        int[] n = {0};
        for (int i = 0; i < 26; i++) {
            double u = i / 26.0, size = i % 3 == 1 ? 1.2 : i % 3 == 0 ? 1 : .6, r = size * .5 + u * .9 * Math.sqrt(size + .1);
            LavaWake.pieces(i * .9, 0, r, .22 * Math.pow(1 - u, 1.5), LavaWake.cell(r, 10), (x0, z0, x1, z1, much) -> n[0]++);
        }
        assertTrue(n[0] < 1500, n[0] + " pieces for one");
    }
}
