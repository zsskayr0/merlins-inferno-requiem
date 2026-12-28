package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands.Keys;
import java.util.Arrays;

/**
 * A wyvern finding its own way to a place. It sees no further than the land that is there to be seen, so it has no route:
 * it keeps its height over the ground, goes round what is narrow, over what is wide, and comes back to its height after.
 * It only holds the reins (FlightHands); how it flies is the flight's own.
 */
public final class FlightJourney {
    /** The land from above. */
    public interface Land {
        /** The top of what stands there, leaves and water included. NaN where it is not known, minus infinity over nothing at all. */
        double top(double x, double z);
        /** Whether it is dry and firm enough to stand on. */
        boolean bears(double x, double z);
    }
    /** How high over the ground it can be sent, in blocks, from just over the trees to above the clouds; the steps between, and what it is unless told. */
    public static final int LOWEST = 20, HIGHEST = 450, STEP = 5, USUAL = 45;
    /** What it does not go under when it is hurt. */
    private static final double SAFE = 90;
    /** Under this height over the ground it is not hurried past that speed: it could not come over a cliff it only sees when it is there. */
    private static final double LOW = 90, SAFELY = 60, SLOWLY = 30;
    /** The most it goes at: about the place, or low where little of the land ahead is there to be seen, no faster than there is room for. */
    public double most() {
        double most = stage != Stage.WAY || blind && height < LOW ? SLOWLY : height < LOW ? SAFELY : Double.MAX_VALUE;
        if (!together() || stage == Stage.LAND) return most;
        // the one on the outside of a bend has further to go, and still has to keep up; and who has fallen behind is waited for
        double all = Math.min(most, SPARES * (hurried && !climbing && Math.max(blocked, rise) < .1 ? sprint : cruise));
        if (!Double.isNaN(agreed)) all = Math.min(all, agreed);
        double round = Math.min(all, SLOWLY) / (1 + BESIDE / WIDER);
        // nor does it come upon the place faster than they can slow down
        all = stage == Stage.CIRCLE ? round : Math.min(all - bend * BESIDE, round + .2 * Math.max(0, away - WIDER - NEARS));
        return Math.max(SLOWEST, all * (1 - .3 * clamp((strung - 50) / 60, 0, 1)));
    }
    /** How far the land has to be there for it not to be blind. */
    private static final double SEEN = 150;
    /** The most it goes at on its way at that height, with the land there so far around it. */
    public static double most(double height, double seen) { return height >= LOW ? Double.MAX_VALUE : seen < SEEN - STRIDE ? SLOWLY : SAFELY; }
    public enum Stage { WAY, CIRCLE, LAND }
    /** What it asks of the flight: the keys and the view of a rider who knew the way. */
    public record Reins(Keys keys, double yaw, double pitch) {}

    /** How far it looks, how close together, and how far to each side its wings and a mistake reach. */
    private static final double SIGHT = 190, STRIDE = 5, SPAN = 9;
    /** What it leaves between itself and whatever it goes over. */
    private static final double MARGIN = 13, ENOUGH = 11;
    /** The ways it weighs, to each side of the straight one, and how far apart they are. */
    private static final int WAYS = 11;
    private static final double APART = .14;
    /** Rise over run it plans a climb with, and the one past which it has to climb before it goes on. */
    private static final double EASY = .36, STEEP = .5;
    /** What a block of climbing is worth in blocks of way. */
    private static final double CLIMB = 1.7;
    /** Seconds without coming nearer before it stops looking for a way round and goes over. */
    private static final double PATIENCE = 14;
    /** How far out it goes round the place, and seconds between two looks at the land. */
    public static final double RING = 36;
    /** With others at its side: the ring that is wide enough for them, how far out they fly, the share of the slowest one's speed it goes at, and never slower than that. */
    private static final double WIDER = 60, BESIDE = 17, SPARES = .95, SLOWEST = 18;
    /** How fast it turns with them, radians a second, on the way and about the place. It takes such a bend up little by little; with something in the way it turns as it can. */
    private static final double GENTLY = .28, ROUND = .55, GATHERS = .35;
    /** How far outside of that ring it begins to bend into it. */
    private static final double NEARS = 32;
    private static final double EVERY = .2;
    /** From how far off it picks where it comes down, how high over what is on the way there it hangs, and seconds of finding no such place before that is said. */
    private static final double SEES = 100, HANGS = 5, NOWHERE = 5;
    /** It gets its breath back in the air (FlightBreath). The share at which it comes down for it after all, and the one it goes on with. */
    private static final double TIRED = .1;
    public static final double RESTED = .5;

