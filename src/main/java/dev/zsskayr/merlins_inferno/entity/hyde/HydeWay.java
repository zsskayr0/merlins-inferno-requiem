package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How a Hyde gets to a place it can go for at once, an owner that walks on as well: straight there for as long as the ground is open
 * for all of its body, and else round what is in the way, by {@link HydeRoute}. It keeps to that way until the place itself is open
 * before it. For one on its own legs and for one that only holds its rider's pace. Pure Java, no game state.
 */
public final class HydeWay {
    /**
     * Where to run to now, which way that is in the game's degrees, and how fast at the most, in blocks a tick. {@code climbs}: up the
     * wall there. {@code leaps}: over what is before it, now. {@code lost}: over the land it can come no nearer.
     */
    public record Aim(double x, double z, float yaw, double most, boolean climbs, boolean leaps, boolean lost) {}

    /** How far ahead it minds what is in its way at least, and how much further for each block a tick it goes at: no sooner than it has to. */
    private static final double SEES = 7, FURTHER = 9, FURTHER_RIDDEN = 16;
    /** Dearer ground than this it does not run over without a thought: water, and what holds or stings; with a rider also what brushes a trunk. */
    private static final double DEAREST = 2.95, DEAREST_RIDDEN = 2;
    private static final double CLOSE = .35;
    /** More than this it does not turn for a bend it went wide of: from there it looks for another way. */
    private static final float MISSED = 75;
    /** Ticks between two looks, two ways worked out, and two tries where there was none, longer each time. */
    private static final int LOOKS = 3, ANEW = 15, AGAIN = 40, LONGEST = 200, BARRED = 100;
    /** Ticks it may stand, or come no nearer to the next bend, in; and after which it was not asked for and has gone elsewhere. */
    private static final int HELD = 25, FORGETS = 10;
    /** How far the place may move before the way is worked out anew: so much, or that share of what is left. */
    private static final double MOVED = 3, SHARE = .25;
    /** What one on its own legs sheds in a tick, and how much of its pace it slides on for through a turn. */
    private static final double SHEDS = .2, SLIDES = 1.5, WIDE = .25, SLOW = .35;

    private final HydeRoute.Land land;
    /** It has its rider's weight to turn and to stop, as on a cruise. */
    private final boolean ridden;
    private final Map<Long, Double> shut = new HashMap<>();
    private List<HydeRoute.Point> way = List.of();
    private int at, asked = -100, looked = -100, planned = -100, again, held, stood, wary, tries, barred;
    private double fromX, fromZ, goalX, goalZ, nearest, wasX, wasY, wasZ;
    private boolean ended, lit;

    public HydeWay(HydeRoute.Land land, boolean ridden) {
        this.ridden = ridden;
        this.land = new HydeRoute.Land() {
            @Override public double stand(int x, int z, double from) { return land.stand(x, z, from); }
            @Override public double ledge(int x, int z, int dx, int dz, double from) { return land.ledge(x, z, dx, dz, from); }
            @Override public boolean known(int x, int z) { return land.known(x, z); }
            @Override public double fall(double drop) { return land.fall(drop); }
            @Override public int leaps() { return land.leaps(); }
            @Override public boolean hole(int x, int z, double y) { return land.hole(x, z, y); }
            @Override public boolean clears(int x, int z, double y) { return land.clears(x, z, y); }
            @Override public HydeLegs legs() { return land.legs(); }
            @Override public double toll(int x, int z, double y) { return land.toll(x, z, y) + (shut.isEmpty() ? 0 : shut.getOrDefault(key(x, z), 0.0)); }
        };
    }
    private static long key(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }

    /** Whether its rider has it burn low, and it goes at that. */
    public void burns(boolean lit) { this.lit = lit; }

    /** It is on its way round something. */
    public boolean round() { return !ended && at < way.size(); }
    /** The next place on the way round; null when it goes straight. */
    public HydeRoute.Point next() { return round() ? way.get(at) : null; }
    public void end() {
        way = List.of();
        shut.clear();
        at = held = stood = wary = tries = again = 0;
        looked = planned = -100;
        ended = false;
    }

