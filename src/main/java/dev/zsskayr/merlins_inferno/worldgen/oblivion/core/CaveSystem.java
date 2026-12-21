package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveShape.Passage;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveShape.Room;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveShape.Shaft;

/**
 * One cave network: chambers grown one from another, the galleries between them, its lava and its ways in. It is connected
 * because no chamber is added without a way to one already there, and it is dropped whole if no way in can be found. It
 * stays inside its own cell of the plan, so a column only ever asks one network of each scale.
 *
 * <p>All positions are on the warped plan of {@link OblivionCaves}; only the surface above is looked up in the real one.
 */
public final class CaveSystem {
    /** Width of a network's cell, the greatest first. */
    public static final int[] CELL = {2800, 1300, 360};
    public static final int MEGA = 0, LARGE = 1, SMALL = 2, SCALES = 3;
    private static final double[] CHANCE = {0.9, 0.9, 0.7};
    private static final int BIN = 64;
    /** Rock kept between a hollow and the surface, or the bed of whatever lava lies there. */
    static final int ROOF = 14;
    /** The steepest a way climbs, in blocks of height for one of length. */
    private static final double CLIMB = 0.36;

    public enum Entrance {
        HILLSIDE, COAST, RAMP, COLLAPSE, PIT, RAVINE;

        /** False for a drop. */
        public boolean walkable() {
            return this != COLLAPSE && this != PIT;
        }
    }

    /** A way in, at its real place: the ground there, and how far down the chamber it leads to lies. */
    public record Mouth(Entrance kind, int x, int z, int ground, int depth) {
    }

    /** Lava standing in a chamber up to {@code level}. */
    public record Lake(double x, double z, double radius, int level, double depth, double salt) {
        static final double SHORE = 18.0;

        /** The farthest this lake and its raised shore reach from its centre. */
        double extent() {
            return radius * 1.25 + SHORE;
        }
    }

    public final int scale;
    public final List<Room> rooms = new ArrayList<>();
    public final List<Passage> passages = new ArrayList<>();
    public final List<Shaft> shafts = new ArrayList<>();
    public final List<Lake> lakes = new ArrayList<>();
    public final List<Mouth> mouths = new ArrayList<>();

    private final OblivionCaves caves;
    private final SplittableRandom random;
    private final double x0, z0, size;
    private final boolean red, shut, carnal, sanguoria;
    private final OblivionColumn column = new OblivionColumn();
    private final double[] p = new double[2];
    private CaveShape[][] bins;
    private Lake[][] lakeBins;
    private int binCount;

    private static final CaveShape[] NONE = {};
    private static final Lake[] NO_LAKES = {};

    CaveSystem(OblivionCaves caves, int scale, int cx, int cz, long hash) {
        this.caves = caves;
        this.scale = scale;
        this.size = CELL[scale];
        this.x0 = cx * size;
        this.z0 = cz * size;
        this.random = new SplittableRandom(hash);
        this.carnal = Noise.unit(Noise.hash(hash, scale, 0, 962)) < (scale == MEGA ? 0.32 : scale == LARGE ? 0.16 : 0.0);
        this.sanguoria = !carnal && Noise.unit(Noise.hash(hash, scale, 0, 963)) < (scale == MEGA ? 0.10 : scale == LARGE ? 0.12 : 0.0);
        if (random.nextDouble() < CHANCE[scale] && grow()) {
            enter();
            if (mouths.isEmpty()) {
                rooms.clear();
                passages.clear();
            } else {
                index();
                flood();
            }
        }
        shut = mouths.stream().noneMatch(m -> m.kind.walkable());
        red = !shut && !carnal && Noise.unit(Noise.hash(hash, scale, 0, 961)) < (scale == MEGA ? 0.65 : scale == LARGE ? 0.3 : 0.0);
        index();
    }

    public boolean exists() {
        return !rooms.isEmpty();
    }

    /** True for a network cut in Carmite from end to end, however high it climbs: most of the great ones, some of the rest. */
    public boolean red() {
        return red;
    }

    /**
     * True for a network that is one great Carnal Heap: flesh from end to end, its chambers wider than any other's and run
     * together into halls whose far wall is out of sight, with ravines cut down to it from the surface.
     */
    public boolean carnal() {
        return carnal && exists();
    }

