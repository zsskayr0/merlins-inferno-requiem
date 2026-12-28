package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernWingsTest.World;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.NestTrees;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** From the round down on an animal in each glade and home to bed with it, through the blocks of every nest; and the hunt for a thief on open ground. */
class NestHuntTest {
    private static final double GROWN = 1.6, UP = WyvernWingsTest.UP;
    private static WyvernSpecies species(Kind kind) { return WyvernSpecies.valueOf(kind.name()); }

    @Test void theyBringFoodHome() {
        var all = IntStream.range(0, 12).parallel().mapToObj(i -> hunt(Kind.values()[i / 3], i % 3)).toList();
        List<String> wrong = new ArrayList<>();
        for (String[] one : all) {
            System.out.println(one[0]);
            if (!one[1].isEmpty()) wrong.add(one[1]);
        }
        assertEquals(List.of(), wrong);
    }
    private static boolean clear(World w, double[] from, double[] to) {
        double[] way = Vec.mad(to, from, -1);
        int n = (int) Math.ceil(Vec.len(way) * 1.5);
        for (int i = 1; i < n; i++) {
            double[] at = Vec.mad(from, way, i / (double) n);
            if (w.solid((int) Math.floor(at[0]), (int) Math.floor(at[1]), (int) Math.floor(at[2]))) return false;
        }
        return true;
    }
    private static String[] hunt(Kind kind, int size) {
        World w = World.of(kind, size);
        NestPlan plan = w.plan();
        WyvernSpecies species = species(kind);
        StringBuilder said = new StringBuilder(kind + " " + size + ":"), wrong = new StringBuilder();
        List<double[]> glades = NestTrees.glades(w.fit());
        if (glades.isEmpty()) wrong.append(said).append(" no glade at all");
        double reach = (species.neckAhead() + species.reach()) * GROWN;
        int n = 0, landed = 0, missed = 0;
        for (double[] glade : glades) {
            var home = plan.homes.get(n++ % plan.homes.size());
            double y = w.top(glade[0], 330, glade[1]);
            double[] prey = Vec.of(glade[0], y, glade[1]);
            var sim = WyvernWingsTest.sim(w, n);
            double[] from = plan.at(n * 37.0), on = plan.at(n * 37.0 + 1);
            sim.leap(from, Vec.yawOf(Vec.unit(Vec.mad(on, from, -1))), 12, 2);
            double t = 0, met = 0, breath = sim.stamina;
            boolean has = false;
            var aim = new NestSwoop.Aim();
            int held = 0;
            WyvernWings.Ground ground = (x, z) -> w.top(x, 330, z);
            for (; t < 60 && !has; t += .05) {
                sim.most = WyvernHunt.FASTEST;
                if (ground.top(sim.p[0], sim.p[2]) > sim.p[1] + 2) WyvernWingsTest.tick(w, sim, WyvernWings.climbs(sim, Vec.yawOf(sim.axes()[2])), GROWN);
                else if (t > NestErrand.LANDS / 20.0 || held > NestErrand.HELD) {
                    WyvernWingsTest.tick(w, sim, WyvernWings.settles(sim, prey, UP * GROWN, ground), GROWN);
                    // on its feet beside it, from where it walks
                    has = Math.hypot(sim.p[0] - prey[0], sim.p[2] - prey[2]) < 12 && sim.p[1] - w.top(sim.p[0], sim.p[1], sim.p[2]) < UP * GROWN + 3.5 && Math.abs(sim.p[1] - UP * GROWN - prey[1]) < 5;
                    if (has) landed++;
                } else if (aim.ready(sim, prey, reach) && clear(w, sim.p, Vec.mad(prey, Vec.of(0, UP * GROWN + .5, 0), 1))) {
                    held++;
                    for (int i = 0; i < 3; i++) {
                        double[] before = sim.p;
                        double low = w.top(sim.p[0], sim.p[1], sim.p[2]) + UP * GROWN;
                        WyvernHunt.stoop(sim, prey, Vec.of(0, 0, 0), low, UP * GROWN, species, GROWN, .05 / 3);
                        double[] want = sim.p;
                        FlightRoom.slide(sim, before, .05 / 3, GROWN, w::solids);
                        if (Vec.len(Vec.mad(want, sim.p, -1)) > .01) met++;
                    }
                    double[] jaws = Vec.mad(sim.p, sim.axes()[2], reach);
                    has = Math.hypot(jaws[0] - prey[0], jaws[2] - prey[2]) < 3 && Math.abs(jaws[1] - prey[1]) < 5;
                } else WyvernWingsTest.tick(w, sim, NestSwoop.Aim.up(sim, prey, reach, ground), GROWN);
            }
            String who = kind + " " + size + " glade " + n + ": ";
            if (!has) {
                said.append(" never");
                missed++;
                continue;
            }
            double took = t;
            double[] gate = home.way().getLast(), his = home.his();
            for (; t < took + 60 && !(Vec.len(Vec.mad(gate, sim.p, -1)) < 4); t += .05) {
                sim.most = Double.MAX_VALUE;
                boolean covered = ground.top(sim.p[0], sim.p[2]) > sim.p[1] + 2;
                WyvernWingsTest.tick(w, sim, covered ? WyvernWings.climbs(sim, Vec.yawOf(sim.axes()[2])) : WyvernWings.comes(sim, gate, ground), GROWN);
            }
            if (t >= took + 60) {
                wrong.append(who).append("does not find home, " + Arrays.toString(sim.p) + " of " + Arrays.toString(gate) + "\n");
                continue;
            }
            var in = new WyvernWings.Thread(home.way(), his);
            double came = t;
            for (; t < came + 60 && !in.over(sim); t += .05) WyvernWingsTest.tick(w, sim, in.fly(sim), GROWN);
            if (!in.over(sim)) wrong.append(who).append("not over its bed\n");
            said.append(String.format(Locale.ROOT, " %.0f+%.0f s", took, t - took));
            if (breath - sim.stamina > sim.capacity * .85) wrong.append(who).append("out of breath: " + (breath - sim.stamina) + " of " + sim.capacity + "\n");
            if (met > 3 * 60) wrong.append(who).append("scraped along something for " + met + "\n");
        }
        if (missed * 3 > glades.size()) wrong.append(kind).append(" ").append(size).append(": ").append(missed).append(" of ").append(glades.size()).append(" glades out of its reach\n");
        said.append("; ").append(landed).append(" of them on its feet");
        return new String[]{said.toString(), wrong.toString()};
    }

