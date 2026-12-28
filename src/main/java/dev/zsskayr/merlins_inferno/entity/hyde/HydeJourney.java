package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBreath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A Hyde taking its rider somewhere by itself: it finds its way as it goes (see {@link HydeRoute}), sprints where the way is open
 * and there is breath for it, runs to get that back, and slows for a bend, a wall and the place itself. One tick at a time,
 * and it only says what it wants: the legs are those it has under a rider. Speeds in blocks a tick. Pure Java, no game state.
 */
public final class HydeJourney {
    /** Blocks from the place at which it is there; and from the end of the way when the place itself cannot be stood on. */
    public static final double ARRIVED = 3.5, NEARLY = 10;
    /** How wide of a corner it may run. What it can turn at speed, and what it sheds, is its legs' (see {@link HydeLegs}). */
    private static final double WIDE = .15;
    /** Burning low it sheds that much above a run: its fire answers sooner than its legs. */
    private static final double DAMPS = .09;
    static final double CREEPS = .15;
    private static final int LOOKS = 12, STUCK = 30, TRIES = 8, LOST = 2400;
    /** Breath hurried by hand down to, and rested up to once it was spent. */
    private static final double SPARE = .15, RESTED = .4;

    /**
     * How it is: where, which way it faces in the game's degrees, how fast, how high over the ground when off it, the share of its breath.
     * {@code burns}: what it makes burning low, 0 where it may not. {@code skims}: it runs over water that way just now.
     */
    public record Body(double x, double y, double z, float yaw, double speed, boolean grounded, boolean climbing, boolean gliding, double over,
                       double breath, boolean tired, double sprint, double burns, boolean skims) {
        public Body(double x, double y, double z, float yaw, double speed, boolean grounded, boolean climbing, boolean gliding, double over,
                    double breath, boolean tired, double sprint) {
            this(x, y, z, yaw, speed, grounded, climbing, gliding, over, breath, tired, sprint, 0, false);
        }
    }
    /** What it wants: to be heading there at that pace, to open its membrane or fold it, to go over what is before it in a bound, and to burn low. */
    public record Reins(float yaw, double pace, boolean membrane, boolean leap, boolean lit) {
        Reins(float yaw, double pace, boolean membrane) { this(yaw, pace, membrane, false, false); }
    }
    public enum Stage { GOES, RESTS, THERE, LOST }

    private final HydeRoute.Land land;
    private final double goalX, goalZ;
    private final FlightBreath breath = new FlightBreath();
    /**
     * How often it came by a place, in fours, and what turned out to be no way at all: where it comes by again and again is a dear way.
     * Once is not: it would shy from the very ground it stands on.
     */
    private final Map<Long, Integer> worn = new HashMap<>();
    private final Map<Long, Double> shut = new HashMap<>();
    private List<HydeRoute.Point> way = List.of();
    private int at, planned = -LOOKS, ticks, still, tries, improved, folded;
    private long trodden = Long.MIN_VALUE;
    private boolean lit;
    /** For how long it had room to go faster than a sprint, or had none. */
    private int roomy, narrow;
    /** The place it comes from on its way. */
    private double fromX, fromZ;
    private double best = Double.MAX_VALUE, stillX, stillY, stillZ;
    private Stage stage = Stage.GOES;

    public HydeJourney(HydeRoute.Land land, double goalX, double goalZ) {
        this.goalX = goalX;
        this.goalZ = goalZ;
        this.land = new HydeRoute.Land() {
            @Override public double stand(int x, int z, double from) { return land.stand(x, z, from); }
            @Override public double ledge(int x, int z, int dx, int dz, double from) { return land.ledge(x, z, dx, dz, from); }
            @Override public boolean known(int x, int z) { return land.known(x, z); }
            @Override public double fall(double drop) { return land.fall(drop); }
            @Override public boolean wet(int x, int z, double y) { return land.wet(x, z, y); }
            @Override public int leaps() { return land.leaps(); }
            @Override public boolean hole(int x, int z, double y) { return land.hole(x, z, y); }
            @Override public boolean clears(int x, int z, double y) { return land.clears(x, z, y); }
            @Override public HydeLegs legs() { return land.legs(); }
            @Override public double toll(int x, int z, double y) {
                return land.toll(x, z, y) + Math.min(12, 1.5 * (worn.getOrDefault(key(x >> 2, z >> 2), 1) - 1)) + shut.getOrDefault(key(x, z), 0.0);
            }
        };
    }
    private static long key(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }

    public Stage stage() { return stage; }
    /** Nothing comes from the server for now: that it does not get on says nothing of the way. */
    public void unheard() {
        still = 0;
        improved = ticks;
    }
    public List<HydeRoute.Point> way() { return way; }