    /** How far ahead a cruise looks for a way on, and how far off its course it goes for one, in degrees. */
    private static final double AHEAD = 60, ASTRAY = 130;
    /** Ticks before the end of the way from which it is worked out further: enough to be slow there if there is no going on. */
    private static final double ON = 14;
    private float set;
    private double outX, outZ;
    private boolean back;
    /** Ticks after which one that cannot climb owns that there is no going on, if it has come no further on its course by then; how far it had come, and when. */
    private static final int STUCK = 300;
    private double gained;
    private float gainedOn;
    private int gainedAt;
    /**
     * Once a tick for one that only holds its rider's course, in the game's degrees: which way to go now, round what is in the way and
     * then back on it; null while nothing is. Where it means to come out stays the same for as long as that takes.
     */
    public Aim holds(double x, double y, double z, float faces, double speed, float course, boolean grounded, int now) {
        double dx = -Math.sin(Math.toRadians(course)), dz = Math.cos(Math.toRadians(course));
        if (!round() || Math.abs(HydeLocomotion.wrap(course - set)) > 8 || (outX - x) * dx + (outZ - z) * dz < 8 + speed * ON) {
            set = course;
            outX = x + dx * AHEAD;
            outZ = z + dz * AHEAD;
        }
        double gains = x * dx + z * dz;
        if (now - asked > FORGETS || now < asked || Math.abs(HydeLocomotion.wrap(course - gainedOn)) > 8 || gains > gained + 1) {
            gainedOn = course;
            gained = gains;
            gainedAt = now;
        } else if (!land.legs().sure() && now - gainedAt > STUCK) {
            asked = now;
            return new Aim(x, z, faces, 0, false, false, true);
        }
        Aim aim = to(x, y, z, faces, speed, outX, outZ, x + dx * AHEAD, z + dz * AHEAD, 1, grounded, now);
        // out of a dead end one that cannot climb goes all the way back, once it has stood in it
        back = round() && !land.legs().sure() && (back || speed < .1);
        return round() && (back || speed < .1 || Math.abs(HydeLocomotion.wrap(aim.yaw - course)) < ASTRAY) ? aim : null;
    }