    private final double x, z;
    private final Land land;
    private double height;
    private boolean landing, wounded;
    private Stage stage = Stage.WAY;
    private double off, course, level = Double.NaN, wait, nearest = Double.MAX_VALUE, vain, over = -1, round = 1;
    private boolean climbing, blind;
    private final FlightBreath breath = new FlightBreath();
    /** What the slowest of those who come along cruises and sprints at, and how far the last of them is behind; how fast it turns now, and to which side, how far off the place is, and to where it has turned. */
    private double cruise = Double.MAX_VALUE, sprint = Double.MAX_VALUE, strung, bend, turns, away = Double.MAX_VALUE, led = Double.NaN;
    private boolean hurried;
    /** The great one among them, or null: slow to gather way, the others go no faster than it does by now. */
    private FlightSpecies great;
    private double agreed = Double.NaN;
    /** How steeply it would have to climb if it went on as it is turned now. */
    private double blocked;
    /** The height it needs for what is ahead, whatever it was sent to keep. */
    private double must = Double.NEGATIVE_INFINITY;
    /** The way it is climbing for. */
    private double held;
    /** How steeply it has to go on to clear what is ahead. */
    private double rise;
    private double[] spot;
    /** Down for its breath on the way, not because it is there. */
    private boolean resting;
    private double sought;
    /** How high all that stands about the spot comes up. */
    private double rim = Double.NaN;

    public FlightJourney(double x, double z, double height, boolean landing, Land land) {
        this.x = x;
        this.z = z;
        this.height = height;
        this.landing = landing;
        this.land = land;
    }

    public Stage stage() { return stage; }
    public void height(double height) { this.height = height; }
    public void landing(boolean landing) { this.landing = landing; }
    /** Hurt, it keeps high and does not come down. */
    public void wounded(boolean wounded) { this.wounded = wounded; }
    /** Who comes along: the speeds the slowest of them cruises and sprints at, how far away the last one is, and the one of them that is slow to gather way, or null. */
    public void with(double cruise, double sprint, double strung, FlightSpecies great) {
        if (great == null) agreed = Double.NaN;
        this.great = great;
        this.cruise = cruise;
        this.sprint = sprint;
        this.strung = strung;
    }
    public void alone() { with(Double.MAX_VALUE, Double.MAX_VALUE, 0, null); }
    private boolean together() { return cruise < Double.MAX_VALUE; }
    private double ring() { return together() ? WIDER : RING; }
    /** Coming down, or down, only to get its breath back. */
    public boolean resting() { return resting; }
    /** It is there and is to land, but nothing about the place has room for it. */
    public boolean nowhere() { return sought > NOWHERE; }
    /** Off the ground again, from wherever it was. */
    public void again() {
        stage = Stage.WAY;
        spot = null;
        resting = climbing = false;
        level = Double.NaN;
        nearest = Double.MAX_VALUE;
        vain = off = wait = sought = 0;
        over = -1;
    }
    public double left(FlightSim sim) { return Math.hypot(x - sim.p[0], z - sim.p[2]); }
    /** The height it is keeping to, for whoever wants to know. */
    public double level() { return level; }
    /** It is on its way up something it could not go round. */
    public boolean climbing() { return climbing; }