    /** One tick. {@code hurry}: its rider wants it to sprint on, whatever it would keep for itself. */
    public Reins steer(Body b, boolean hurry) {
        ticks++;
        double left = Math.hypot(goalX - b.x, goalZ - b.z);
        if (left < ARRIVED || at >= way.size() && !way.isEmpty() && left < NEARLY && b.grounded) stage = Stage.THERE;
        if (stage == Stage.THERE || stage == Stage.LOST) return new Reins(b.yaw, 0, false);
        if (left < best - 6) {
            best = left;
            improved = ticks;
            tries = 0;
        }
        long cell = key((int) Math.floor(b.x) >> 2, (int) Math.floor(b.z) >> 2);
        if (cell != trodden) worn.merge(trodden = cell, 1, Integer::sum);

        if (b.tired) stage = Stage.RESTS;
        else if (stage == Stage.RESTS && b.breath >= RESTED) stage = Stage.GOES;
        if (stage == Stage.RESTS && !b.climbing && b.grounded) {
            still(b);
            lit = false;
            return new Reins(b.yaw, 0, false);
        }
        if (b.gliding || !b.grounded && !b.climbing) return aloft(b, left);

        if (!b.climbing && (at >= way.size() || ticks - planned >= (lit ? LOOKS / 2 : LOOKS))) plan(b);
        // The world goes on there and is only not here yet: it waits for it, however long that takes.
        double seen = seen(b);
        if (seen <= EDGE || way.isEmpty() && borders(b)) {
            still(b);
            lit = false;
            improved = ticks;
            return new Reins(yaw(goalX - b.x, goalZ - b.z), 0, false);
        }
        if (stuck(b)) {
            if (++tries > TRIES || ticks - improved > LOST) {
                stage = Stage.LOST;
                return new Reins(b.yaw, 0, false);
            }
            // whatever is in front of it there, it is no way
            double[] front = ahead(b.yaw);
            for (int i = 1; i <= 2; i++) for (int side = -1; side <= 1; side++)
                shut.merge(key((int) Math.round(b.x + front[0] * i - front[1] * side), (int) Math.round(b.z + front[1] * i + front[0] * side)), 15.0, Double::sum);
            way = List.of();
            plan(b);
        }
        pass(b);
        if (at >= way.size()) {
            if (way.isEmpty() && left < NEARLY) stage = Stage.THERE;
            return new Reins(b.yaw, 0, false);
        }
        HydeRoute.Point to = way.get(at);
        double[] on = to.climbs() || to.leaps() ? null : along(land, fromX, fromZ, to, b.x, b.y, b.z, b.speed);
        float yaw = to.climbs() ? up(b.x, b.z, to) : on == null ? yaw(to.x() - b.x, to.z() - b.z) : yaw(on[0] - b.x, on[1] - b.z);
        boolean easy = breath.eases(b.breath);
        double run = land.legs().run(), most = bend(land, way, at, goalX, goalZ, b.x, b.z, b.yaw, yaw, lit, true);
        if (to.leaps() || b.skims) most = Math.max(most, run); // any slower and the water lets it through
        else if (!land.legs().sure() && (at + 1 >= way.size() || !way.get(at + 1).leaps())) most = Math.min(most, brink(land, b.x, b.y, b.z, b.yaw, b.speed));
        if (seen < Double.MAX_VALUE) most = Math.min(most, slowing(land, CREEPS, seen - EDGE, lit));
        boolean spares = b.breath > (b.skims ? GASPS : SPARE), wet = b.skims || b.burns > b.sprint && crosses(b);
        // whether there is room for its fire is told by how soon it would shed it again, not by its legs
        double room = lit || b.burns <= 0 ? most : bend(land, way, at, goalX, goalZ, b.x, b.z, b.yaw, yaw, true, true);
        burns(b, left, room, spares && (hurry || !easy || wet), wet);
        double top = lit ? b.burns : b.sprint, pace = lit ? top : hurry ? spares ? top : run : easy ? run : top;
        if (b.grounded) most = Math.min(most, lip(land, way, at, fromX, fromZ, b.x, b.z, b.yaw));
        if (!to.leaps() && sweeps(land, b.x, b.y, b.z, b.yaw, yaw, b.speed)) return new Reins(b.yaw, 0, false);
        return new Reins(yaw, to.climbs() ? run : Math.min(pace, most), false, leaps(land, way, at, fromX, fromZ, b.x, b.z, b.yaw, b.speed, land.legs().asked() + .3), lit);
    }
    /** Far enough for it to be worth catching fire, near enough to go out; ticks of room before the one, and of none before the other. */
    private static final double KINDLES = 90, DIES = 8;
    private static final int ROOMY = 15, NARROW = 50;
    /** It catches fire once it runs with the way open before it, and goes out for breath, among trees and as it gets there. */
    private void burns(Body b, double left, double most, boolean willing, boolean wet) {
        boolean room = most > b.sprint;
        roomy = room ? roomy + 1 : 0;
        narrow = room ? 0 : narrow + 1;
        if (b.burns <= b.sprint || !willing || b.climbing) lit = false;
        else if (wet) lit = b.speed > (lit ? CREEPS : HydeLocomotion.RUN_SPEED * .8); // it is what carries it over
        else if (lit) lit = left > DIES && b.speed > CREEPS && narrow < NARROW;
        else lit = left > KINDLES && b.speed > HydeLocomotion.RUN_SPEED * .9 && roomy >= ROOMY;
    }