    // ---- the thief

    private record Ran(int blows, int swoops, int atOnce, double shut, double off) {}
    /** Four of them after one who runs for a minute at {@code pace}; who turns aside, does so as one of them is about to be there. */
    private static Ran run(Kind kind, double pace, boolean aside) {
        WyvernSpecies species = species(kind);
        double reach = (species.neckAhead() + species.reach()) * GROWN;
        int all = 4, blows = 0, swoops = 0, most = 0, ahead = 0, ticks = 0;
        var chase = new NestChase();
        FlightSim[] sims = new FlightSim[all];
        NestSwoop.Aim[] aims = new NestSwoop.Aim[all];
        int[] bitten = new int[all];
        for (int i = 0; i < all; i++) {
            sims[i] = new FlightSim(WyvernWingsTest.WINGS.get(kind), new Random(i)::nextDouble);
            sims[i].guided = true;
            sims[i].wind = new FlightAir(0, 0, 0);
            sims[i].leap(Vec.of(i * 20 - 30, 90, 60), 0, 12, 2);
            aims[i] = new NestSwoop.Aim();
        }
        double[] who = Vec.of(0, 65, 0), way = Vec.of(0, 0, -1);
        double turned = -9, worst = 0;
        WyvernWings.Ground ground = (x, z) -> 65;
        for (double t = 0; t < 60; t += .05) {
            boolean near = false;
            for (int i = 0; i < all; i++) near |= aims[i].held();
            if (aside && near && t - turned > 1.5) {
                way = Vec.of(way[2], 0, -way[0]);
                turned = t;
            }
            double[] goes = Vec.scale(way, pace);
            who = Vec.mad(who, goes, .05);
            if (ticks++ % 10 == 0) chase.moved(who, .5);
            int down = 0;
            for (int i = 0; i < all; i++) {
                FlightSim sim = sims[i];
                sim.stamina = sim.capacity;
                if (bitten[i] > 0) bitten[i]--;
                if (bitten[i] == WyvernHunt.BITES - 7) {
                    swoops++;
                    chase.done(t);
                    double[] jaws = Vec.mad(Vec.mad(sim.p, sim.axes()[1], (species.neckUp(true) - .05) * GROWN), sim.axes()[2], reach + .1 * GROWN);
                    double off = Math.hypot(Math.max(0, Math.hypot(jaws[0] - who[0], jaws[2] - who[2]) - .3), Math.max(0, Math.max(jaws[1] - who[1] - 1.8, who[1] - jaws[1])));
                    if (off < NestSwoop.narrow(species)) blows++;
                    if (!aside) worst = Math.max(worst, off);
                }
                if (WyvernHunt.climbs(bitten[i])) {
                    aims[i].off();
                    WyvernWingsTest.tick(null, sim, WyvernHunt.over(sim, who, true, false), GROWN);
                    continue;
                }
                if (chase.turn(i, all, t) && !chase.cries(t)) {
                    if (aims[i].ready(sim, who, reach)) {
                        down++;
                        for (int k = 0; k < 3; k++) {
                            double[][] to = aims[i].at(sim, who, goes, reach, t, k / 60.0, true);
                            WyvernHunt.stoop(sim, to[0], to[1], 65 + UP * GROWN, UP * GROWN, species, GROWN, .05 / 3);
                            if (bitten[i] == 0 && NestSwoop.Aim.shuts(sim, to[0], 65 + UP * GROWN, UP * GROWN, reach)) bitten[i] = WyvernHunt.BITES;
                        }
                    } else WyvernWingsTest.tick(null, sim, NestSwoop.Aim.up(sim, who, reach, ground), GROWN);
                    continue;
                }
                aims[i].off();
                NestChase.Part part = NestChase.part(i);
                WyvernWingsTest.tick(null, sim, switch (part) {
                    case HEELS -> WyvernWings.crosses(sim, chase.place(part, who), 12, ground);
                    case HEADS -> WyvernWings.bars(sim, chase.place(part, who), who, ground);
                    case ROUND -> WyvernWings.crosses(sim, WyvernWings.about(sim, who, NestChase.WIDE, NestChase.HIGH, 14), 14, ground);
                }, GROWN);
                if (part == NestChase.Part.HEADS && t > 15 && Vec.dot(Vec.mad(sim.p, who, -1), chase.way()) > 8) ahead++;
            }
            most = Math.max(most, down);
        }
        return new Ran(blows, swoops, most, ahead / (45 * 20.0), worst);
    }