    /**
     * Once a tick while it wants to be there. {@code faces}: in the game's degrees; {@code speed}: in blocks a tick. {@code near}: so
     * near is there, for whoever it goes to may stand where it has no room itself.
     */
    public Aim to(double x, double y, double z, float faces, double speed, double toX, double toZ, double near, boolean grounded, int now) {
        return to(x, y, z, faces, speed, toX, toZ, toX, toZ, near, grounded, now);
    }
    /** {@code onX}, {@code onZ}: where it runs to once that is open before it. */
    private Aim to(double x, double y, double z, float faces, double speed, double toX, double toZ, double onX, double onZ, double near, boolean grounded, int now) {
        if (now - asked > FORGETS || now < asked) end();
        asked = now;
        // In the air it goes on for where it was going: from up there every step down looks like a hole.
        // Only running down a step it minds the land under it as ever.
        double under = grounded ? y : land.stand((int) Math.round(x), (int) Math.round(z), y);
        if (!grounded && !(round() && (way.get(at).climbs() || way.get(at).leaps())) && y - under < LOW) {
            y = under;
            grounded = true;
        }
        if (!grounded && !(round() && way.get(at).climbs())) {
            pass(x, y, z, speed);
            return aim(x, y, z, faces, speed, toX, toZ, false);
        }
        // On a wall it has hold of, nothing else matters.
        if (round() && way.get(at).climbs() && y > wasY + .05 && y < way.get(at).y() - .1 && Math.hypot(way.get(at).x() - x, way.get(at).z() - z) < 2.5) {
            wasY = y;
            stood = held = 0;
            return aim(x, y, z, faces, speed, toX, toZ, false);
        }
        double left0 = Math.hypot(toX - x, toZ - z), most = Math.max(MOVED, left0 * SHARE), moved = Math.hypot(toX - goalX, toZ - goalZ);
        if (!shut.isEmpty() && now - barred > BARRED) shut.clear(); // it may only have been somebody who stood there
        if (now - looked >= LOOKS) {
            looked = now;
            if (now >= wary && swings(x, y, z, faces, speed, onX, onZ, Math.min(Math.max(0, Math.hypot(onX - x, onZ - z) - near), way.isEmpty() || ridden ? SEES + speed * (ridden ? FURTHER_RIDDEN : FURTHER) : HydeRoute.REACH))) {
                way = List.of();
                at = tries = 0;
                ended = false;
            } else if (now >= planned + ANEW && (now >= again || moved > most) && (way.isEmpty() || ended || moved > most)) plan(x, y, z, faces, speed, toX, toZ, now);
            else cut(x, y, z, faces, speed);
        }
        if (ended || Math.hypot(x - wasX, z - wasZ) + Math.abs(y - wasY) > .6) {
            wasX = x;
            wasY = y;
            wasZ = z;
            stood = 0;
        } else if (++stood > HELD) {
            stood = 0;
            bars(x, z, round() ? HydeJourney.yaw(way.get(at).x() - x, way.get(at).z() - z) : HydeJourney.yaw(toX - x, toZ - z));
            wary = now + AGAIN;
            barred = now;
            way = List.of();
            plan(x, y, z, faces, speed, toX, toZ, now);
        }
        pass(x, y, z, speed);
        if (round() && !way.get(at).climbs()) {
            double left = Math.hypot(way.get(at).x() - x, way.get(at).z() - z);
            if (left < nearest - .25) {
                nearest = left;
                held = 0;
            } else if (++held > HELD || held > 5 && speed < .06 && now > planned + ANEW || held > 4 && now > planned + ANEW && speed > .05
                    && Math.abs(HydeLocomotion.wrap(HydeJourney.yaw(way.get(at).x() - x, way.get(at).z() - z) - faces)) > MISSED) plan(x, y, z, faces, speed, toX, toZ, now);
        }
        return aim(x, y, z, faces, speed, toX, toZ, true);
    }
    private Aim aim(double x, double y, double z, float faces, double speed, double toX, double toZ, boolean grounded) {
        if (!round() && HydeJourney.sweeps(land, x, y, z, faces, HydeJourney.yaw(toX - x, toZ - z), speed)) return new Aim(toX, toZ, faces, 0, false, false, ended);
        if (!round()) return new Aim(toX, toZ, HydeJourney.yaw(toX - x, toZ - z), minds(x, y, z, faces, speed, ended ? land.legs().trot() : Double.MAX_VALUE), false, false, ended);
        HydeRoute.Point to = way.get(at);
        if (to.climbs()) {
            float up = HydeJourney.up(x, z, to);
            // square on, from wherever before it it stands
            boolean along = Math.abs(to.x() - x) >= Math.abs(to.z() - z);
            return new Aim(along ? to.x() : x, along ? z : to.z(), up, HydeLocomotion.RUN_SPEED, true, false, false);
        }
        double[] on = ridden && grounded && !to.leaps() ? HydeJourney.along(land, fromX, fromZ, to, x, y, z, speed) : new double[]{to.x(), to.z()};
        float yaw = HydeJourney.yaw(on[0] - x, on[1] - z);
        if (!to.leaps() && HydeJourney.sweeps(land, x, y, z, faces, yaw, speed)) return new Aim(to.x(), to.z(), faces, 0, false, false, false);
        double most = ridden ? HydeJourney.bend(land, way, at, toX, toZ, x, z, faces, yaw, lit, false) : bend(x, z, faces, speed);
        if (to.leaps()) most = Math.max(most, land.legs().run());
        else if (at + 1 >= way.size() || !way.get(at + 1).leaps()) most = minds(x, y, z, faces, speed, most);
        if (grounded) most = Math.min(most, HydeJourney.lip(land, way, at, fromX, fromZ, x, z, faces));
        return new Aim(to.x(), to.z(), yaw, most, false, HydeJourney.leaps(land, way, at, fromX, fromZ, x, z, faces, speed, ridden ? land.legs().asked() + .3 : 1), false);
    }
    /** One that a fall can hurt also looks to where it faces, whatever its way is. */
    private double minds(double x, double y, double z, float faces, double speed, double most) { return land.legs().sure() ? most : Math.min(most, HydeJourney.brink(land, x, y, z, faces, speed)); }
    /** The most it may go at to make the bends that come on its own legs. */
    private double bend(double x, double z, float faces, double speed) {
        // what it has not turned to yet it slides past
        double by0 = Math.toRadians(Math.abs(HydeLocomotion.wrap(HydeJourney.yaw(way.get(at).x() - x, way.get(at).z() - z) - faces)));
        double most = speed > SLOW ? corner(by0) : Double.MAX_VALUE, on = 0, fromX = x, fromZ = z;
        for (int i = at; i + 1 < way.size(); i++) {
            HydeRoute.Point p = way.get(i), then = way.get(i + 1);
            double dx = p.x() - fromX, dz = p.z() - fromZ;
            on += Math.hypot(dx, dz);
            double by = Math.toRadians(Math.abs(HydeLocomotion.wrap(HydeJourney.yaw(then.x() - p.x(), then.z() - p.z()) - HydeJourney.yaw(dx, dz))));
            double corner = then.climbs() ? HydeLocomotion.RUN_SPEED : corner(by);
            if (corner < Double.MAX_VALUE) most = Math.min(most, Math.sqrt(corner * corner + 2 * SHEDS * Math.max(0, on - 1)));
            if (then.climbs()) break;
            fromX = p.x();
            fromZ = p.z();
        }
        return most;
    }

    private static double corner(double by) { return by < .15 ? Double.MAX_VALUE : Math.max(SLOW, WIDE / (SLIDES * Math.sin(Math.min(by, Math.PI / 2)))); }