    /** Breath down to which it burns on over water: its fire going out there, it goes under. */
    public static final double GASPS = .02;
    /** So far ahead it looks for water: so many blocks, and so many ticks at its pace. */
    private static final double FORDS = 8, FORDS_ON = 20;
    /** Whether its way goes through water before long. */
    private boolean crosses(Body b) {
        double x = b.x, y = b.y, z = b.z, left = FORDS + b.speed * FORDS_ON;
        for (int i = at; i < way.size() && left > 0; i++) {
            HydeRoute.Point to = way.get(i);
            double far = Math.hypot(to.x() - x, to.z() - z);
            if (crosses(land, x, y, z, yaw(to.x() - x, to.z() - z), Math.min(far, left))) return true;
            left -= far;
            x = to.x();
            y = to.y();
            z = to.z();
        }
        return false;
    }
    /** Whether there is water within so many blocks straight ahead, as far as it could run there. */
    public static boolean crosses(HydeRoute.Land land, double x, double y, double z, float yaw, double blocks) {
        double[] on = ahead(yaw);
        for (int i = 0; i <= blocks; i++) {
            int nx = (int) Math.round(x + on[0] * i), nz = (int) Math.round(z + on[1] * i);
            double stands = land.known(nx, nz) ? land.stand(nx, nz, y) : Double.NaN;
            if (Double.isNaN(stands)) {
                if (i == 0) continue;
                return false;
            }
            if (land.wet(nx, nz, stands)) return true;
            y = stands;
        }
        return false;
    }
    public static boolean crosses(HydeRoute.Land land, double x, double y, double z, float yaw, double speed, boolean runs) {
        return runs && crosses(land, x, y, z, yaw, FORDS + speed * FORDS_ON);
    }

    /** How near it goes to where the land has not come yet, and how far ahead it minds that. */
    private static final double EDGE = 5;
    private static final int MINDS_EDGE = 40, FURTHER = 24;
    /** How far the land is there, towards the place. */
    private double seen(Body b) {
        double left = Math.hypot(goalX - b.x, goalZ - b.z), dx = (goalX - b.x) / left, dz = (goalZ - b.z) / left;
        for (int far = 1; far < Math.min(left, lit ? MINDS_EDGE + FURTHER : MINDS_EDGE); far += 2) if (!known(b.x + dx * far, b.z + dz * far)) return far;
        return Double.MAX_VALUE;
    }
    private boolean borders(Body b) {
        for (int i = 0; i < 8; i++) if (!known(b.x + Math.cos(i * Math.PI / 4) * 3, b.z + Math.sin(i * Math.PI / 4) * 3)) return true;
        return false;
    }
    private boolean known(double x, double z) { return land.known((int) Math.round(x), (int) Math.round(z)); }

    /** So little over the ground it is only running down a step. */
    private static final double LOW = 3;
    /** Off the ground it goes on for where it was going; high enough, and with far to go, it glides. */
    private Reins aloft(Body b, double left) {
        if (b.over > 3 || b.gliding) planned = ticks - LOOKS; // over a bump the way is still the way
        still(b);
        if (!b.gliding) pass(b);
        boolean far = left > 60;
        HydeRoute.Point to = at < way.size() ? way.get(at) : null;
        float yaw = b.gliding || to == null ? yaw(goalX - b.x, goalZ - b.z) : yaw(to.x() - b.x, to.z() - b.z);
        boolean turns = ticks - folded > 12 && (b.gliding ? left < 40 : far && b.over > 8);
        if (turns) folded = ticks;
        // over a step the trees are as near as before
        double pace = lit ? b.burns : b.sprint;
        if (!b.gliding && b.over < LOW && to != null && !to.climbs()) pace = Math.min(pace, bend(land, way, at, goalX, goalZ, b.x, b.z, b.yaw, yaw, lit, true));
        return new Reins(yaw, pace, turns, false, lit);
    }