    /** From high up it starts down well before it is there, when it is there that it lands. */
    private double over(double left) {
        return wounded ? Math.max(height, SAFE) : landing ? Math.min(height, USUAL + .22 * Math.max(0, left - RING - 40)) : height;
    }
    private static double toward(double dx, double dz) { return Math.atan2(-dx, -dz); }

    public Reins steer(FlightSim sim, boolean hurry, double dt) {
        if (Double.isNaN(level)) level = sim.p[1];
        double left = left(sim);
        hurried = hurry;
        away = left;
        if (great != null) agree(sim, dt);
        if (stage == Stage.WAY && left < ring() + (together() ? NEARS : 6)) {
            stage = Stage.CIRCLE;
            double[] f = sim.axes()[2];
            round = f[0] * (z - sim.p[2]) - f[2] * (x - sim.p[0]) > 0 ? 1 : -1;
            wait = 0;
        }
        if (stage == Stage.LAND && !resting && (wounded || !landing)) stage = Stage.CIRCLE;
        wait -= dt;
        boolean look = wait <= 0;
        if (look) wait = EVERY;
        if (stage == Stage.LAND) led = Double.NaN;
        if (stage == Stage.CIRCLE) {
            Reins reins = circle(sim, left, look, hurry);
            return new Reins(reins.keys(), bent(sim, reins.yaw(), ROUND, dt), reins.pitch());
        }
        if (stage == Stage.LAND) return land(sim);

        // there is no need to go round a place it can come straight down at
        if (look && landing && !wounded && !climbing && left < SEES && (spot = spot(x, z)) != null) {
            stage = land();
            return land(sim);
        }

        // ---- on the way
        if (left < nearest - 4) {
            nearest = left;
            vain = 0;
        } else vain += dt;
        if (vain > PATIENCE && over < 0) over = Math.max(0, nearest - 90);
        if (over >= 0 && left < over) over = -1;
        if (look) choose(sim, left);
        if (look && !climbing && left > 120 && sim.stamina < sim.capacity * TIRED) {
            // somewhere open a little further on; over the sea it has to go on until there is some
            for (double d = 70; d <= 130 && spot == null; d += 30) spot = spot(sim.p[0] - Math.sin(course) * d, sim.p[2] - Math.cos(course) * d);
            if (spot != null) {
                resting = true;
                stage = land();
                return land(sim);
            }
        }
        // what is still ahead of it while it comes round counts, not only what is on the way it has chosen
        if (look && together() && !Double.isNaN(led)) blocked = Math.abs(wrap(course - led)) > .1 ? look(sim, led, SIGHT).steep : 0;
        double pressed = Math.max(blocked, rise);
        double course = bent(sim, this.course, climbing || pressed > STEEP * .6 ? Double.MAX_VALUE : pressed > .1 ? ROUND : GENTLY, dt);
        // short of breath it glides, and leaves the climb to its height for later; not one it needs
        if (easy(sim) && !hurry && !climbing && rise < .1 && must < sim.p[1] + 1)
            return new Reins(keys(false, false, false), course, slope(sim, Math.max(must, Math.min(level, sim.p[1]))));
        double pitch = climbing ? .62 : Math.max(slope(sim), Math.min(.6, Math.atan(rise)));
        return new Reins(keys(true, hurry, false), course, pitch);
    }

    /** Little by little up to their speed, as the great one gets there: its cruise, its sprint, and what it makes of that in the end. */
    private void agree(FlightSim sim, double dt) {
        double goal = SPARES * (hurried ? sprint : cruise);
        if (Double.isNaN(agreed)) agreed = Math.max(sim.speed, great.glide());
        // on easy wings it is a little under what it is asked for; far under it, it was held up, and begins again from there
        if (sim.speed < agreed - 14) agreed -= dt * 6;
        else if (sim.speed > agreed - 7) agreed += dt * (agreed < great.cruise() * SPARES ? (great.cruise() - great.glide()) / great.bulk().reach() : agreed < great.sprint() * .97 ? 4
                : strung > 35 ? 0 : (great.bulk().top() - great.sprint()) / great.bulk().build());
        agreed = Math.max(great.glide(), Math.min(agreed, goal));
    }

