package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.*;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.*;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.NestTrees;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.*;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.util.*;
import java.util.stream.IntStream;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/** The watch of every kind and size of nest, flown with the real wings through the blocks of the real nest: out of each bed, once round and more, and back into it. */
class WyvernWingsTest {
    static final Map<Kind, FlightSpecies> WINGS = Map.of(Kind.SOLSTICE, FlightSpecies.SOLSTICE, Kind.TEMPEST, FlightSpecies.TEMPEST, Kind.VERDANT, FlightSpecies.VERDANT, Kind.BOREAL, FlightSpecies.BOREAL);
    static final double UP = WyvernTuning.CORE_UP;

    /** A nest on even land, as blocks. */
    record World(NestSite site, NestPlan plan, NestLand land, NestFit fit) {
        static World of(Kind kind, int size) {
            NestSite site = new NestSite(kind, size, 3, 0, 60, 0, 1);
            NestLand land = WildNests.grow(kind, size, 3, NestTrees::tree);
            NestFit fit = new NestFit(site, land, (x, z) -> 65);
            return new World(site, new NestPlan(fit), land, fit);
        }
        /** The turn of the site is a quarter; the middle of its column stays where it is. */
        Stuff at(int x, int y, int z) { return land.get(z, y - site.y(), -x); }
        boolean solid(int x, int y, int z) { return at(x, y, z).full(); }
        double top(double x, double y, double z) {
            int i = (int) Math.floor(x), k = (int) Math.floor(z), j = (int) Math.floor(y);
            while (j >= site.y() && !solid(i, j, k) && at(i, j, k) != Stuff.LAVA) j--;
            return j + 1;
        }
        List<VoxelShape> solids(AABB in) {
            List<VoxelShape> out = new ArrayList<>();
            for (int x = (int) Math.floor(in.minX); x <= in.maxX; x++) for (int y = (int) Math.floor(in.minY); y <= in.maxY; y++) for (int z = (int) Math.floor(in.minZ); z <= in.maxZ; z++)
                if (solid(x, y, z)) out.add(Shapes.block().move(x, y, z));
            return out;
        }
    }
    static FlightSim sim(World w, long seed) {
        var sim = new FlightSim(WINGS.get(w.site.kind()), new Random(seed)::nextDouble);
        sim.guided = true;
        sim.wind = new FlightAir(0, 0, 0);
        return sim;
    }
    static boolean tick(World w, FlightSim sim, FlightInput in, double size) {
        boolean met = false;
        for (int i = 0; i < 3; i++) {
            double[] before = sim.p;
            sim.step(in, .05 / 3);
            if (w == null) continue;
            double[] want = sim.p;
            FlightRoom.slide(sim, before, .05 / 3, size, w::solids);
            met |= Vec.len(Vec.mad(want, sim.p, -1)) > .01;
        }
        return met;
    }