    private void plan(Body b) {
        planned = ticks;
        var kept = b.grounded && !b.climbing ? onward(land, way, at, b.x, b.y, b.z, b.yaw, b.speed) : List.<HydeRoute.Point>of();
        double x = kept.isEmpty() ? b.x : kept.getLast().x(), y = kept.isEmpty() ? b.y : kept.getLast().y(), z = kept.isEmpty() ? b.z : kept.getLast().z();
        var found = HydeRoute.search(land, x, y, z, goalX, goalZ, lit ? HydeRoute.REACH + FURTHER : HydeRoute.REACH);
        if (!kept.isEmpty() && found.way().isEmpty()) return; // as good as it gets from there
        at = 0;
        if (kept.isEmpty()) {
            way = found.way();
            fromX = b.x;
            fromZ = b.z;
        } else {
            way = new ArrayList<>(kept);
            way.addAll(found.way());
        }
        if (found.hard()) planned += LOOKS * 2; // it keeps to that one for longer
    }
    /** What it keeps of its way when it works it out anew: so many blocks, and so many ticks at its pace. */
    private static final double KEEPS = 2, KEPT = 5;
    /**
     * The next of its way, which it is too far into to go any other: changed that late, it would turn for the other side of a trunk
     * with no room left for it. Empty where it can still go anywhere, or its way does not hold.
     */
    static List<HydeRoute.Point> kept(HydeRoute.Land land, List<HydeRoute.Point> way, int at, double x, double y, double z, float faces, double speed) {
        var out = new ArrayList<HydeRoute.Point>();
        double left = KEEPS + speed * KEPT;
        if (at >= way.size() || speed < .1 || Math.abs(HydeLocomotion.wrap(yaw(way.get(at).x() - x, way.get(at).z() - z) - faces)) > 60) return out;
        for (int i = at; i < way.size() && left > .5; i++) {
            HydeRoute.Point p = way.get(i);
            if (p.climbs() || p.leaps() || i + 1 < way.size() && (way.get(i + 1).climbs() || way.get(i + 1).leaps())) return List.of();
            double far = Math.hypot(p.x() - x, p.z() - z), part = far <= left ? 1 : left / far, px = x + (p.x() - x) * part, pz = z + (p.z() - z) * part;
            y = HydeRoute.height(land, x, y, z, px, pz);
            if (Double.isNaN(y)) return List.of();
            out.add(new HydeRoute.Point(px, y, pz, false));
            x = px;
            z = pz;
            left -= far;
        }
        return out;
    }
    /** Ticks it runs on as it goes before it can be anywhere else. */
    private static final double SLIDES = 3;
    /** The same, and with no way to keep the ground straight before it: at a sprint a way from where it is now would begin beside it or behind. */
    static List<HydeRoute.Point> onward(HydeRoute.Land land, List<HydeRoute.Point> way, int at, double x, double y, double z, float faces, double speed) {
        var kept = kept(land, way, at, x, y, z, faces, speed);
        if (!kept.isEmpty() || speed <= land.legs().run() || at < way.size() && (way.get(at).climbs() || way.get(at).leaps())) return kept;
        double[] on = ahead(faces);
        double toX = x + on[0] * speed * SLIDES, toZ = z + on[1] * speed * SLIDES, stands = HydeRoute.height(land, x, y, z, toX, toZ);
        return Double.isNaN(stands) ? kept : new ArrayList<>(List.of(new HydeRoute.Point(toX, stands, toZ, false)));
    }
    /** How far ahead on its way it looks when it has to get back on it: so many blocks, and so many ticks at its pace. */
    private static final double BACK = 1.5, BACK_ON = 3;
    /**
     * Where to head for on the way to that place: straight there, or, off its way with something in between, to where it comes back on it.
     */
    static double[] along(HydeRoute.Land land, double fromX, double fromZ, HydeRoute.Point to, double x, double y, double z, double speed) {
        double off = Math.hypot(to.x() - x, to.z() - z), dx = to.x() - fromX, dz = to.z() - fromZ, far = Math.hypot(dx, dz);
        double[] there = {to.x(), to.z()};
        if (off < 1.5 || far < 1 || HydeRoute.open(land, x, y, z, to.x(), to.z(), 4 + speed * 8, Double.MAX_VALUE)) return there;
        double on = Math.clamp(((x - fromX) * dx + (z - fromZ) * dz) / far, 0, far);
        for (double ahead = BACK + speed * BACK_ON; ahead >= 1; ahead /= 2) {
            double t = Math.min(far, on + ahead) / far, px = fromX + dx * t, pz = fromZ + dz * t;
            if (HydeRoute.open(land, x, y, z, px, pz, HydeRoute.REACH, Double.MAX_VALUE)) return new double[]{px, pz};
        }
        return there;
    }
    /** Lets go of the places it has got to. */
    private void pass(Body b) {
        while (at < way.size()) {
            HydeRoute.Point to = way.get(at);
            double away = Math.hypot(to.x() - b.x, to.z() - b.z);
            boolean foot = at + 1 < way.size() && (way.get(at + 1).climbs() || way.get(at + 1).leaps());
            if (to.leaps() ? !over(fromX, fromZ, to, b.x, b.z, .5) : to.climbs() ? b.climbing || b.y < to.y() - .3 : foot ? away > .5
                    : away > .5 && !turns(land, fromX, fromZ, to, at + 1 < way.size() ? way.get(at + 1) : null, b.x, b.y, b.z, b.speed) && !over(fromX, fromZ, to, b.x, b.z, 0)) return;
            fromX = to.x();
            fromZ = to.z();
            at++;
        }
    }
    /**
     * Whether to turn for the place after that one now: so far before the bend that it comes out of it on the way and not beside it,
     * where it can cut across, or else no sooner than it takes to be asked.
     */
    static boolean turns(HydeRoute.Land land, double fromX, double fromZ, HydeRoute.Point to, HydeRoute.Point then, double x, double y, double z, double speed) {
        double off = Math.hypot(to.x() - x, to.z() - z);
        if (then == null || off < speed * land.legs().asked()) return off < speed * land.legs().asked();
        double early = early(land.legs(), fromX, fromZ, to, then, speed);
        if (off > early) return false;
        // and never through what the way itself goes round
        double dearest = Math.max(toll(land, to), toll(land, then)) + .6;
        double on = Math.hypot(then.x() - to.x(), then.z() - to.z()), part = Math.min(1, off / Math.max(.1, on));
        return HydeRoute.open(land, x, y, z, to.x() + (then.x() - to.x()) * part, to.z() + (then.z() - to.z()) * part, HydeRoute.REACH, dearest);
    }
    private static double toll(HydeRoute.Land land, HydeRoute.Point at) { return land.toll((int) Math.round(at.x()), (int) Math.round(at.z()), at.y()); }
    private static double early(HydeLegs legs, double fromX, double fromZ, HydeRoute.Point to, HydeRoute.Point then, double speed) {
        double by = Math.toRadians(Math.abs(HydeLocomotion.wrap(yaw(then.x() - to.x(), then.z() - to.z()) - yaw(to.x() - fromX, to.z() - fromZ))));
        return Math.min(8, speed * (legs.asked() + Math.tan(Math.min(by, 2) / 2) / legs.turn().applyAsDouble(speed)));
    }
    /**
     * Whether it has gone by a place on its way from the one before, however far to the side: what it missed it does not turn back
     * for. {@code share}: over a hole, so much of the last of it counts as across.
     */
    static boolean over(double fromX, double fromZ, HydeRoute.Point to, double x, double z, double share) {
        double dx = to.x() - fromX, dz = to.z() - fromZ, far = Math.hypot(dx, dz);
        return far < .05 || (to.x() - x) * dx + (to.z() - z) * dz <= share * far;
    }
    /** So nearly it has to face the way it bounds, in degrees, if a fall can hurt it. */
    private static final double SQUARE = 12;
    /** The most one that a fall can hurt may go at for the bound that comes, so that it comes down where it means to; it stands before the edge until it faces that way. No limit where none comes. */
    static double lip(HydeRoute.Land land, List<HydeRoute.Point> way, int at, double fromX, double fromZ, double x, double z, float faces) {
        int over = at < way.size() && way.get(at).leaps() ? at : at + 1 < way.size() && way.get(at + 1).leaps() ? at + 1 : -1;
        HydeLegs legs = land.legs();
        if (over < 0 || legs.sure()) return Double.MAX_VALUE;
        double edgeX = over == at ? fromX : way.get(at).x(), edgeZ = over == at ? fromZ : way.get(at).z(), left = Math.hypot(edgeX - x, edgeZ - z);
        if (over == at && left < 1.5 && Math.abs(HydeLocomotion.wrap(yaw(way.get(at).x() - edgeX, way.get(at).z() - edgeZ) - faces)) >= SQUARE) return 0;
        return over == at ? legs.run() : Math.sqrt(legs.run() * legs.run() + 2 * legs.sheds() * Math.max(0, left - 1));
    }
    /** Whether to bound now: the edge comes within so many ticks, and at that speed it would not simply run over the hole. */
    static boolean leaps(HydeRoute.Land land, List<HydeRoute.Point> way, int at, double fromX, double fromZ, double x, double z, float faces, double speed, double lead) {
        int over = at < way.size() && way.get(at).leaps() ? at : at + 1 < way.size() && way.get(at + 1).leaps() ? at + 1 : -1;
        if (over < 0) return false;
        HydeRoute.Point to = way.get(over);
        double edgeX = over == at ? fromX : way.get(at).x(), edgeZ = over == at ? fromZ : way.get(at).z();
        double dx = to.x() - edgeX, dz = to.z() - edgeZ, wide = Math.hypot(dx, dz), left = ((edgeX - x) * dx + (edgeZ - z) * dz) / wide;
        // one that a fall can hurt gathers itself at the edge and goes over even from a stand
        if (!land.legs().sure()) return Math.abs(HydeLocomotion.wrap(yaw(dx, dz) - faces)) < SQUARE && left > -.6 && left < Math.max(.45, speed * lead) && Math.hypot(edgeX - x, edgeZ - z) < 5;
        return speed > .4 && speed < wide * .4 && left > -.6 && left < speed * lead && Math.hypot(edgeX - x, edgeZ - z) < 5;
    }
    /** The way a wall is met: along the blocks. */
    static float up(double x, double z, HydeRoute.Point to) {
        double dx = to.x() - x, dz = to.z() - z;
        return Math.abs(dx) >= Math.abs(dz) ? yaw(dx, 0) : yaw(0, dz);
    }