    @Test void aThiefIsHuntedByAllAndStruckByOneAtATime() {
        List<String> wrong = new ArrayList<>();
        for (Kind kind : Kind.values()) for (double pace : new double[]{0, 5.6, 10}) {
            Ran on = run(kind, pace, false), off = pace == 0 ? null : run(kind, pace, true);
            System.out.println(kind + " " + pace + " m/s: straight on " + on + ", turning aside " + off);
            if (on.atOnce > 1) wrong.add(kind + " " + pace + ": " + on.atOnce + " at once");
            if (on.swoops < 6 || on.swoops > 20) wrong.add(kind + " " + pace + ": " + on.swoops + " came down in a minute");
            if (on.blows < on.swoops * .7) wrong.add(kind + " " + pace + ": only " + on.blows + " of " + on.swoops + " got one who runs straight on");
            if (off != null && off.blows > off.swoops * .4) wrong.add(kind + " " + pace + ": " + off.blows + " of " + off.swoops + " got one who turned aside");
        }
        assertEquals(List.of(), wrong);
    }
    @Test void eachHasItsPartAndItsTurn() {
        var chase = new NestChase();
        assertEquals(List.of(NestChase.Part.HEELS, NestChase.Part.HEADS, NestChase.Part.ROUND, NestChase.Part.ROUND), IntStream.range(0, 4).mapToObj(NestChase::part).toList());
        for (int i = 0; i < 8; i++) chase.moved(Vec.of(3 * i, 65, 0), .5);
        assertTrue(chase.place(NestChase.Part.HEADS, Vec.of(24, 65, 0))[0] > 45, "before them");
        assertTrue(chase.place(NestChase.Part.HEELS, Vec.of(24, 65, 0))[0] < 10, "behind them");
        assertTrue(chase.turn(7, 3, 10));
        assertTrue(chase.cry());
        assertFalse(chase.cry());
        assertFalse(chase.turn(8, 3, 10.1));
        chase.done(12);
        assertFalse(chase.turn(8, 3, 13));
        assertFalse(chase.turn(7, 3, 15), "another first");
        assertTrue(chase.turn(8, 3, 15));
        assertFalse(chase.turn(9, 3, 20));
        assertTrue(chase.turn(9, 3, 15 + NestChase.MOST + .1 + NestChase.GAP + .1) || chase.turn(9, 3, 40), "one that cannot get at them gives it up");
    }
    @Test void whoGivesItBackIsForgiven() {
        var one = new NestAlarm();
        one.wronged(true);
        one.appeased();
        assertEquals(NestAlarm.Stage.WARNED, one.stage());
        assertFalse(one.thief());
        one.wronged(true);
        one.robbed();
        assertEquals(NestAlarm.Stage.FOE, one.stage(), "struck out of their arms it is not given back");
        one.tick(.5, 60, 100, true, 4);
        assertEquals(NestAlarm.Stage.CALM, one.stage(), "and they are let go sooner without it");
    }
}
