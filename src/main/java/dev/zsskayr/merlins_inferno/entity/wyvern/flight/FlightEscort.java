package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import java.util.List;

/**
 * A wyvern beside somebody who flies: off to one side of them and a little behind, going their way at their pace. Left behind, it
 * makes for that place as fast as its wings take it, and throws itself after them on its fire when they are not enough. Where
 * they hang still it hangs beside them, for as long as it has the breath. The body flies as in any flight; its way is only
 * helped to the place, by no more than would be believed.
 */
public final class FlightEscort {
    /** How fast it closes in for each block it is off, and the most of it; how hard it may be helped, near and to come off something. */
    private static final double CLOSES = .9, CLOSING = 45, HELP = 14, DOWN = 26, HARD = 34;
    /** Slower than this it hangs beside them, from that on it flies; blocks a second. */
    private static final double HANGS = 11.5, FLIES = 14;
    /** A ridden one that hangs may still back off or slip aside this fast: up to that the way it points counts, and not the way it goes. And how far it may turn there before they go round it with it, how fast they do then and before that, and how much faster once it flies on: radians, and radians a second. */
    private static final double DRIFTS = 8.5, TURNS = 1.1, SWEEPS = .45, STEALS = .1, TAKES = 2;
    /** Blocks behind from which it throws itself after them, the share of its breath it keeps for itself, and seconds between two. */
    private static final double BEHIND = 48, KEEPS = .35, AGAIN = 9;
    /** Under this share of its breath it does not hurry, and going at their side costs it no more: company gives it heart. */
    private static final double HEART = .2;
    /** Within so many blocks of its place it goes as they go, as far as its own kind can: helped as hard as they gather way, on its fire harder still; a great one no harder than that, for all its weight. */
    private static final double NEAR = 45, GATHERS = 90, HEAVY = 5;
    /** Seconds in which it still throws itself after them, once they have. */
    private static final double SPUR = .8;
    /** Seconds ahead at which it feels for the ground, and the room it keeps over it. */
    private static final double[] AHEAD = {.4, .9, 1.6, 2.4};
    private static final double ROOM = 5;
    /** Seconds ahead at which the one in the middle looks whether there will be room for it, to be out of there before the ground lifts it. */
    private static final double[] COMES = {.7, 1.5, 2.6, 3.8};
    /** Those who find both sides taken fly behind, in rows this far one after the other and this much nearer the middle; and how far over them all one passes to the other side. */
    private static final double ROW = 24, NARROWS = .65, OVER = 16;
    /** How far behind them the first of a side is: they lead. In a bend, from so many radians a second on and all the way at so many, they come up level with them; but the one they turn in on first falls back this much further, for them to pass in front of it. */
    public static final double REAR = 7;
    private static final double BENDS = .15, ROUND = .45, GIVES = 20;
    /** How much faster than they are said to go they are taken to be, for each block they are found further on and each second of that: a server that is slow has them go further in each of its ticks. */
    private static final double TELLS = .12;
    /** How far under them the one in the middle flies; with no room for that over the ground, how far behind them instead; and how far behind or ahead those who trade places with it pass each other. */
    private static final double UNDER = 8, TRAILS = 16, PASSES = 20;
    /** The same with them on a wyvern, for the wings of both; how far over them the other one of the middle flies; and how far behind them one goes that has to get past them, up or down. */
    private static final double DEEP = 13, HIGH = 13, ROUNDS = 18, PARTS = 6;
    /** The most one goes out of its place to be as far from the middle as the other, blocks. */
    private static final double EVENS = 14;
    /** Nearer than this to them it makes room, whatever its place: from the middle, and from anywhere else. */
    private static final double ROOMY = 6.5, CLOSE = 9.5, SHIES = 7, SEES = .4, DUCKS = 9;
    /** What is known of their way is a little old: round a bend they face, and go, as far on as they turn in so many seconds. */
    private static final double FACES = .45, GOES = .44;