    /** The most it can be going at now and still make what comes: where it has to turn to, the corners after that, and the end. */
    static double bend(List<HydeRoute.Point> way, int at, double goalX, double goalZ, double x, double z, float faces, float yaw) { return bend(way, at, goalX, goalZ, x, z, faces, yaw, false, true); }
    /** {@code lit}: it burns low. {@code stops}: it means to stand at the end, and does not run on from there. */
    static double bend(List<HydeRoute.Point> way, int at, double goalX, double goalZ, double x, double z, float faces, float yaw, boolean lit, boolean stops) { return bend(null, way, at, goalX, goalZ, x, z, faces, yaw, lit, stops); }
    /** How far wide of a corner it may go, in blocks, with that much clear ground outside of it, and twice as many to either side of that. */
    private static final double WIDEST = 1.2, OUTSIDE = 8, ALONG = 5;
    /** What ground right beside a trunk or a wall costs at the least. */
    private static final double BESIDE = 2.1;
    /**
     * How wide of that corner it may go, coming one way and going on the other: by what stands where it would come out. What it goes
     * round is on the inside, and in nobody's way.
     */
    private static double wide(HydeRoute.Land land, HydeRoute.Point p, double inX, double inZ, double outX, double outZ) {
        double in = Math.hypot(inX, inZ), out = Math.hypot(outX, outZ);
        if (land == null || in < .01 || out < .01) return WIDE;
        inX /= in; inZ /= in; outX /= out; outZ /= out;
        double dx = inX - outX, dz = inZ - outZ, by = Math.hypot(dx, dz);
        if (by < .01) return WIDEST;
        dx /= by; dz /= by;
        double y = p.y();
        for (int far = 1; far <= OUTSIDE; far++) {
            y = land.stand((int) Math.round(p.x() + dx * far), (int) Math.round(p.z() + dz * far), y);
            boolean clear = !Double.isNaN(y);
            for (int on = -1; on <= ALONG && clear; on++) {
                double ax = on < 0 ? -inX : outX, az = on < 0 ? -inZ : outZ;
                int x = (int) Math.round(p.x() + dx * far + ax * Math.abs(on) * 2), z = (int) Math.round(p.z() + dz * far + az * Math.abs(on) * 2);
                double stands = land.stand(x, z, y);
                clear = !Double.isNaN(stands) && land.toll(x, z, stands) < BESIDE;
            }
            if (!clear) return WIDE;
        }
        return WIDEST;
    }
    /** How far beside its way it may pass, in blocks, where that only goes from one corner of a block to the next. */
    private static final double BRUSHES = .5;
    /** How many places of the way are taken as one at the most. */
    private static final int STAIRS = 12;
    /**
     * What is left of the way, from where it is, without the small steps of one that goes slantwise over the blocks: at that size every
     * one of them would be a sharp corner, and all of them together are as good as straight.
     */
    static List<HydeRoute.Point> smooth(List<HydeRoute.Point> way, int at, double x, double z) {
        var out = new ArrayList<HydeRoute.Point>();
        for (int i = at; i < way.size(); ) {
            int to = i;
            for (int j = i + 1; j < Math.min(way.size(), i + STAIRS) && !firm(way, j - 1); j++) {
                boolean straight = true;
                double dx = way.get(j).x() - x, dz = way.get(j).z() - z, far = Math.hypot(dx, dz);
                for (int k = i; k < j && straight; k++) {
                    double px = way.get(k).x() - x, pz = way.get(k).z() - z, along = px * dx + pz * dz;
                    straight = far > .5 && along >= 0 && along <= far * far && Math.abs(px * dz - pz * dx) / far <= BRUSHES;
                }
                if (straight) to = j;
            }
            out.add(way.get(to));
            x = way.get(to).x();
            z = way.get(to).z();
            i = to + 1;
        }
        return out;
    }
    /** A place it has to come by itself: the top of a wall or the far side of a hole, and the foot or the edge before that. */
    private static boolean firm(List<HydeRoute.Point> way, int i) {
        return way.get(i).climbs() || way.get(i).leaps() || i + 1 < way.size() && (way.get(i + 1).climbs() || way.get(i + 1).leaps());
    }
    /** {@code land}: what it runs over, for the room it has at each corner; null for none to spare. */
    static double bend(HydeRoute.Land land, List<HydeRoute.Point> way, int at, double goalX, double goalZ, double x, double z, float faces, float yaw, boolean lit, boolean stops) {
        HydeLegs legs = land == null ? HydeLegs.HYDE : land.legs();
        HydeRoute.Point to = way.get(at);
        double far = Math.max(3, Math.hypot(to.x() - x, to.z() - z)), off = Math.toRadians(Math.abs(HydeLocomotion.wrap(yaw - faces))), most = Double.MAX_VALUE;
        double[] nose = ahead(faces);
        double room = wide(land, to, nose[0], nose[1], to.x() - x, to.z() - z);
        if (off > .17) most = Math.max(CREEPS, legs.round((land == null ? far : far + room) / (2 * Math.sin(Math.min(off, Math.PI / 2))))) * (off > Math.PI / 2 ? .5 : 1);
        double fromX = x, fromZ = z, on = 0;
        way = smooth(way, at, x, z);
        for (int i = 0; i < way.size(); i++) {
            HydeRoute.Point p = way.get(i);
            double dx = p.x() - fromX, dz = p.z() - fromZ;
            on += Math.hypot(dx, dz);
            if (i == way.size() - 1) {
                boolean end = Math.hypot(p.x() - goalX, p.z() - goalZ) < NEARLY;
                if (!end || stops) most = Math.min(most, end ? Math.max(CREEPS, Math.sqrt(2 * legs.stops() * on)) : slowing(land, legs.trot(), on, lit));
                break;
            }
            HydeRoute.Point then = way.get(i + 1);
            double corner = then.climbs() ? HydeLocomotion.WALK_SPEED * 1.5
                    : corner(legs, Math.abs(Math.toRadians(HydeLocomotion.wrap(yaw(then.x() - p.x(), then.z() - p.z()) - yaw(dx, dz)))), wide(land, p, dx, dz, then.x() - p.x(), then.z() - p.z()));
            most = Math.min(most, slowing(land, corner, on, lit));
            if (then.climbs()) break;
            fromX = p.x();
            fromZ = p.z();
        }
        return Math.max(CREEPS, most);
    }
    /** How fast a corner of so many radians can be run without going wide of it. */
    static double corner(double by) { return corner(HydeLegs.HYDE, by, WIDE); }
    static double corner(HydeLegs legs, double by, double wide) {
        double half = Math.min(by, 3) / 2;
        return half < .05 ? Double.MAX_VALUE : Math.max(legs.trot(), legs.round(wide / (1 / Math.cos(half) - 1)));
    }
    /** What it may be going at so many blocks before it has to be down to that. */
    private static double slowing(HydeLegs own, double to, double blocks) { return to == Double.MAX_VALUE ? to : Math.sqrt(to * to + 2 * own.sheds() * Math.max(0, blocks)); }
    static double slowing(HydeRoute.Land land, double to, double blocks, boolean lit) {
        HydeLegs own = land == null ? HydeLegs.HYDE : land.legs();
        if (!lit || to == Double.MAX_VALUE) return slowing(own, to, blocks);
        double run = Math.max(to, own.run()), legs = (run * run - to * to) / (2 * own.sheds());
        return blocks <= legs ? slowing(own, to, blocks) : Math.sqrt(run * run + 2 * DAMPS * (blocks - legs));
    }