    private void plan(double x, double y, double z, float faces, double speed, double toX, double toZ, int now) {
        var kept = ridden ? HydeJourney.onward(land, way, at, x, y, z, faces, speed) : List.<HydeRoute.Point>of();
        if (kept.isEmpty()) {
            fromX = x;
            fromZ = z;
        } else {
            x = kept.getLast().x();
            y = kept.getLast().y();
            z = kept.getLast().z();
        }
        goalX = toX;
        goalZ = toZ;
        planned = now;
        way = new ArrayList<>(kept);
        way.addAll(HydeRoute.search(land, x, y, z, toX, toZ, ridden ? AHEAD : HydeRoute.REACH).way());
        at = 0;
        nearest = Double.MAX_VALUE;
        held = 0;
        ended = way.isEmpty();
        boolean nearer = !ended && Math.hypot(way.getLast().x() - toX, way.getLast().z() - toZ) < Math.hypot(toX - x, toZ - z) - 2;
        tries = nearer ? 0 : tries + 1;
        again = now + (nearer ? ANEW : Math.min(LONGEST, AGAIN * tries));
    }
    private void turns(int to) {
        if (to > at) {
            fromX = way.get(to - 1).x();
            fromZ = way.get(to - 1).z();
        }
        at = to;
        nearest = Double.MAX_VALUE;
        held = 0;
    }
    /** Lets go of the places it has got to; at the end of the way it works out the next stretch. */
    private void pass(double x, double y, double z, double speed) {
        while (round()) {
            HydeRoute.Point to = way.get(at);
            boolean last = at + 1 >= way.size();
            HydeRoute.Point then = last ? null : way.get(at + 1);
            double off = Math.hypot(to.x() - x, to.z() - z);
            if (to.climbs()) {
                if (y < to.y() - .3) return;
            } else if (to.leaps()) {
                if (!HydeJourney.over(fromX, fromZ, to, x, z, .5)) return;
            } else if (then != null && then.climbs()) {
                if (off > .6) return;
            } else if (then != null && then.leaps()) {
                if (off > Math.max(.8, speed)) return;
            } else if (off > CLOSE && !HydeJourney.over(fromX, fromZ, to, x, z, 0) && (ridden ? !HydeJourney.turns(land, fromX, fromZ, to, then, x, y, z, speed)
                    : off > Math.max(.6, speed * 1.2) || off > speed * .6 && !last && !open(x, y, z, then.x(), then.z(), 4))) return;
            turns(at + 1);
            if (last) {
                way = List.of();
                at = 0;
                looked = planned = -100; // on from here
                again = 0;
            }
        }
    }
    /** Past a bend, once the one after it is open before it. */
    private void cut(double x, double y, double z, float faces, double speed) {
        for (int i = Math.min(way.size() - 1, at + 2); i > at; i--) {
            HydeRoute.Point to = way.get(i);
            boolean bound = false;
            for (int j = at; j <= i; j++) bound |= way.get(j).climbs() || way.get(j).leaps();
            if (bound || !swings(x, y, z, faces, speed, to.x(), to.z(), HydeRoute.REACH)) continue;
            turns(i);
            return;
        }
    }
    /** So little over the ground it is only running down a step. */
    private static final double LOW = 2.5;
    /** Degrees it comes round by in a tick with a rider's weight on it. */
    private static final double SWINGS = 9;
    /** Whether that is open before it, and still is once it has turned there: until then it goes on for where it faces. */
    private boolean swings(double x, double y, double z, float faces, double speed, double toX, double toZ, double sees) {
        double off = Math.abs(HydeLocomotion.wrap(HydeJourney.yaw(toX - x, toZ - z) - faces)), slides = speed * off / (land.legs() == HydeLegs.HYDE ? SWINGS : Math.toDegrees(land.legs().turn().applyAsDouble(speed))) / 2;
        if (!open(x, y, z, toX, toZ, sees)) return false;
        if (!ridden || slides < .4) return true;
        double outX = x - Math.sin(Math.toRadians(faces)) * slides, outZ = z + Math.cos(Math.toRadians(faces)) * slides, stands = HydeRoute.height(land, x, y, z, outX, outZ);
        return !Double.isNaN(stands) && open(outX, stands, outZ, toX, toZ, sees);
    }
    private boolean open(double x, double y, double z, double toX, double toZ, double sees) { return HydeRoute.open(land, x, y, z, toX, toZ, sees, ridden ? DEAREST_RIDDEN : DEAREST); }
    /** Whatever holds it there, it is no way. */
    private void bars(double x, double z, float yaw) {
        double ax = -Math.sin(Math.toRadians(yaw)), az = Math.cos(Math.toRadians(yaw));
        for (int i = 1; i <= 2; i++) for (int side = -1; side <= 1; side++)
            shut.merge(key((int) Math.round(x + ax * i - az * side), (int) Math.round(z + az * i + ax * side)), 12.0, Double::sum);
    }
}