    /** True for one of the few networks grown through with Red Lyrium from end to end: the Sanguoria Caves. */
    public boolean sanguoria() {
        return sanguoria && exists();
    }

    /** True for a network no one walks out of, only climbs: it is kept out of the Carmite. */
    public boolean shut() {
        return shut;
    }

    CaveShape[] shapes(double x, double z) {
        return rooms.isEmpty() ? NONE : bins[bin(x, z)];
    }

    Lake[] lakes(double x, double z) {
        return lakes.isEmpty() ? NO_LAKES : lakeBins[bin(x, z)];
    }

    private int bin(double x, double z) {
        return Math.min(binCount - 1, (int) ((z - z0) / BIN)) * binCount + Math.min(binCount - 1, (int) ((x - x0) / BIN));
    }

    private double between(double lo, double hi) {
        return lo + (hi - lo) * random.nextDouble();
    }

    // --------------------------------------------------------------------------------------------------------- growth

    /** The temper of the whole network, drawn once, so no two regions are the same mix. */
    private double tall, pillars, wet, reach, broken;

    private boolean grow() {
        tall = between(0.75, 1.35);
        pillars = random.nextDouble() < 0.85 ? between(0.4, 1.0) : 0.0;
        if (carnal) {
            tall = Math.max(tall, 1.1);
            pillars *= 0.35; // few, so the eye runs the length of a hall
        }
        wet = random.nextDouble() < 0.75 ? between(0.15, 0.6) : 0.0;
        reach = between(0.25, 0.6);
        broken = random.nextDouble();
        int target = scale == MEGA ? random.nextInt(26, 52) : scale == LARGE ? random.nextInt(8, 20) : random.nextInt(2, 8);
        target = carnal ? target * 4 / 3 : target;
        for (int i = 0; i < 12 && rooms.isEmpty(); i++) {
            double x = x0 + size * between(0.3, 0.7), z = z0 + size * between(0.3, 0.7), r = radius(true);
            double start = scale == MEGA ? caves.lowest + between(5, 40) : scale == LARGE ? between(caves.lowest + 8, 85) : Double.NaN;
            if (elevation(x, z) > 0.03) {
                Room room = room(null, x, z, r, start);
                if (room != null) {
                    rooms.add(room);
                }
            }
        }
        if (rooms.isEmpty()) {
            return false;
        }
        for (int tries = 0; tries < target * 7 && rooms.size() < target; tries++) {
            branch();
        }
        loops();
        return true;
    }

    private double radius(boolean great) {
        double roll = great ? 0 : random.nextDouble();
        if (carnal) {
            return scale == MEGA ? (roll < 0.4 ? between(140, 250) : roll < 0.8 ? between(80, 140) : between(40, 80))
                    : roll < 0.4 ? between(70, 120) : roll < 0.8 ? between(40, 70) : between(20, 40);
        }
        if (scale == MEGA) {
            return roll < 0.24 ? between(95, 180) : roll < 0.55 ? between(52, 95) : roll < 0.82 ? between(26, 52) : between(13, 26);
        }
        if (scale == LARGE) {
            return roll < 0.25 ? between(45, 85) : roll < 0.6 ? between(24, 45) : between(11, 24);
        }
        return roll < 0.3 ? between(13, 26) : between(6, 13);
    }

    /** A chamber at a place, as tall as its width and the rock above allow, or null where it cannot be. */
    private Room room(Room from, double x, double z, double r, double floor) {
        double stretch = between(1.0, 1.4), a = r * stretch, b = r / stretch;
        if (!inside(x, z, a)) {
            return null;
        }
        double roof = lowest(x, z, r * 1.25) - ROOF - 2;
        double height = Math.min(caves.lowest < 0 ? 185.0 : 150.0, scale == SMALL ? 5 + r * between(0.4, 0.9) : 9 + r * between(0.42, 0.95) * tall);
        double least = Math.max(5.0, height * 0.45), ground = caves.lowest + 2;
        if (Double.isNaN(floor)) {
            floor = roof - height - between(0, 60);
        }
        if (from == null) {
            floor = Math.max(ground, Math.min(floor, roof - least));
        }
        if (floor < ground || floor + least > roof) {
            return null;
        }
        height = Math.min(height, roof - floor);
        double below = floor - caves.lowest;
        double sink = r > 40 && random.nextDouble() < 0.45 ? Math.min(below, between(8, 14 + 0.12 * height + 0.06 * r)) : 0;
        double terrace = r > 45 && random.nextDouble() < 0.55 ? Math.min(0.32 * height, between(8, 30)) : 0;
        double gorge = r > 60 && sink == 0 && random.nextDouble() < 0.6 * broken ? Math.min(below, between(9, 24)) : 0;
        Room made = new Room(caves.walls, between(0, 512), x, z, a, b, between(0, Math.PI), floor, height, sink, terrace, gorge, pillars);
        return fits(made, from) && clear(made) ? made : null;
    }