    private void still(Body b) {
        still = 0;
        stillX = b.x;
        stillY = b.y;
        stillZ = b.z;
    }
    private boolean stuck(Body b) {
        if (Math.abs(b.x - stillX) + Math.abs(b.y - stillY) + Math.abs(b.z - stillZ) > 1.5) still(b);
        if (++still < STUCK) return false;
        still(b);
        return true;
    }

    // ---- an ordinary cruise, which its rider steers

    /** How far ahead one that is only kept at its pace minds the way. */
    private static final int MINDS = 24;
    /** The most it goes at with that before it: down to a run for a wall it climbs, to a trot for one it cannot pass and for a drop with no bottom. */
    public static double minds(HydeRoute.Land land, double x, double y, double z, float yaw) { return minds(land, x, y, z, yaw, false); }
    /** Blocks before a hole at which one that a fall can hurt stands still. */
    private static final double BRINK = 1.4;
    /** The most one that a fall can hurt may go at with what is before it: it has to be able to stand before a hole, and not to fly off a slope. No limit where there is neither. */
    static double brink(HydeRoute.Land land, double x, double y, double z, float yaw, double speed) {
        double[] on = ahead(yaw);
        HydeLegs legs = land.legs();
        double far = Math.min(36, 8 + speed * (legs.asked() + 1) + speed * speed / legs.stops());
        int lastX = (int) Math.round(x), lastZ = (int) Math.round(z), n = 1;
        double[] high = new double[(int) (far * 2) + 2];
        high[0] = y;
        for (double i = .5; i <= far; i += .5) {
            int nx = (int) Math.round(x + on[0] * i), nz = (int) Math.round(z + on[1] * i);
            if (nx != lastX || nz != lastZ) {
                if (!land.known(nx, nz)) break;
                double stands = land.stand(nx, nz, y);
                if (Double.isNaN(stands)) {
                    if (land.hole(nx, nz, y)) high[n++] = Double.NaN;
                    break;
                }
                y = stands;
                lastX = nx;
                lastZ = nz;
            }
            high[n++] = y;
        }
        double hole = Double.isNaN(high[n - 1]) ? (n - 1) * .5 - BRINK : Double.MAX_VALUE;
        for (double pace = Math.max(speed + .05, .15); pace > .06; pace *= .85) if (stands(high, n, hole, pace, legs)) return pace > speed ? Double.MAX_VALUE : pace;
        return 0;
    }
    /** Whether one at such a pace that begins to hold back now comes to a stand without a fall, over land so high every half a block. On its way down from a step it holds nothing back. */
    private static boolean stands(double[] high, int n, double hole, double pace, HydeLegs legs) {
        double y = high[0], top = y, falls = 0, on = 0;
        boolean air = false;
        for (int t = 1; t < 120; t++) {
            if (!air && t > legs.asked()) pace -= legs.stops();
            if (pace <= 0) return true;
            on += pace;
            if (on > hole) return false;
            if (on * 2 >= n) return true;
            double under = high[(int) (on * 2)];
            if (!air) {
                if (under >= y - .01) {
                    y = under;
                    continue;
                }
                air = true;
                top = y;
                falls = 0;
            }
            y -= falls == 0 ? .08 : falls;
            falls = falls == 0 ? .078 : (falls + .08) * .98;
            if (y > under) continue;
            y = under;
            air = false;
            if (top - y > legs.drop()) return false;
        }
        return true;
    }
    /** Whether one that a fall can hurt would run out over a hole on its way round to there: it has to stop first, and turn then. */
    static boolean sweeps(HydeRoute.Land land, double x, double y, double z, float faces, float yaw, double speed) {
        HydeLegs legs = land.legs();
        double left = HydeLocomotion.wrap(yaw - faces), at = faces;
        if (legs.sure() || speed < .15 || Math.abs(left) < 20) return false;
        for (double t = -legs.asked(); t < 40 && Math.abs(left) > 5; t++) {
            if (t >= 0) {
                double by = Math.toDegrees(legs.turn().applyAsDouble(speed));
                by = Math.clamp(left, -by, by);
                at += by;
                left -= by;
                speed = Math.max(legs.trot(), speed - legs.sheds());
            }
            double[] on = ahead((float) at);
            x += on[0] * speed;
            z += on[1] * speed;
            int nx = (int) Math.round(x + on[0]), nz = (int) Math.round(z + on[1]);
            double stands = land.known(nx, nz) ? land.stand(nx, nz, y) : Double.NaN;
            if (Double.isNaN(stands)) return land.known(nx, nz) && land.hole(nx, nz, y);
            y = stands;
        }
        return false;
    }
    /** {@code speed}: what it goes at now. One that a fall can hurt also minds that it does not fly off a slope. */
    public static double minds(HydeRoute.Land land, double x, double y, double z, float yaw, double speed) { return Math.min(minds(land, x, y, z, yaw, false), land.legs().sure() ? Double.MAX_VALUE : brink(land, x, y, z, yaw, speed)); }
    public static double minds(HydeRoute.Land land, double x, double y, double z, float yaw, boolean lit) {
        double[] on = ahead(yaw);
        boolean along = Math.abs(on[0]) >= Math.abs(on[1]);
        int lastX = (int) Math.round(x), lastZ = (int) Math.round(z);
        for (int i = 1; i <= (lit ? MINDS * 2 : MINDS); i++) {
            int nx = (int) Math.round(x + on[0] * i), nz = (int) Math.round(z + on[1] * i);
            if (nx == lastX && nz == lastZ) continue;
            if (!land.known(nx, nz)) break;
            double stands = land.stand(nx, nz, y);
            if (Double.isNaN(stands)) {
                // half a block aside there may well be room
                for (int side = -1; side <= 1 && Double.isNaN(stands); side += 2) stands = land.stand(along ? nx : nx + side, along ? nz + side : nz, y);
            }
            if (Double.isNaN(stands)) {
                int dx = along ? (int) Math.signum(on[0]) : 0, dz = along ? 0 : (int) Math.signum(on[1]);
                boolean climbs = !Double.isNaN(land.ledge(nx, nz, dx, dz, y));
                return land.legs().sure() || !land.hole(nx, nz, y) ? slowing(land, climbs ? land.legs().run() : land.legs().trot(), i - 1.5, lit) : slowing(land, 0, i - BRINK - .5, lit);
            }
            y = stands;
            lastX = nx;
            lastZ = nz;
        }
        return Double.MAX_VALUE;
    }