    private final FlightBreath breath = new FlightBreath();
    /** Which side of them it is on: 1 their right, 0 none yet; how many of its kind are between; where it is, across their way; how far from its place. */
    private double side, across, astray;
    /** Where it really is from the middle: how far out on its side, how far ahead and how far over them; and how much further out, ahead and up than its place it keeps, to be as far as the one across from it. */
    private double out, on, over, wider, sooner, higher;
    private int lane;
    /** The way to its place that is its own, of a length of one: out and back. Without one it is beside them. */
    private double[] post;
    /** Where that puts it: out to its side, and ahead of them, which is behind. */
    private double first, rank;
    /** It is one of the two in the middle, under them or over them, and how much of the way down there is room for, 0 to 1. */
    private boolean middle;
    /** From one end of the middle to the other: on its way behind them. */
    private boolean round;
    private int end;
    private double room = 1;
    private double[] place, going, bent, want, them;
    /** How much faster they get on than they are told to go, blocks a second; and how far behind them its side is now. */
    private double more, rear = REAR;
    /** How many of a slow server's ticks they cross in one: as much further it has to come in each to go at its own speed. */
    private double slow = 1;
    /** How much of a bend they have been in for a while. */
    private double bends;
    /** How far ahead of its place it is let go for the fun of it, and how far it has gone. */
    private double lets, plays;
    /** How fast they turn, and how fast its place goes round them with that: further out it has further to go. */
    private double turn;
    private double[] swing = {0, 0, 0};
    /** Away from them, when it has come too near. */
    private double[] shy = {0, 0, 0};
    private double heading, since = AGAIN;
    /** How fast it has to climb, for what is ahead. */
    private double pull, climbs = Double.NEGATIVE_INFINITY;
    private boolean hangs, hurries, rests, throwing;
    /** They are on a wyvern, and what is told of where they look is where that one points. */
    private boolean mounted;
    /** How they gather way or lose it, blocks a second squared. */
    private double[] gains = {0, 0, 0};
    /** It is at their side, or nearly: it goes at what they go at. And they throw themselves on, since when. */
    private boolean beside, spurs;
    private double spurred = AGAIN;

    /** They came down, or it did. */
    public void end() {
        side = lane = 0;
        going = want = them = null;
        more = lets = plays = 0;
        rear = REAR;
        slow = 1;
        bends = 0;
        hangs = hurries = rests = throwing = middle = round = beside = spurs = false;
        gains = of(0, 0, 0);
        spurred = AGAIN;
        room = 1;
        wider = sooner = higher = turn = 0;
        swing = of(0, 0, 0);
        shy = of(0, 0, 0);
    }
    public boolean active() { return want != null; }
    /** They hang still and it is short of breath: it had better go round them, gliding. */
    public boolean rests() { return rests; }
    /** It is far enough behind, and has the breath, to throw itself after them now. */
    public boolean throwsItself() { return throwing; }
    public void thrown() {
        since = 0;
        spurred = AGAIN;
    }
    /** Once a tick before it is steered: whether they throw themselves on just now, on their own wings or on a wyvern's fire. */
    public void spur(boolean on) {
        if (on && !spurs) spurred = 0;
        spurs = on;
    }
    /** It is with them that it throws itself on, and not after them. */
    public boolean spurred() { return spurred < SPUR; }
    /** Off ahead of them for a bit of fun, this many blocks past its place; 0 to come back to it. */
    public void play(double blocks) { lets = blocks; }
    /** At their side, and nothing to do there but fly along. */
    public boolean idles() { return want != null && beside && !hangs && !middle && !spurs && Math.abs(turn) < .15; }
    public void mounted(boolean on) { mounted = on; }
    public void post(double out, double back) { post = new double[]{out, back}; }
    /** Where it means to be. */
    public double[] place() { return place; }
    /** 1 their right, -1 their left. */
    public double side() { return side; }
    public int lane() { return lane; }
    public boolean middle() { return middle; }
    /** How far back the last of so many are for having their place there: one to each side, one under, one over, and the rest in rows behind. */
    public static double rows(int many) { return Math.max(0, (many - 3) / 2) * ROW; }