    /** Grows one chamber from another: mostly right beside it, so the two are one, and otherwise at the end of a gallery. */
    private void branch() {
        Room from = rooms.get(random.nextDouble() < reach ? rooms.size() - 1 : random.nextInt(rooms.size()));
        double r = radius(false), angle = between(0, 2 * Math.PI), dx = Math.cos(angle), dz = Math.sin(angle);
        boolean fused = random.nextDouble() < (carnal ? 0.85 : scale == SMALL ? 0.4 : 0.62);
        double gap = fused ? 0 : scale == MEGA ? between(40, 190) : scale == LARGE ? between(30, 130) : between(16, 60);
        double apart = from.reach(dx, dz) + (fused ? r * between(0.45, 0.95) : r + gap);
        double drop = fused ? between(-8, 8) : between(0.35, 1.0) * CLIMB * gap * (random.nextBoolean() ? 1 : -1);
        if (from.floor + drop < caves.lowest + 2) {
            drop = -drop;
        }
        double x = from.x + dx * apart, z = from.z + dz * apart;
        Room room = elevation(x, z) < -0.2 ? null : room(from, x, z, r, from.floor + drop);
        if (room == null) {
            return;
        }
        // a throat as wide as a valley between two lobes; elsewhere anything from a crawl to a hall
        double narrow = Math.min(from.radius(), r), lower = Math.min(from.height, room.height);
        double width = fused ? 0.5 * narrow : r < 34 && random.nextDouble() < 0.5 ? between(2.6, 4.5) : Math.min(0.7 * narrow, between(6.5, 20.0));
        double height = fused ? 0.7 * lower : Math.min(0.85 * lower, width * between(1.1, 2.0) + 2.5);
        Passage way = passage(from, room, width, height, fused ? 0 : between(-0.35, 0.35));
        if (way != null) {
            rooms.add(room);
            passages.add(way);
        }
    }

    /** A second way round between chambers that happen to lie near each other. */
    private void loops() {
        int made = 0, most = rooms.size() / 4;
        for (int i = 0; i < rooms.size(); i++) {
            for (int j = i + 2; j < rooms.size() && made < most; j++) {
                Room a = rooms.get(i), b = rooms.get(j);
                double gap = Math.hypot(a.x - b.x, a.z - b.z) - a.radius() - b.radius();
                if (gap < 12 || gap > size * 0.09 || Math.abs(a.floor - b.floor) > CLIMB * gap || random.nextDouble() > 0.35) {
                    continue;
                }
                double width = between(3.0, 12.0);
                Passage way = passage(a, b, width, width * between(1.2, 1.9) + 2.5, between(-0.3, 0.3));
                if (way != null) {
                    passages.add(way);
                    made++;
                }
            }
        }
    }