    /** What to ask of its legs for a pace: how far the reins are given, and which of its gaits. */
    public record Stride(float forward, boolean run, boolean sprint, boolean brake) {
        private static final double HARD = .9;
        public static Stride of(double pace, double speed, double sprint) { return of(pace, speed, sprint, 0); }
        /** {@code burns}: what it makes burning low, 0 when it does not. Above a run its fire carries it, at a share of that. */
        public static Stride of(double pace, double speed, double sprint, double burns) {
            if (pace <= 0) return new Stride(0, false, false, speed > .05);
            // Into a bend it only lets itself fall back; it digs its claws in for what it did not see coming.
            if (speed > pace + HARD) return new Stride(0, false, false, true);
            if (burns > 0 && pace > HydeLocomotion.RUN_SPEED) return new Stride((float) Math.min(1, pace / burns), true, true, false);
            if (pace <= HydeLocomotion.WALK_SPEED) return new Stride((float) (pace / HydeLocomotion.WALK_SPEED), false, false, false);
            if (pace <= HydeLocomotion.RUN_SPEED) return new Stride((float) (pace / HydeLocomotion.RUN_SPEED), true, false, false);
            return new Stride((float) Math.min(1, pace / sprint), true, true, false);
        }
    }

    static float yaw(double dx, double dz) { return (float) Math.toDegrees(Math.atan2(-dx, dz)); }
    static double[] ahead(float yaw) { return new double[]{-Math.sin(Math.toRadians(yaw)), Math.cos(Math.toRadians(yaw))}; }
}