    /** Its place among the others with them: one to each side, then outwards. The side it comes from first. */
    private void sit(List<FlightEscort> mates, double wide) {
        if (side == 0) {
            side = across < 0 ? -1 : 1;
            lane = -1;
        } else if (across * side < -wide * 1.6) {
            // well over there: it stays there, and whoever has that place takes its own, if they are over too
            FlightEscort there = lane < 0 ? null : at(mates, -side, lane);
            if (there == null || there.across * there.side < 0) {
                if (there != null) there.side = side;
                side = -side;
            }
        }
        FlightEscort same = lane < 0 ? null : at(mates, side, lane);
        // two of them met in one place: the one further from it looks for another
        boolean moves = lane < 0 || same != null && same.astray <= astray;
        for (int i = 0; moves || i < lane; i++) for (double s : new double[]{side, -side}) if (at(mates, s, i) == null) {
            side = s;
            lane = i;
            return;
        }
    }
    /** As far from the middle as the one across from it: whichever is further from its place makes for it, and the other keeps level with that one meanwhile. */
    private void even(List<FlightEscort> mates, double wide, double[] off, double[] right, double[] ahead, double dt) {
        out = dot(off, right) * side;
        on = dot(off, ahead);
        over = off[1] - 1;
        FlightEscort other = at(mates, -side, lane);
        double w = 0, s = 0, h = 0;
        if (other != null && out > first * .5) {
            double its = Math.hypot(Math.hypot(other.out - other.first, other.on - other.plays - other.rank), other.over), own = Math.hypot(Math.hypot(out - first, on - plays - rank), over);
            // one that is still on its way in is not waited for
            if (its > own && Math.abs(other.out - other.first) < EVENS && Math.abs(other.on - other.plays - other.rank) < EVENS && Math.abs(other.over) < EVENS) {
                w = Math.max(other.out - other.first, -first * .3);
                s = other.on - other.plays - other.rank;
                h = other.over;
            }
        }
        double soon = 1 - Math.exp(-dt / .3);
        wider += (w - wider) * soon;
        sooner += (s - sooner) * soon;
        higher += (h - higher) * soon;
    }
    private FlightEscort at(List<FlightEscort> mates, double s, int l) {
        for (FlightEscort e : mates) if (e != this && e.active() && !e.middle && e.side == s && e.lane == l) return e;
        return null;
    }

    /** What the ground comes up to somewhere, for its middle. */
    @FunctionalInterface public interface Ground { double top(double x, double z); }