    /** A way from well inside one chamber to well inside another; all its climb lies between their walls. Null when blocked. */
    private Passage passage(Room a, Room b, double width, double height, double bend) {
        double dx = b.x - a.x, dz = b.z - a.z, far = Math.hypot(dx, dz);
        dx /= far;
        dz /= far;
        double ea = a.reach(dx, dz), eb = b.reach(dx, dz), from = 0.5 * ea, to = far - 0.5 * eb;
        if (to - from < 4) {
            from = 0.2 * far;
            to = 0.8 * far;
        }
        int n = Math.max(5, Math.min(22, (int) ((to - from) / 14)));
        double[] x = new double[n], z = new double[n], f = new double[n], h = new double[n], w = new double[n];
        double side = bend * Math.max(0, far - ea - eb), climbFrom = 0.85 * ea, climbTo = far - 0.85 * eb;
        if (climbTo - climbFrom < Math.abs(b.floor - a.floor) * 2.5) {
            climbFrom = from; // side by side: the slope takes up the whole of the way
            climbTo = to;
        }
        double phase = between(0, 2 * Math.PI), beat = (to - from) / between(38, 75), swing = width > 5 ? 0.45 : 0.2;
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), d = from + (to - from) * t, off = side * (Math.sin(Math.PI * t) + 0.35 * Math.sin(3 * Math.PI * t + phase) * Math.sin(Math.PI * t));
            x[i] = a.x + dx * d - dz * off;
            z[i] = a.z + dz * d + dx * off;
            double climb = Math.max(0, Math.min(1, (d - climbFrom) / (climbTo - climbFrom)));
            f[i] = a.floor + (b.floor - a.floor) * climb;
            // funnels at both ends, so a gallery opens into a chamber instead of piercing its wall
            double flare = 1.0 + 0.7 * Math.pow(Math.abs(2 * t - 1), 3);
            double pulse = 1.0 + swing * Math.sin(phase + beat * t * 2 * Math.PI);
            w[i] = width * flare * pulse;
            h[i] = height * (0.8 + 0.2 * flare) * (0.6 + 0.4 * pulse);
            h[i] = Math.min(h[i], lowest(x[i], z[i], w[i] * 1.2) - ROOF - 1 - f[i]);
            if (h[i] < Math.min(5.0, height * 0.6) || !inside(x[i], z[i], w[i])) {
                return null;
            }
        }
        Passage made = new Passage(caves.walls, between(0, 512), x, z, f, h, w, 0);
        return fits(made, a, b) ? made : null;
    }

    private boolean inside(double x, double z, double r) {
        double edge = r * CaveShape.REACH + 4;
        return x - edge > x0 && x + edge < x0 + size && z - edge > z0 && z + edge < z0 + size;
    }

    /** Heights that can share a place: the same floor, or rock enough between the two. */
    private static boolean agree(double f1, double h1, double f2, double h2) {
        return Math.abs(f1 - f2) < 9 || f1 > f2 + h2 + 12 || f2 > f1 + h1 + 12;
    }

    private boolean fits(Room room, Room except) {
        for (Room o : rooms) {
            if (o != except && Math.hypot(o.x - room.x, o.z - room.z) < CaveShape.REACH * (o.a + room.a) && !agree(o.floor, o.height, room.floor, room.height)) {
                return false;
            }
        }
        for (Passage way : passages) {
            for (int i = 0; i < way.x.length; i++) {
                if (Math.hypot(way.x[i] - room.x, way.z[i] - room.z) < CaveShape.REACH * (room.a + way.radius[i])
                        && !agree(way.floor[i], way.height[i], room.floor, room.height)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean fits(Passage way, Room a, Room b) {
        for (int i = 0; i < way.x.length; i++) {
            double x = way.x[i], z = way.z[i], f = way.floor[i], h = way.height[i], r = way.radius[i];
            for (Room o : rooms) {
                if (o != a && o != b && Math.hypot(x - o.x, z - o.z) < CaveShape.REACH * (o.a + r) && !agree(f, h, o.floor, o.height)) {
                    return false;
                }
            }
            for (Passage o : passages) {
                for (int j = 0; j < o.x.length; j++) {
                    if (Math.hypot(x - o.x[j], z - o.z[j]) < 1.2 * (o.radius[j] + r) && !agree(f, h, o.floor[j], o.height[j])) {
                        return false;
                    }
                }
            }
            if (caves.occupied(scale, x, z, f, f + h) || caves.occupied(scale, x + r, z, f, f + h) || caves.occupied(scale, x - r, z, f, f + h)
                    || caves.occupied(scale, x, z + r, f, f + h) || caves.occupied(scale, x, z - r, f, f + h)) {
                return false;
            }
        }
        return true;
    }

    /** True when no greater network has a hollow where this chamber would be. */
    private boolean clear(Room room) {
        for (int i = 0; i < 25 && scale != MEGA; i++) {
            double r = i == 0 ? 0 : room.a * (i < 9 ? 0.5 : i < 17 ? 0.95 : 1.35), t = i * Math.PI / 4;
            if (caves.occupied(scale, room.x + Math.cos(t) * r, room.z + Math.sin(t) * r, room.floor - room.sink - room.gorge, room.floor + room.height)) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------------------------------------------- the surface

    private double elevation(double x, double z) {
        caves.unwarp(x, z, p);
        return caves.world.elevation(p[0], p[1]);
    }

    private void surface(double x, double z) {
        caves.unwarp(x, z, p);
        caves.world.sample((int) Math.floor(p[0]), (int) Math.floor(p[1]), column);
    }

    /** The lowest ground, or bed, over a disc of the plan. */
    private double lowest(double x, double z, double r) {
        surface(x, z);
        double low = column.top;
        int rings = r > 60 ? 3 : r > 10 ? 2 : 1;
        for (int ring = 1; ring <= rings; ring++) {
            for (int i = 0; i < 8; i++) {
                double t = (i + 0.5 * (ring & 1)) * Math.PI / 4;
                surface(x + Math.cos(t) * r * ring / rings, z + Math.sin(t) * r * ring / rings);
                low = Math.min(low, column.top);
            }
        }
        return low;
    }

    /** No lava of the surface, and no shore, within a distance. */
    private boolean dry(double x, double z, double r) {
        int n = (int) Math.ceil(r / 4.0); // close enough together that no stream slips through
        // far apart first and closer on each pass: where there is lava, it is mostly found at once
        for (int step = 8; step >= 1; step /= 2) {
            for (int j = -n; j <= n; j++) {
                for (int i = -n; i <= n; i++) {
                    if ((i + n) % step != 0 || (j + n) % step != 0 || step < 8 && (i + n) % (2 * step) == 0 && (j + n) % (2 * step) == 0) {
                        continue;
                    }
                    double dx = i * r / n, dz = j * r / n;
                    if (dx * dx + dz * dz <= r * r) {
                        surface(x + dx, z + dz);
                        if (column.lava != OblivionColumn.LAVA_NONE || column.elevation < 0.002) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------------- ways in

    private void enter() {
        if (carnal) {
            int ravines = scale == MEGA ? random.nextInt(2, 4) : 1;
            for (int i = 0; i < 900 && mouths.size() < ravines; i++) {
                ravine();
            }
        }
        if (random.nextDouble() < (scale == MEGA ? 0.65 : 0.2)) {
            fall(scale == MEGA && random.nextDouble() < 0.3 ? 2 : 1);
        }
        int want = scale == MEGA ? random.nextInt(4, 8) : scale == LARGE ? random.nextInt(1, 4) : random.nextDouble() < 0.25 ? 2 : 1;
        int tries = scale == SMALL ? 60 : scale == LARGE ? 260 : 600;
        for (int i = 0; i < tries && mouths.size() < want; i++) {
            tunnel(i < tries * 0.75);
        }
        // a great network can always be walked into; only a small one may open by a pit alone
        int least = scale == MEGA ? 2 : scale == LARGE ? 1 : 0;
        for (int i = 0; i < 500 && mouths.stream().filter(m -> m.kind.walkable()).count() < least; i++) {
            tunnel(false);
        }
        if (mouths.isEmpty() || scale == MEGA && mouths.stream().noneMatch(m -> m.kind.walkable())) {
            mouths.clear();
            shafts.clear();
            if (scale != MEGA) {
                fall(1);
            }
        }
    }

    /** A way down from the surface. Asks for a slope to walk into at first, and settles for a ramp in open ground later. */
    private void tunnel(boolean slopeOnly) {
        Room to = rooms.get(random.nextInt(rooms.size()));
        double angle = between(0, 2 * Math.PI), dx = Math.cos(angle), dz = Math.sin(angle), edge = to.reach(dx, dz);
        double out = scale == SMALL ? between(25, 150) : between(50, caves.lowest < 0 ? 560 : 380), mx = to.x + dx * (edge + out), mz = to.z + dz * (edge + out);
        if (!inside(mx, mz, 20)) {
            return;
        }
        surface(mx, mz);
        int ground = column.top, px = (int) Math.floor(p[0]), pz = (int) Math.floor(p[1]);
        double elevation = column.elevation;
        if (column.lava != OblivionColumn.LAVA_NONE || elevation < 0.006 || column.volcano > 0) {
            return;
        }
        for (Mouth m : mouths) {
            if (Math.hypot(m.x - px, m.z - pz) < (scale == SMALL ? 70 : 160)) {
                return;
            }
        }
        surface(mx - dx * 22, mz - dz * 22);
        double rise = (column.top - ground) / 22.0; // how the ground climbs along the way in
        Entrance kind = rise > (elevation < 0.05 ? 0.13 : 0.2) ? elevation < 0.05 ? Entrance.COAST : Entrance.HILLSIDE : Entrance.RAMP;
        if (kind == Entrance.RAMP && slopeOnly) {
            return;
        }
        double width = scale == MEGA ? between(7.5, 14) : scale == LARGE ? between(4.5, 9) : between(2.6, 5), height = width * between(1.1, 1.5) + 3;
        double length = out + 0.5 * edge, down = ground - to.floor, steep = 0.44;
        // down to the chamber's floor by the farthest its ragged wall can come out to meet the way
        double arrive = Math.max(0.5 * out, out - CaveShape.RAGGED * edge);
        double cover = height + ROOF + 4, first = kind == Entrance.RAMP ? cover / steep : 0;
        double later = kind == Entrance.RAMP ? (down - cover) / (arrive - first) : down / arrive;
        if (later < 0 || later > steep || first >= arrive) {
            return;
        }
        int n = Math.max(8, Math.min(40, (int) (length / 11)));
        double[] x = new double[n], z = new double[n], f = new double[n], h = new double[n], w = new double[n];
        double bend = between(-0.22, 0.22) * out, phase = between(0, 2 * Math.PI), beat = 2 * Math.PI / between(40, 70);
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), d = t * length, off = bend * Math.sin(Math.PI * t) * Math.sin(Math.PI * t);
            x[i] = mx - dx * d - dz * off;
            z[i] = mz - dz * d + dx * off;
            double climb = Math.min(d, arrive);
            f[i] = ground - 0.5 - (kind == Entrance.RAMP ? climb < first ? climb * steep : cover + (climb - first) * later : climb * later);
            w[i] = width * (1.0 + 0.5 * Math.pow(Math.max(0, 1 - d / 30), 2) + 0.5 * Math.pow(t, 6) + 0.25 * Math.sin(phase + beat * d));
            h[i] = height;
            if (!inside(x[i], z[i], w[i])) {
                return;
            }
        }
        // the dearest question, whether the ground around the mouth is dry, is asked last and only of ways that would do
        int covered = -1;
        for (int i = 0; i < n; i++) {
            if (lowest(x[i], z[i], w[i] * 1.2) - f[i] - h[i] >= ROOF) {
                covered = covered < 0 ? i : covered;
            } else if (covered >= 0 || i / (n - 1.0) * length > 100) {
                return;
            }
        }
        if (covered < 0) {
            return;
        }
        boolean fits = fits(new Passage(caves.walls, 0, x, z, f, h, w, covered), to, null);
        for (int i = 0; i < covered; i++) {
            if (!dry(x[i], z[i], w[i] * 1.35 + 18)) {
                return;
            }
        }
        Passage way = new Passage(caves.walls, between(0, 512), x, z, f, h, w, covered);
        if (fits) {
            passages.add(way);
            mouths.add(new Mouth(kind, px, pz, ground, ground - (int) to.floor));
        }
    }

    /**
     * A ravine of the Carnal Heap that goes all the way down: a gash that deepens as it runs, until rock closes over it and
     * it goes on as a tall cleft to the floor of a chamber.
     */
    private void ravine() {
        Room to = rooms.get(random.nextInt(rooms.size()));
        double angle = between(0, 2 * Math.PI), dx = Math.cos(angle), dz = Math.sin(angle), edge = to.reach(dx, dz);
        double out = between(220, scale == MEGA ? 620 : 420), mx = to.x + dx * (edge + out), mz = to.z + dz * (edge + out);
        if (!inside(mx, mz, 30)) {
            return;
        }
        surface(mx, mz);
        int ground = column.top, px = (int) Math.floor(p[0]), pz = (int) Math.floor(p[1]);
        if (column.lava != OblivionColumn.LAVA_NONE || column.elevation < 0.02 || column.volcano > 0 || column.belt > 0.5) {
            return;
        }
        for (Mouth m : mouths) {
            if (Math.hypot(m.x - px, m.z - pz) < 260) {
                return;
            }
        }
        double width = scale == MEGA ? between(7, 11) : between(5, 8), height = Math.min(46.0, width * between(2.6, 3.8));
        double length = out + 0.5 * edge, arrive = Math.max(0.5 * out, out - CaveShape.RAGGED * edge), slope = (ground - 1.5 - to.floor) / arrive;
        if (slope < 0.12 || slope > 0.42) {
            return;
        }
        int n = Math.max(12, Math.min(60, (int) (length / 10)));
        double[] x = new double[n], z = new double[n], f = new double[n], h = new double[n], w = new double[n], g = new double[n];
        double bend = between(-0.28, 0.28) * out, phase = between(0, 2 * Math.PI), beat = 2 * Math.PI / between(50, 90);
        int open = -1;
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), d = t * length, off = bend * Math.sin(Math.PI * t) * Math.sin(Math.PI * t) + 9.0 * Math.sin(phase + beat * d) * Math.sin(Math.PI * t);
            x[i] = mx - dx * d - dz * off;
            z[i] = mz - dz * d + dx * off;
            f[i] = ground - 1.5 - Math.min(d, arrive) * slope;
            w[i] = width * (1.0 + 0.3 * Math.sin(phase * 3 + beat * 1.7 * d) + 0.5 * Math.pow(t, 6));
            h[i] = height;
            if (!inside(x[i], z[i], w[i] + 24)) {
                return;
            }
            g[i] = lowest(x[i], z[i], w[i] * 1.35);
            if (open < 0) {
                if (g[i] - f[i] - h[i] >= ROOF + 4) {
                    open = i; // rock enough to stand over a cleft from here on
                } else if (column.lava != OblivionColumn.LAVA_NONE || column.volcano > 0 || g[i] < f[i] - 3) {
                    return;
                }
            } else if (g[i] - f[i] - h[i] < ROOF) {
                return; // the ground dips again further on: no ravine comes up twice
            }
        }
        if (open < 6 || open > n - 3) {
            return;
        }
        // no wall where the sky ends: the lips lean in from both sides and meet in a thin arch, and the vault comes down from
        // there to the height of the cleft over the next stretch
        int taper = Math.min(n - 2 - open, Math.max(4, (int) Math.round(80.0 * (n - 1) / length))), mouth = open + taper;
        for (int k = 0; k < taper; k++) {
            int i = open + k;
            h[i] = Noise.lerp(g[i] - f[i] + 8.0, height, Noise.smoothstep(0.0, 1.0, k / (double) taper));
        }
        Passage way = new Passage(caves.walls, between(0, 512), x, z, f, h, w, mouth, open, g);
        if (!fits(way, to, null)) {
            return;
        }
        for (int i = 0; i <= mouth; i++) {
            if (!dry(x[i], z[i], w[i] * 1.35 + 20)) {
                return;
            }
        }
        passages.add(way);
        mouths.add(new Mouth(Entrance.RAVINE, px, pz, ground, ground - (int) to.floor));
    }

    /** Roofs fallen in over the greater chambers, and narrow pits over the small ones. */
    private void fall(int count) {
        for (int tries = 0; tries < 40 && count > 0; tries++) {
            Room over = rooms.get(random.nextInt(rooms.size()));
            boolean pit = scale == SMALL || over.radius() < 45;
            if (pit && scale == MEGA) {
                continue;
            }
            double r = pit ? between(3.5, 7) : between(0.2, 0.42) * over.b, angle = between(0, 2 * Math.PI), off = between(0, 0.35) * over.b;
            double x = over.x + Math.cos(angle) * off, z = over.z + Math.sin(angle) * off;
            surface(x, z);
            int ground = column.top, px = (int) Math.floor(p[0]), pz = (int) Math.floor(p[1]);
            if (column.volcano > 0 || column.belt > 0.5 || ground - over.floor > (pit ? 70 : 150)) {
                continue;
            }
            boolean blocked = false;
            for (int i = 0; i < 9 && !blocked; i++) {
                double t = i * Math.PI / 4, d = i == 0 ? 0 : r * 1.4;
                blocked = caves.occupied(scale, x + Math.cos(t) * d, z + Math.sin(t) * d, over.floor, ground);
            }
            if (blocked || !dry(x, z, r * 1.4 + 22)) {
                continue;
            }
            shafts.add(new Shaft(caves.walls, between(0, 512), x, z, r, over.floor - over.sink, pit ? 1.5 : Math.min(14, 0.35 * r)));
            mouths.add(new Mouth(pit ? Entrance.PIT : Entrance.COLLAPSE, px, pz, ground, ground - (int) over.floor));
            count--;
        }
    }

    // ---------------------------------------------------------------------------------------------------------- lakes

    private void flood() {
        CaveColumn hollow = new CaveColumn();
        for (Room room : rooms) {
            if (room.b < 11 || room.gorge > 0 || random.nextDouble() > wet * (room.sink > 0 ? 1.7 : 1.0)) {
                continue;
            }
            double r = room.b * between(0.28, 0.55), angle = between(0, 2 * Math.PI), off = between(0, 0.15) * room.b;
            lake(room, room.x + Math.cos(angle) * off, room.z + Math.sin(angle) * off, r, hollow);
        }
    }

    /** Fills part of a chamber to the lowest point of the shore around it, where that shore is level enough and nothing lies beneath. */
    private void lake(Room room, double x, double z, double r, CaveColumn hollow) {
        for (Lake o : lakes) {
            if (Math.hypot(o.x - x, o.z - z) < 1.3 * (o.radius + r) + 2 * Lake.SHORE) {
                return;
            }
        }
        for (Shaft s : shafts) {
            if (Math.hypot(s.x - x, s.z - z) < 1.35 * (s.radius + r) + Lake.SHORE) {
                return;
            }
        }
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, found = 0;
        for (int i = 0; i < 40; i++) {
            double d = i < 20 ? r * 1.05 : r * 1.25 + 8, t = i * Math.PI / 10;
            caves.unwarp(x + Math.cos(t) * d, z + Math.sin(t) * d, p);
            int px = (int) Math.floor(p[0]), pz = (int) Math.floor(p[1]);
            caves.world.sample(px, pz, column);
            caves.hollows(this, px, pz, column, hollow);
            for (int k = 0; k < hollow.count; k++) {
                if (hollow.ceiling[k] > room.floor && hollow.floor[k] > room.floor - room.sink - 26 && hollow.floor[k] < room.floor + 26) {
                    low = Math.min(low, hollow.floor[k]);
                    high = Math.max(high, hollow.floor[k]);
                    found++;
                    break;
                }
            }
        }
        double depth = Math.min(8.0, 2.0 + 0.09 * r);
        if (found < 14 || high - low > 24 || low - depth < caves.lowest) {
            return;
        }
        for (Room o : rooms) {
            if (o != room && o.floor < low - 9 && o.floor + o.height > low - depth - 14
                    && Math.hypot(o.x - x, o.z - z) < CaveShape.REACH * o.a + 1.3 * r + Lake.SHORE) {
                return;
            }
        }
        for (Passage way : passages) {
            for (int i = 0; i < way.x.length; i++) {
                if (way.floor[i] < low - 9 && way.floor[i] + way.height[i] > low - depth - 14
                        && Math.hypot(way.x[i] - x, way.z[i] - z) < CaveShape.REACH * way.radius[i] + 1.3 * r + Lake.SHORE) {
                    return;
                }
            }
        }
        lakes.add(new Lake(x, z, r, low, depth, between(0, 512)));
    }

    // ---------------------------------------------------------------------------------------------------------- index

    private void index() {
        if (rooms.isEmpty()) {
            return;
        }
        binCount = (int) Math.ceil(size / BIN);
        bins = new CaveShape[binCount * binCount][];
        lakeBins = new Lake[binCount * binCount][];
        Arrays.fill(bins, NONE);
        Arrays.fill(lakeBins, NO_LAKES);
        List<CaveShape> all = new ArrayList<>(rooms);
        all.addAll(passages);
        all.addAll(shafts);
        for (CaveShape s : all) {
            put(bins, s, s.minX, s.maxX, s.minZ, s.maxZ);
        }
        for (Lake l : lakes) {
            double r = l.extent() + 2;
            put(lakeBins, l, l.x - r, l.x + r, l.z - r, l.z + r);
        }
    }

    private <T> void put(T[][] into, T what, double minX, double maxX, double minZ, double maxZ) {
        for (int j = clamp((minZ - z0) / BIN); j <= clamp((maxZ - z0) / BIN); j++) {
            for (int i = clamp((minX - x0) / BIN); i <= clamp((maxX - x0) / BIN); i++) {
                T[] old = into[j * binCount + i], more = Arrays.copyOf(old, old.length + 1);
                more[old.length] = what;
                into[j * binCount + i] = more;
            }
        }
    }

    private int clamp(double v) {
        return Math.max(0, Math.min(binCount - 1, (int) Math.floor(v)));
    }
}
