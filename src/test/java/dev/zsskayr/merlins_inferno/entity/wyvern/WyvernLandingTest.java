package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernLanding.*;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.Locale;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

class WyvernLandingTest {
    /** A meadow at 64 with a chasm of 25 blocks through it, and a pond. */
    private static final Ground MEADOW = new Ground() {
        public double top(double x, double z) { return Math.abs(x + .3 * z) < 5 ? 39 : 64; }
        public boolean bears(double x, double z) { return z < 20; }
    };
    private static void level(Spot spot) {
        assertNotNull(spot);
        for (int i = 0; i < 16; i++) assertEquals(64, MEADOW.top(spot.x() + 2.8 * Math.cos(i), spot.z() + 2.8 * Math.sin(i)), "" + spot);
        assertTrue(MEADOW.bears(spot.x(), spot.z()));
    }
    /** Called over a chasm, it comes down beside it, near whoever called and not on them, wherever it comes from and at whatever speed. */
    @Test void itDoesNotComeDownIntoTheChasm() {
        for (var kind : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT}) for (int from = 0; from < 8; from++) {
            double a = from * Math.PI / 4;
            double[] caller = {11, 64, 0};
            var sim = new FlightSim(kind, new Random(5)::nextDouble);
            sim.guided = true;
            sim.wind = new FlightAir(0, 0, 0);
            sim.leap(Vec.of(caller[0] + 13 * Math.cos(a), 74, 13 * Math.sin(a)), a, 16, 0);
            Spot spot = WyvernLanding.find(MEADOW, sim.p, caller, 64, 6, 1.3);
            level(spot);
            double seconds = 0;
            for (; seconds < 25 && sim.p[1] - spot.y() - 2 > 1.5; seconds += .05) {
                var in = WyvernLanding.over(sim, spot, 2, Vec.yawOf(sim.axes()[2]));
                for (int i = 0; i < 3; i++) sim.step(in, .05 / 3);
            }
            double off = Math.hypot(sim.p[0] - spot.x(), sim.p[2] - spot.z());
            System.out.printf(Locale.ROOT, "from %3.0f deg: down in %.1f s, %.1f m from the spot, %.1f m from the caller%n", Math.toDegrees(a), seconds, off, Math.hypot(sim.p[0] - caller[0], sim.p[2] - caller[2]));
            assertTrue(seconds < 6 && off < 3.2, seconds + " " + off);
            assertEquals(64, MEADOW.top(sim.p[0], sim.p[2]));
        }
    }
    /** Whoever calls it does not stand there waiting: seen from afar it comes straight in, brakes over its spot and sets down softly. */
    @Test void itIsDownInAMoment() {
        double[][] all = {{70, 30, 30, 6.5}, {40, 25, 20, 5}, {15, 10, 5, 2}, {10, 60, 25, 6.5}, {25, 12, 28, 5.5}};
        for (var kind : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT}) for (double[] from : all) for (int way = 0; way < 6; way++) {
            var sim = new FlightSim(kind, new Random(5 + way)::nextDouble);
            sim.guided = true;
            sim.wind = new FlightAir(0, 0, 0);
            sim.leap(Vec.of(0, 64 + from[1], from[0]), way * Math.PI / 3, from[2], 0);
            Spot spot = WyvernLanding.find(PLAIN, sim.p, new double[]{0, 64, 0}, 64, 6, 1.3);
            double seconds = 0;
            for (; seconds < 25; seconds += .05) {
                sim.most = 45;
                var in = WyvernLanding.over(sim, spot, 2, Vec.yawOf(sim.axes()[2]));
                for (int i = 0; i < 3; i++) sim.step(in, .05 / 3);
                sim.p[1] = Math.max(sim.p[1], 66);
                if (sim.hover > .6 && sim.p[1] < 67.8 && in.lift() <= 0) break;
            }
            String said = kind + " from " + from[0] + " m, way " + way + ": " + seconds + " s, sinking " + -sim.v[1];
            assertTrue(seconds < from[3], said);
            assertTrue(-sim.v[1] < 7, said);
            assertTrue(Math.hypot(sim.p[0] - spot.x(), sim.p[2] - spot.z()) < 3.5, said);
        }
    }
    private static final Ground PLAIN = new Ground() {
        public double top(double x, double z) { return 64; }
        public boolean bears(double x, double z) { return true; }
    };
    /** At the bottom of a shaft of 25 m, 11 m wide, it goes up over the edge, and comes down beside it and not in it again. */
    @Test void itComesUpOutOfAHole() {
        VoxelShape[] walls = {box(-60, 0, -60, 60, 39, 60), box(-60, 39, -60, -5.5, 64, 60), box(5.5, 39, -60, 60, 64, 60), box(-5.5, 39, -60, 5.5, 64, -5.5), box(-5.5, 39, 5.5, 5.5, 64, 60)};
        for (var kind : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.BOREAL}) for (int way = 0; way < 4; way++) {
            var sim = new FlightSim(kind, new Random(5)::nextDouble);
            sim.guided = true;
            sim.wind = new FlightAir(0, 0, 0);
            sim.leap(Vec.of(2, 42, -1), way * Math.PI / 2, 1.5, 8);
            double seconds = 0;
            for (; seconds < 20 && sim.p[1] < 67; seconds += .05) {
                var in = WyvernLanding.climb(sim, Vec.yawOf(sim.axes()[2]));
                for (int i = 0; i < 3; i++) {
                    double[] before = sim.p;
                    sim.step(in, .05 / 3);
                    FlightRoom.slide(sim, before, .05 / 3, 1.3, in2 -> java.util.Arrays.stream(walls).filter(w -> w.bounds().inflate(1).intersects(in2)).toList());
                }
            }
            assertTrue(seconds < 5, kind + " " + seconds + " s, " + sim.p[1]);
            Ground land = new Ground() {
                public double top(double x, double z) { return Math.max(Math.abs(x), Math.abs(z)) < 5.5 ? 39 : 64; }
                public boolean bears(double x, double z) { return true; }
            };
            Spot spot = WyvernLanding.find(land, sim.p, new double[]{12, 64, 0}, 64, 6, 1.3);
            assertEquals(64, spot.y());
        }
    }
    /** In a dip only a few blocks deep it does not come down again under whoever called. */
    @Test void aLevelPlaceIsBetterThanANearerLowerOne() {
        Ground dip = new Ground() {
            public double top(double x, double z) { return Math.hypot(x, z) < 8 ? 59 : 64; }
            public boolean bears(double x, double z) { return true; }
        };
        assertEquals(64, WyvernLanding.find(dip, new double[]{0, 70, 0}, new double[]{11, 64, 0}, 64, 6, 1.3).y());
    }
    private static VoxelShape box(double x0, double y0, double z0, double x1, double y1, double z1) { return Shapes.create(new AABB(x0, y0, z0, x1, y1, z1)); }
    @Test void withNoLevelGroundThereIsNone() {
        assertNull(WyvernLanding.find(new Ground() {
            public double top(double x, double z) { return 64 + 6 * Math.sin(x) * Math.sin(z); }
            public boolean bears(double x, double z) { return true; }
        }, new double[]{0, 80, 0}, new double[]{0, 64, 0}, 64, 6, 1.3));
    }
}