    /**
     * Once a tick. {@code at}, {@code speed}: the one it is with; {@code facing}: where they look, for when they hang still;
     * {@code mates}: the others at their side; {@code tier}: it is the one to fly in the middle under them, -1, or over them, 1, and otherwise 0; {@code wide}: how far to the side; {@code late}: seconds from what is known here to what they see; {@code wall}: something is in its way.
     */
    public FlightInput steer(FlightSim sim, double[] at, double[] speed, double facing, List<FlightEscort> mates, int tier, double wide, double late, Ground ground, boolean wall, double dt) {
        // what is told of a player comes by fits and starts
        spurred += dt;
        slow = 1 + clamp(more / Math.max(len(speed), 4), 0, 1);
        if (more != 0 && len(speed) > 4) speed = mad(speed, unit(speed), more);
        plays += (lets - plays) * (1 - Math.exp(-dt / 1.2));
        if (going != null) gains = mad(gains, mad(scale(mad(speed, going, -1), 1 / GOES), gains, -1), 1 - Math.exp(-dt / .12));
        going = going == null ? speed.clone() : mad(going, mad(speed, going, -1), 1 - Math.exp(-dt / .22));
        double[] thought = them == null ? at : mad(them, going, dt);
        // a server that held its breath hears all they did meanwhile at once, and then makes up for the time: how far on they are is trusted slowly
        double[] news = mad(at, thought, -1), course = len(going) > 4 ? unit(going) : of(0, 0, 0), further = scale(course, dot(news, course));
        boolean flew = len(news) <= 90;
        if (them != null) more = flew && len(going) > 4 ? clamp(more + dot(news, course) * TELLS * dt, -.6 * len(going), .8 * len(going)) : 0;
        them = !flew ? at.clone() : mad(mad(thought, further, 1 - Math.exp(-dt / 1.2)), mad(news, further, -1), 1 - Math.exp(-dt / .16));
        at = them;
        since += dt;
        double level = Math.hypot(going[0], going[2]), pace = len(going);
        hangs = pace < (hangs ? FLIES : HANGS);
        double goes = mounted ? smooth((level - DRIFTS) / (FLIES - DRIFTS)) : level > 4 ? 1 : 0;
        double to = goes == 0 ? facing : facing + wrap(yawOf(going) - facing) * goes;
        double was = side == 0 ? to : heading, veer = wrap(to - was);
        // hanging there it may be turned this way and that at once: they turn where they are, and do not swing about it like the spokes of a wheel
        double comes = veer * (1 - Math.exp(-dt / .35));
        if (mounted) {
            double most = (Math.abs(veer) > TURNS ? SWEEPS : STEALS) + TAKES * goes;
            comes = clamp(comes, -most * dt, most * dt);
        }
        heading = was + comes;
        double bend = clamp((Math.abs(turn) - BENDS) / (ROUND - BENDS), 0, 1);
        bends += (bend - bends) * (1 - Math.exp(-dt / 2));
        double whole = Math.hypot(wide, REAR), aside = post == null ? wide : whole * post[0], back = post == null ? REAR : whole * post[1];
        rear = back * (1 - bend) + (side * turn < 0 ? (REAR + GIVES) * Math.max(0, bend - bends) : 0);
        turn += ((level > 4 ? clamp(wrap(heading - was) / dt, -.8, .8) : 0) - turn) * (1 - Math.exp(-dt / .15));
        bent = level > 4 ? turned(going, turn * GOES) : going;
        // that is of a moment ago: they are faster by now, or slower
        double gain = dot(gains, course);
        bent = mad(bent, course, gain * GOES);
        double[] ahead = heading(heading + turn * FACES, 0), right = of(-ahead[2], 0, ahead[0]);
        double[] off = mad(sim.p, at, -1);
        across = dot(off, right);
        double along = Math.abs(dot(off, ahead));
        double near = clamp((30 - along) / 12, 0, 1);
        if (tier != 0) {
            if (side == 0) side = across < 0 ? -1 : 1;
            double deep = tier > 0 ? HIGH : mounted ? DEEP : UNDER, free = tier > 0 ? 1 : roomUnder(at, deep, ground);
            if (!middle) room = free;
            if (middle && tier != end) round = true;
            middle = true;
            end = tier;
            lane = -1;
            settle(free, dt);
            // from the side it falls back first, and comes in from behind: the one whose place it takes goes out ahead of it
            double beside = clamp((Math.abs(across) - 3) / wide, 0, 1);
            // and from the other end of the middle it goes round behind them, not through them
            double way = tier * off[1];
            if (way > deep * room * .5 - 1) round = false;
            place = mad(mad(at, bent, late), ahead, -(1 - room) * (mounted ? TRAILS * 1.4 : TRAILS) - (round ? ROUNDS : beside * near * PASSES));
            double height = tier * deep * room;
            if (round) { // back first, and only then up or down; the one that comes the other way has its own side
                place = mad(place, right, tier * PARTS);
                height = off[1] + (height - off[1]) * clamp((-dot(off, ahead) - ROUNDS * .3) / (ROUNDS * .4), 0, 1);
            }
            place[1] += height + .5 * Math.sin(sim.t * .8);
            astray = len(mad(place, sim.p, -1));
        } else {
            middle = round = false;
            sit(mates, wide);
            first = lane == 0 ? aside : wide * NARROWS;
            rank = -rear - lane * ROW;
            even(mates, wide, mad(mad(sim.p, at, -1), going, -late), right, ahead, dt);
            place = mad(mad(mad(at, bent, late), right, side * (first + wider)), ahead, rank + sooner + plays);
            place[1] += 1 + higher + .7 * Math.sin(sim.t * .8 + side + lane);
            astray = len(mad(place, sim.p, -1));
            double past = clamp((first * .7 - across * side) / wide, 0, 1) * near;
            if (off[1] < -UNDER * .4 && across * side > -wide * .5) {
                // from under them it goes out under them, and up only once it is clear
                place[1] -= UNDER * Math.min(1, past * 2);
                place = mad(place, ahead, PASSES * .9 * past);
            } else place[1] += OVER * past; // from the other side it comes over them, not through them
        }
        double[] from = mad(mad(sim.p, at, -1), bent, -late);
        // when they turn in on it it sees that coming, and gets out of their way by going over them, or under
        double[] soon = mad(from, mad(sim.v, bent, -1), SEES);
        if (len(soon) < len(from)) from = soon;
        double apart = len(from), least = middle ? ROOMY : Math.min(CLOSE, whole * .82);
        shy = apart < least && !hangs ? scale(unit(mad(from, of(0, middle ? tier : 1, 0), DUCKS)), (least - apart) * SHIES) : of(0, 0, 0);
        double[] arm = mad(place, at, -1);
        swing = mad(scale(ahead, turn * dot(arm, right)), right, -turn * dot(arm, ahead));
        off = mad(place, sim.p, -1);
        double far = len(off), behind = dot(off, ahead);
        want = closing(off);

        // over whatever is under its way and ahead of it
        double up = Double.NEGATIVE_INFINITY;
        for (double t : AHEAD) {
            double top = ground.top(sim.p[0] + sim.v[0] * t, sim.p[2] + sim.v[2] * t) + ROOM;
            up = Math.max(up, Math.min(30, (top - sim.p[1]) / t));
        }
        if (wall) up = Math.max(up, Math.max(18, sim.speed * .7));
        climbs = up;

        double share = sim.stamina / sim.capacity;
        rests = breath.eases(share) && hangs && far < 90;
        double fast = len(want);
        hurries = share > (hurries ? .08 : .14) && fast > sim.k.cruise() * .97;
        beside = astray < (beside ? NEAR * 1.3 : NEAR);
        pull = Math.min(GATHERS, Math.abs(gain) * 1.2);
        sim.throwsTo = beside ? pace + Math.max(0, gain * GOES) + 6 : Double.MAX_VALUE;
        throwing = spurred() && beside && !hangs && share > KEEPS / 2 && !wall || behind > BEHIND && since > AGAIN && share > KEEPS && pace > HANGS && !wall && fast > sim.k.sprint();
        double[] w = lifted(want);
        double flat = Math.hypot(w[0], w[2]), pitch = clamp(Math.atan2(w[1], Math.max(flat, 5)), -1.2, 1.1);
        if (hangs && far < 26) {
            sim.most = Double.MAX_VALUE;
            return new FlightInput(facing(sim, mounted ? facing : far < 12 ? heading : yawOf(off)), clamp(pitch, -.3, .3), false, true, false, false, 0, clamp(w[1] / 6, -1.5, 1.5));
        }
        sim.most = Math.max(fast, sim.k.stall() + 5);
        // thrown, it lets go of it in time not to shoot past them
        double over = sim.speed - Math.max(pace, 12);
        boolean brake = pitch < .5 && (sim.bolting() && !beside ? over > 0 && over * over / (2 * HARD) > behind - 6 : sim.speed > fast + 9);
        return new FlightInput(flat > 3 ? yawOf(w) : heading, pitch, !brake, brake, hurries && !brake, !brake && pitch < -.5 && fast > sim.k.cruise() * .9, 0, 0);
    }
    private void settle(double free, double dt) { room += (free - room) * (1 - Math.exp(-dt / (free < room ? .15 : 1))); }
    /** How much of its way down under them, {@code deep} blocks, the ground leaves it, where they are and where they are going. */
    private double roomUnder(double[] at, double deep, Ground ground) {
        double top = ground.top(at[0], at[2]);
        for (double t : COMES) top = Math.max(top, ground.top(at[0] + going[0] * t, at[2] + going[2] * t));
        return clamp((at[1] - top - ROOM) / deep, 0, 1);
    }
    /** A glance to where it is turning, never over its shoulder: it comes round by the nearer way. */
    private static double facing(FlightSim sim, double yaw) {
        double nose = yawOf(sim.axes()[2]);
        return nose + clamp(wrap(yaw - nose), -1.4, 1.4);
    }
    /** The same way, so far round to the left. */
    private static double[] turned(double[] v, double by) {
        double c = Math.cos(by), s = Math.sin(by);
        return of(v[0] * c + v[2] * s, v[1], v[2] * c - v[0] * s);
    }
    private double[] closing(double[] off) {
        double far = len(off);
        double[] on = mad(mad(bent, swing, 1), shy, 1);
        return far < 1e-6 ? on : mad(on, off, Math.min(CLOSES * far, CLOSING) / far);
    }
    private double[] lifted(double[] w) { return w[1] >= climbs ? w : of(w[0], climbs, w[2]); }