    @Test void theyKeepTheWatch() {
        var all = IntStream.range(0, 12).parallel().mapToObj(i -> watch(Kind.values()[i / 3], i % 3)).toList();
        List<String> wrong = new ArrayList<>();
        for (String[] one : all) {
            System.out.println(one[0]);
            if (!one[1].isEmpty()) wrong.add(one[1]);
        }
        assertEquals(List.of(), wrong);
    }
    private static String[] watch(Kind kind, int size) {
        World w = World.of(kind, size);
        NestPlan plan = w.plan;
        StringBuilder said = new StringBuilder(String.format(Locale.ROOT, "%s %d: a round of %.0f s", kind, size, plan.lap())), wrong = new StringBuilder();
        double grown = 1.6;
        for (var home : plan.homes) {
            String who = kind + " " + size + " bed " + plan.homes.indexOf(home) + ": ";
            if (home.way().size() < 2) {
                wrong.append(who).append("no way out. ");
                continue;
            }
            var sim = sim(w, plan.homes.indexOf(home));
            double[] his = home.his();
            sim.leap(Vec.of(his[0], his[1] + UP * grown, his[2]), home.yaw(), 1.5, 8);
            double t = 0, met = 0;
            var out = new WyvernWings.Thread(home.way(), null);
            for (; t < 60 && !out.over(sim); t += .05) {
                if (tick(w, sim, out.fly(sim), grown)) met++;
                sim.flare = 0;
            }
            if (!out.over(sim)) {
                wrong.append(who).append("never out, at " + Arrays.toString(sim.p) + " of " + Arrays.toString(home.way().getLast()));
                continue;
            }
            double left = t, breath = sim.stamina, worst = 0, off = 0;
            int n = 0, brushed = 0;
            double ahead = 0, high = 0;
            for (; t < left + 14 + 2 * plan.lap(); t += .05) {
                double[] at = plan.at(plan.share(3, 0, t)), next = plan.at(plan.share(3, 0, t + 1));
                sim.most = Double.MAX_VALUE;
                if (tick(w, sim, WyvernWings.keeps(sim, at, next, plan.pace, (x, z) -> w.top(x, 330, z)), grown)) {
                    brushed++;
                    if (t > left + 14) wrong.append(who).append("met something on its round at " + Arrays.toString(sim.p) + "\n");
                }
                if (t < left + 14 + plan.lap()) continue;
                double d = Vec.len(Vec.mad(at, sim.p, -1));
                worst = Math.max(worst, d);
                off += d;
                double[] go = Vec.unit(Vec.mad(next, at, -1));
                ahead += Vec.dot(Vec.mad(sim.p, at, -1), go);
                high += sim.p[1] - at[1];
                n++;
            }
            if (brushed > 20) wrong.append(who).append("brushed something for " + brushed + " ticks\n");
            double spent = breath - sim.stamina;
            // down again
            double[] gate = home.way().getLast();
            double back = t;
            for (; t < back + 60 && !(Vec.len(Vec.mad(gate, sim.p, -1)) < 4); t += .05) {
                sim.most = Double.MAX_VALUE;
                tick(w, sim, WyvernWings.comes(sim, gate, (x, z) -> w.top(x, 330, z)), grown);
            }
            if (t >= back + 60) {
                wrong.append(who).append("does not find back, " + Arrays.toString(sim.p) + " v " + Arrays.toString(sim.v) + " hover " + sim.hover + " from " + Arrays.toString(gate) + "; under it " + w.top(gate[0], 330, gate[2]) + ". ");
                continue;
            }
            var in = new WyvernWings.Thread(home.way(), his);
            double came = t;
            for (; t < came + 60 && !in.over(sim); t += .05) if (tick(w, sim, in.fly(sim), grown)) met++;
            boolean down = false;
            var spot = new WyvernLanding.Spot(his[0], his[1], his[2]);
            for (double over = t + 20; t < over && !down; t += .05) {
                sim.most = Double.MAX_VALUE;
                if (tick(w, sim, WyvernLanding.over(sim, spot, UP * grown, home.yaw()), grown)) met++;
                down = sim.hover > .6 && sim.p[1] - w.top(sim.p[0], sim.p[1], sim.p[2]) < UP * grown + 1.8;
            }
            double from = Math.hypot(sim.p[0] - his[0], sim.p[2] - his[2]);
            if (!down || from > 4) wrong.append(who).append("not down in its bed, " + from + " m from its place " + Arrays.toString(sim.p) + Arrays.toString(his));
            said.append(String.format(Locale.ROOT, "%n   out in %.0f s, off its place %.0f m (ahead %.0f, over %.0f), at worst %.0f; %.0f breath; back in %.0f s, %.1f m off; %.1f s along walls", left, off / n, ahead / n, high / n, worst, spent, t - back, from, met * .05));
            if (worst > 30) wrong.append(who).append("strays by " + worst);
        }
        return new String[]{said.toString(), wrong.toString()};
    }
    /** Somebody is always up, never more than there are to be, and whoever takes over finds the other at his own place. */
    @Test void theyRelieveOneAnother() {
        NestPlan plan = World.of(Kind.TEMPEST, 0).plan;
        for (int all : new int[]{1, 2, 3, 4, 6}) {
            int most = 0, least = 9;
            for (double t = 1e6; t < 1e6 + 900; t += .5) {
                int up = 0;
                for (int i = 0; i < all; i++) if (plan.up(all, i, t)) up++;
                most = Math.max(most, up);
                least = Math.min(least, up);
                for (int i = 0; i < all; i++) for (int j = i + 1; j < all; j++) if (plan.up(all, i, t) && plan.up(all, j, t) && !plan.besides(all, i, t) && !plan.besides(all, j, t)) {
                    double d = Vec.len(Vec.mad(plan.at(plan.share(all, i, t)), plan.at(plan.share(all, j, t)), -1));
                    assertTrue(d > 40, all + ": only " + d + " m apart");
                }
            }
            assertEquals(all == 1 ? 0 : NestPlan.guards(all), least, "of " + all);
            assertTrue(most <= NestPlan.guards(all) + 1, "of " + all + ": " + most);
        }
    }
}
