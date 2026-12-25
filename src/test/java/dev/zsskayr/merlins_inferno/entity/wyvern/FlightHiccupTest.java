package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** A wyvern at its owner's side, as the owner sees it, while the server holds its breath now and then and makes up for it after. */
class FlightHiccupTest {
    private record Seen(double worst, double furthest) {}
    /** {@code fast}: blocks a second; {@code turn}: the most they turn, degrees a second; {@code stall}: seconds of silence, every seven. The worst is how fast it moves against them. */
    private static Seen fly(double fast, double turn, double stall) {
        var sim = new FlightSim(FlightSpecies.SOLSTICE, new Random(5)::nextDouble);
        sim.guided = true;
        sim.recovery = WyvernTuning.GLIDE_REST;
        sim.wind = new FlightAir(0, 0, 0);
        sim.leap(Vec.of(0, 150, 12), -Math.PI / 2, fast, 0);
        var escort = new FlightEscort();
        var track = new FlightTrack();
        double[] p = {0, 150, 0}, v = {fast, 0, 0}, at = p, going = v, was = null;
        Deque<double[][]> up = new ArrayDeque<>();
        Deque<FlightState> down = new ArrayDeque<>();
        Deque<Double> heard = new ArrayDeque<>();
        double due = 0, free = 0, next = 20, worst = 0, furthest = 0;
        for (int tick = 0; tick < 1200; tick++) {
            double now = tick * .05 + .02;
            while (Math.max(due, free) < now) { // the server's ticks, begun late when the last one took long
                double start = Math.max(due, free), took = .015;
                if (stall > 0 && start > next) {
                    took += stall;
                    next = start + 7;
                }
                due += .05;
                free = start + took;
                while (!up.isEmpty() && up.peek()[2][0] <= start) {
                    double[][] told = up.poll();
                    at = told[0];
                    going = told[1];
                }
                var in = escort.steer(sim, at, going, 0, java.util.List.of(), 0, 10, .1, (x, z) -> 0, false, .05);
                for (int i = 0; i < 3; i++) {
                    double breath = sim.stamina;
                    sim.step(in, .05 / 3);
                    escort.hold(sim, breath, .05 / 3);
                }
                down.add(sim.state());
                heard.add(free);
            }
            while (!heard.isEmpty() && heard.peek() <= now) {
                heard.poll();
                track.receive(down.poll());
            }
            double by = Math.toRadians(turn) * Math.sin(tick * .02) * .05;
            v = Vec.of(v[0] * Math.cos(by) - v[2] * Math.sin(by), 0, v[0] * Math.sin(by) + v[2] * Math.cos(by));
            p = Vec.mad(p, v, .05);
            up.add(new double[][]{p, v, {now}});
            track.tick(true, s -> {});
            if (track.now() == null) continue;
            double[] beside = Vec.mad(track.now().p, p, -1);
            if (tick > 300) {
                worst = Math.max(worst, Vec.len(Vec.mad(beside, was, -1)) / .05);
                furthest = Math.max(furthest, Vec.len(beside));
            }
            was = beside;
        }
        return new Seen(worst, furthest);
    }

    @Test void itNeverStandsStillInTheAir() {
        for (double fast : new double[]{34, 49}) for (double stall : new double[]{0, .15, .3, .45, .7}) {
            Seen seen = fly(fast, 0, stall);
            System.out.printf("%2.0f m/s, the server silent for %.2f s: at most %4.1f m/s against them, %4.1f m away%n", fast, stall, seen.worst, seen.furthest);
            assertTrue(seen.worst < fast * .35, fast + " m/s, " + stall + " s: " + seen.worst);
            assertTrue(seen.furthest < 16, fast + " m/s, " + stall + " s: " + seen.furthest);
        }
    }
    @Test void norJumpsInATurn() {
        for (double fast : new double[]{34, 49}) {
            double calm = fly(fast, 40, 0).worst;
            for (double stall : new double[]{.15, .3, .45, .7}) {
                Seen seen = fly(fast, 40, stall);
                System.out.printf("%2.0f m/s in a turn, the server silent for %.2f s: at most %4.1f m/s against them, %4.1f m/s if never%n", fast, stall, seen.worst, calm);
                assertTrue(seen.worst < calm + fast * .5, fast + " m/s, " + stall + " s: " + seen.worst + ", without " + calm);
            }
        }
    }
}