    /** After each step of the flight: its way brought nearer to the one it wants. {@code before}: the breath it had. */
    public void hold(FlightSim sim, double before, double dt) {
        if (want == null || rests) return;
        if ((!hurries || beside) && !sim.bolting() && sim.stamina < sim.capacity * HEART) sim.stamina = Math.max(sim.stamina, Math.min(before, sim.capacity * HEART));
        place = mad(mad(place, bent, dt), swing, dt);
        want = closing(mad(place, sim.p, -1));
        double[] w = lifted(want);
        double fast = len(w), slope = w[1] / Math.max(fast, 1e-6);
        double most = sim.bolting() ? Math.max(sim.speed, sim.k.sprint()) : slope < -.25 ? sim.k.dive() : hurries ? sim.driven() : sim.k.cruise();
        most *= slow;
        if (fast > most) w = scale(w, most / fast);
        double[] push = mad(w, sim.v, -1);
        // thrown, its fire drives it: it is only led
        if (sim.bolting() && !beside) push = mad(push, unit(sim.v), -dot(push, unit(sim.v)));
        double ahead = dot(push, unit(sim.v));
        if (sim.k.bulk() != null && sim.speed > sim.k.glide() && ahead > HEAVY * dt) push = mad(push, unit(sim.v), HEAVY * dt - ahead);
        double hard = len(push), help = (climbs > sim.v[1] || sim.speed > fast + 9 || len(shy) > 0 ? HARD + Math.abs(turn) * sim.speed : slope < -.25 && w[1] < sim.v[1] ? DOWN : HELP + pull + Math.abs(turn) * sim.speed) * dt; // round a bend it leans as hard as they do
        if (beside && sim.bolting()) help = GATHERS * dt;
        double[] was = sim.v;
        sim.v = hard <= help ? mad(was, push, 1) : mad(was, push, help / hard);
        sim.p = mad(sim.p, mad(sim.v, was, -1), dt);
        sim.speed = len(sim.v);
    }
}