    /** The way it has chosen, come round to no faster than those at its side can follow, unless something is in the way. */
    private double bent(FlightSim sim, double to, double rate, double dt) {
        bend = 0;
        if (!together()) {
            led = Double.NaN;
            turns = 0;
            return to;
        }
        if (Double.isNaN(led)) led = yawOf(sim.axes()[2]);
        double off = wrap(to - led);
        if (rate > ROUND) {
            bend = Math.min(Math.abs(off), ROUND);
            turns = clamp(off, -ROUND, ROUND);
            return led = to;
        }
        double gathers = GATHERS * (stage == Stage.WAY && rate == ROUND ? 3 : 1);
        turns += clamp(clamp(off * 1.4, -rate, rate) - turns, -gathers * dt, gathers * dt);
        led = wrap(led + turns * dt);
        bend = Math.abs(turns);
        return led;
    }
    private static Keys keys(boolean ahead, boolean hurry, boolean brake) { return new Keys(ahead, brake, hurry && !brake, false, false, 0, false); }

    private boolean easy(FlightSim sim) { return breath.eases(sim.stamina / sim.capacity); }
    private double slope(FlightSim sim) { return slope(sim, level); }
    private static double slope(FlightSim sim, double level) { return clamp(Math.atan((level - sim.p[1]) / 38), -.3, .6); }

    // ---- choosing

    /** One way it could go: what stands along it, how high it would have to be, how steeply it would have to get there. */
    private record Way(double yaw, double known, double need, double steep, double base) {}

    /** The highest thing across its span there. */
    private double across(double px, double pz, double yaw) {
        double most = land.top(px, pz);
        if (Double.isNaN(most)) return most;
        // those at its side have to come through there too
        for (double out = SPAN; out <= (together() ? SPAN + BESIDE : SPAN); out += BESIDE / 2) for (double side = -out; side <= out; side += 2 * out) {
            double top = land.top(px + Math.cos(yaw) * side, pz - Math.sin(yaw) * side);
            if (top > most) most = top;
        }
        return most;
    }
    private Way look(FlightSim sim, double yaw, double reach) {
        double need = Double.NEGATIVE_INFINITY, steep = Double.NEGATIVE_INFINITY, known = 0;
        double[] tops = new double[(int) (SIGHT / STRIDE) + 1];
        int n = 0;
        for (double d = STRIDE; d <= reach; d += STRIDE) {
            double top = across(sim.p[0] - Math.sin(yaw) * d, sim.p[2] - Math.cos(yaw) * d, yaw);
            if (Double.isNaN(top)) break;
            known = d;
            if (top == Double.NEGATIVE_INFINITY) continue;
            if (d <= 120) tops[n++] = top;
            need = Math.max(need, top + MARGIN);
            steep = Math.max(steep, (top + ENOUGH - sim.p[1]) / Math.max(4, d - 10));
        }
        // what most of the ground there comes up to: a ravine does not take it down, nor a single tree up
        Arrays.sort(tops, 0, n);
        return new Way(yaw, known, need, steep, n == 0 ? Double.NaN : tops[(int) ((n - 1) * .7)]);
    }

