package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** A wyvern beside a ridden one, as its rider sees it: what the server knows of the ridden one is what the rider's machine told it, in some ticks nothing and in others twice. */
class FlightCompanyTest {
    private record Seen(double ahead, double foremost, double hindmost) {}
    /** {@code uneven}: seconds a word of theirs may be late, or a tick of the server's; {@code ticks}: seconds the server takes for one. */
    private static Seen fly(double fast, double uneven, double ticks) {
        var chance = new Random(7);
        var sim = new FlightSim(fast > 70 ? FlightSpecies.TEMPEST : FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
        sim.guided = true;
        sim.recovery = WyvernTuning.GLIDE_REST;
        sim.wind = new FlightAir(0, 0, 0);
        sim.leap(Vec.of(17, 150, 12), 0, fast, 0);
        var escort = new FlightEscort();
        var track = new FlightTrack();
        double[] p = {0, 150, 0}, v = {0, 0, -fast}, at = p;
        Deque<double[][]> up = new ArrayDeque<>();
        Deque<FlightState> down = new ArrayDeque<>();
        Deque<Double> heard = new ArrayDeque<>();
        double due = 0, mean = 0, most = -1e9, least = 1e9;
        int n = 0;
        for (int tick = 0; tick < 1600; tick++) {
            double now = tick * .05 + .02;
            while (due < now) {
                double start = due;
                due += Math.max(ticks, .05) + (chance.nextDouble() - .5) * uneven;
                double[] told = null;
                while (!up.isEmpty() && up.peek()[1][0] <= start) told = up.poll()[0];
                if (told != null) at = told;
                var in = escort.steer(sim, at, v, 0, java.util.List.of(), 0, 17, .1, (x, z) -> 0, false, .05);
                for (int i = 0; i < 3; i++) {
                    double breath = sim.stamina;
                    sim.step(in, .05 / 3);
                    escort.hold(sim, breath, .05 / 3);
                }
                down.add(sim.state());
                heard.add(start + .01);
            }
            while (!heard.isEmpty() && heard.peek() <= now) {
                heard.poll();
                track.receive(down.poll());
            }
            p = Vec.mad(p, v, .05);
            up.add(new double[][]{p, {now + chance.nextDouble() * uneven}});
            track.tick(true, s -> {});
            if (track.now() == null || tick < 500) continue;
            double ahead = p[2] - track.now().p[2];
            mean += ahead;
            n++;
            most = Math.max(most, ahead);
            least = Math.min(least, ahead);
        }
        return new Seen(mean / n, most, least);
    }
    @Test void itIsNotAheadOfThem() {
        for (double fast : new double[]{28, 50, 80}) for (double uneven : new double[]{0, .02, .05}) for (double ticks : new double[]{.05, .06, .08}) {
            Seen seen = fly(fast, uneven, ticks);
            System.out.printf(Locale.ROOT, "%2.0f m/s, uneven by %.2f s, a tick in %.2f s: %+5.1f m ahead, from %+5.1f to %+5.1f m%n", fast, uneven, ticks, seen.ahead, seen.hindmost, seen.foremost);
            if (fast > 70 && ticks > .06) continue; // more than any of them can fly in so few ticks
            assertTrue(seen.ahead < 1 && seen.foremost < fast * .13 && seen.hindmost > -20, fast + " m/s, " + uneven + ", " + ticks + ": " + seen);
        }
    }
}