    private void choose(FlightSim sim, double left) {
        double straight = toward(x - sim.p[0], z - sim.p[2]), reach = Math.min(SIGHT, Math.max(left, 40));
        if (climbing) {
            // it has made up its mind: up, until it can go straight on
            Way way = look(sim, held, reach);
            if (way.steep > STEEP * .8) {
                climb(sim, way);
                return;
            }
        }
        Way best = null;
        double least = Double.MAX_VALUE, chosen = 0, cruise = Math.max(sim.p[1], level);
        for (int i = -WAYS; i <= WAYS; i++) {
            if (over >= 0 && i != 0) continue;
            double aside = i * APART;
            Way way = look(sim, straight + aside, reach);
            double cost = reach * (1 / Math.max(.2, Math.cos(aside * .8)) - 1) // what it goes out of its way
                    + CLIMB * Math.max(0, way.need - cruise)
                    + (way.steep > STEEP ? 70 : 0)
                    + (way.known < 40 ? 60 : 0)
                    + 26 * Math.abs(aside - off) + (aside * off < 0 && Math.abs(off) > .2 ? 45 : 0); // and it does not change its mind for nothing
            if (cost < least) {
                least = cost;
                best = way;
                chosen = aside;
            }
        }
        off = chosen;
        course = best.yaw;
        blind = best.known < Math.min(reach, SEEN) - STRIDE;
        rise = best.steep < .06 ? -1 : best.steep;
        if (!Double.isNaN(best.base)) level = best.base + over(left);
        // seen from here, each thing ahead lifts it only as soon as it has to
        must = lift(sim, best.yaw, reach);
        level = Math.max(level, must);
        climbing = best.steep > STEEP;
        if (!climbing) return;
        // up it goes for the place itself, not for whatever it was trying last
        held = straight + clamp(off, -.4, .4);
        double going = wrap(yawOf(sim.axes()[2]) - held);
        if (Math.abs(going) > .1) round = Math.signum(going); // the way it is going already
        climb(sim, look(sim, held, reach));
    }
    /** Too steep to go straight at: it goes along it, climbing, on the side with more room, until it is high enough. */
    private void climb(FlightSim sim, Way way) {
        level = Math.max(level, way.need);
        double[] turns = {1.35 * round, -1.35 * round, Math.PI};
        for (double turn : turns) {
            Way side = look(sim, way.yaw + turn, 72);
            if (side.steep > STEEP && turn != Math.PI) continue;
            course = side.yaw;
            if (turn != Math.PI) round = Math.signum(turn);
            break;
        }
    }
    private double lift(FlightSim sim, double yaw, double reach) {
        double most = Double.NEGATIVE_INFINITY;
        for (double d = 0; d <= reach; d += STRIDE) {
            double top = across(sim.p[0] - Math.sin(yaw) * d, sim.p[2] - Math.cos(yaw) * d, yaw);
            if (Double.isNaN(top)) break;
            most = Math.max(most, top + MARGIN - EASY * Math.max(0, d - 24));
        }
        return most;
    }

    // ---- there

    private Reins circle(FlightSim sim, double left, boolean look, boolean hurry) {
        if (look) {
            double most = Double.NEGATIVE_INFINITY, sum = 0;
            int n = 0;
            for (double r = 0; r <= ring() + 24; r += 12) for (int i = 0; i < 16; i++) {
                double a = i * TAU / 16, top = land.top(x + Math.cos(a) * r, z + Math.sin(a) * r);
                if (Double.isNaN(top) || top == Double.NEGATIVE_INFINITY) continue;
                most = Math.max(most, top);
                sum += top;
                n++;
            }
            if (n > 0) level = Math.max(sum / n + over(left), most + MARGIN);
            if (landing && !wounded && (spot = spot(x, z)) != null) stage = land();
            sought = landing && !wounded && spot == null ? sought + EVERY : 0;
        }
        return round(sim, x, z, left);
    }
    /** Round a place, drawn in when it is too far out and let out when it is too near. */
    private Reins round(FlightSim sim, double x, double z, double left) {
        double inward = toward(x - sim.p[0], z - sim.p[2]);
        double yaw = inward + round * (Math.PI / 2 - clamp((left - ring()) / ring() * 1.6 + .25, -1.1, 1.3));
        return new Reins(keys(!easy(sim) || level > sim.p[1] + 6, false, false), yaw, slope(sim));
    }
    /** The open ground nearest to a place: level if there is any, or else as it is, and farther off only when there is none by it. */
    private double[] spot(double x, double z) {
        double[] at = spot(x, z, 0, 32, false);
        if (at == null) at = spot(x, z, 0, 32, true);
        if (at == null) at = spot(x, z, 36, 72, false);
        return at != null ? at : spot(x, z, 36, 72, true);
    }
    private double[] spot(double x, double z, double from, double to, boolean rough) {
        for (double r = from; r <= to; r += 4) {
            int around = r == 0 ? 1 : (int) (r * 1.6);
            for (int i = 0; i < around; i++) {
                double a = i * TAU / around, px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
                if (open(px, pz, rough)) return of(px, land.top(px, pz), pz);
            }
        }
        return null;
    }
    private boolean open(double px, double pz, boolean rough) {
        double top = land.top(px, pz);
        if (Double.isNaN(top) || Double.isInfinite(top)) return false;
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
            double at = land.top(px + i * 3, pz + j * 3);
            boolean under = Math.abs(i) < 2 && Math.abs(j) < 2;
            // even ground under it, and nothing taller than its shoulder where its wings go
            if (Double.isNaN(at) || (under ? Math.abs(at - top) > (rough ? 2.1 : 1.1) : at - top > (rough ? 5 : 3)) || under && !land.bears(px + i * 3, pz + j * 3)) return false;
        }
        return true;
    }
    private Stage land() {
        rim = Double.NaN;
        return Stage.LAND;
    }
    private double rim(double x, double z) {
        double most = land.top(x, z);
        for (double r = 12; r <= ring() + 12; r += 12) for (int i = 0; i < 16; i++) {
            double top = land.top(x + Math.cos(i * TAU / 16) * r, z + Math.sin(i * TAU / 16) * r);
            if (top > most) most = top;
        }
        return most;
    }
    /** Straight there over whatever stands about it, to a stop over the spot, and down on its wings from however high that is. */
    private Reins land(FlightSim sim) {
        double dx = spot[0] - sim.p[0], dz = spot[2] - sim.p[2], far = Math.hypot(dx, dz), yaw = toward(dx, dz);
        boolean slow = sim.hover > .5;
        level = Math.max(spot[1] + 12, lift(sim, yaw, Math.min(far, 60)));
        if (Double.isNaN(rim)) rim = rim(spot[0], spot[2]);
        // much too high over all of it yet: down in a spiral
        if (!slow && sim.p[1] - Math.max(level, rim + MARGIN) > 45 + far * .3) {
            level = Math.max(level, rim + MARGIN);
            return round(sim, spot[0], spot[2], far);
        }
        if (!slow) return new Reins(keys(far > sim.speed * 1.45 + 6, false, far <= sim.speed * 1.45 + 6), yaw, slope(sim));
        double going = Math.hypot(sim.v[0], sim.v[2]);
        if (far < 3.5 && going < 4) return new Reins(new Keys(false, false, false, true, false, 0, false), course, 0);
        course = far > 2 ? yaw : course;
        // until it is over the spot it hangs clear of what is still between
        double clear = spot[1] + 3;
        for (double d = 0; d < far - 3; d += 2.5) {
            double top = across(sim.p[0] - Math.sin(yaw) * d, sim.p[2] - Math.cos(yaw) * d, yaw);
            if (top + HANGS > clear) clear = top + HANGS;
        }
        boolean low = sim.p[1] < clear, high = sim.p[1] > clear + 3;
        return new Reins(new Keys(far > 3 && going < Math.min(7, far * .8), far < 3 || going > 8, false, high || !low && sim.p[1] < spot[1] + 8, low && far > 3, 0, false), course, 0);
    }
}
