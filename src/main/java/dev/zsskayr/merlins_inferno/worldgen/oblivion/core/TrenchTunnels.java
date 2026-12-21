package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The tunnels hung in the Soul Lava of the Scalding Deep: square halls of dressed stone between stations, each station
 * at its own height, stairs between them, stretches that gave way, and mines where a tunnel meets the trench wall.
 *
 * <p>The world is cut in regions; a region's stations and the ways between them are planned together, once, and no way
 * leaves its region, so every chunk that asks gets the same answer. Stations stand under the road ruins that cross a
 * trench and, where the trench is wide and no road passes, on pylons of their own. Ways run square to the world: out of
 * one station along one axis, a turn in an elbow room, into the other along the other axis.
 */
public final class TrenchTunnels {
    /** What a tunnel is made of; the Minecraft side gives each its block. */
    public enum Block {
        AIR, BRICKS, SMALL_BRICKS, POLISHED, CHISELED, CARMITE, CARMITE_BRICKS, RAW_CARMITE, HELLGLASS, SOUL_MAGMA, SOUL_LAVA,
        STAIRS_NORTH, STAIRS_EAST, STAIRS_SOUTH, STAIRS_WEST, CHAIN, LANTERN, LANTERN_UP, CHEST, LOG, PLANKS, RAIL_X, RAIL_Z,
        EBONY, RUBBLE,
        /** The lower half of a step: a flight climbs half a block at a time. */
        SLAB,
        /** The rough rock a mine is driven through. */
        ROCK,
        /** A guard rail. */
        WALL,
        /** A gate that opens to a touch and holds what is hostile. */
        GATE,
        /** The worn masonry of a road ruin's pier. */
        PIER,
        /** The road down the middle of a hall, worn as the old roads are; and the lower half of a step of it. */
        TARMAC, TARMAC_SLAB,
        /** A stair hung upside down under what is above it, its whole side to the north, east, south or west. */
        HANG_NORTH, HANG_EAST, HANG_SOUTH, HANG_WEST
    }

    public interface Sink {
        void set(int x, int y, int z, Block block);
    }

    /** The top of the solid ground of a column. */
    public interface Ground {
        int top(int x, int z);
    }

    public static final int REGION = 2048;
    /** Floors keep to steps of this, the height of one flight. */
    public static final int FLIGHT = 6;
    /** The highest floor a station takes: its roof stays under the top of the Soul Lava. */
    public static final int HIGHEST = 48;
    /** How far the bed must lie under a station's floor, and under a hall's. */
    static final int STATION_CLEAR = 14, HALL_CLEAR = 8;
    static final int STATION_HALF = 23, ELBOW_HALF = 13, HALL_HALF = 13, BAY = 12;
    private static final int PYLON_CELL = 400, EDGE = 64, REACH = 1100;
    private static final String[] SPIRAL = {"CCCCC", "....C", "CCC.C", "C.C.C", "C...C", "CCCCC", "....."};

    private final OblivionWorld world;
    private final RoadRuins roads;
    private final long seed;
    private final ConcurrentHashMap<Long, Network> networks = new ConcurrentHashMap<>(), interiors = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, List<Link>> linksX = new ConcurrentHashMap<>(), linksZ = new ConcurrentHashMap<>();
    private final ThreadLocal<OblivionColumn> column = ThreadLocal.withInitial(OblivionColumn::new);

    public TrenchTunnels(OblivionWorld world, RoadRuins roads, long seed) {
        this.world = world;
        this.roads = roads;
        this.seed = seed ^ 0x54_55_4E_4E_45_4CL;
    }

    private double unit(long a, long b, long salt) {
        return Noise.unit(Noise.hash(seed, a, b, salt));
    }

    /** The bed under the Soul Lava, or a height no tunnel clears where the column is not open trench. */
    private int bed(int x, int z) {
        OblivionColumn c = column.get();
        world.sample(x, z, c);
        return c.lava == OblivionColumn.LAVA_OCEAN && c.trench > 0.5 ? c.top : 1000;
    }

    // ------------------------------------------------------------------------------------------------ the plan

    /** A station: its middle, the height of its floor, and the road ruin above it if there is one. */
    public static final class Station extends Piece {
        public final int x, z, y;
        /** The road's deck when a hollow pier comes down into the station, else {@link RoadRuins#NONE}. */
        public final int deck;
        /** Whether that road runs east to west. */
        boolean roadX;
        public final boolean underRoad;
        final long hash;
        /** North, east, south, west: what leaves through each side. */
        final boolean[] open = new boolean[4];

        Station(int x, int z, int y, boolean underRoad, int deck, long hash) {
            super(x - STATION_HALF, z - STATION_HALF, x + STATION_HALF, z + STATION_HALF);
            this.x = x;
            this.z = z;
            this.y = y;
            this.underRoad = underRoad;
            this.deck = deck;
            this.hash = hash;
        }

        boolean linked() {
            return open[0] || open[1] || open[2] || open[3];
        }

        @Override
        void paint(Canvas cv) {
            paintStation(cv, this);
        }
    }

    /** Everything planned for one region. */
    public static final class Network {
        public final List<Station> stations = new ArrayList<>();
        public final List<Leg> legs = new ArrayList<>();
        public final List<Mine> mines = new ArrayList<>();
        public final List<Piece> pieces = new ArrayList<>();
        /** The straight runs taken: x0, z0, x1, z1. */
        final List<int[]> runs = new ArrayList<>();
        /** Each way between two stations, with what was built for it. */
        final List<Way> ways = new ArrayList<>();
    }

    private record Way(Station a, Station b, List<Piece> pieces) {
    }

    public abstract static class Piece {
        public final int minX, minZ, maxX, maxZ;

        Piece(int minX, int minZ, int maxX, int maxZ) {
            this.minX = minX;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxZ = maxZ;
        }

        abstract void paint(Canvas cv);
    }

    public Network network(int rx, int rz) {
        if (networks.size() > 64) {
            networks.clear();
        }
        return networks.computeIfAbsent(key(rx, rz), k -> whole(rx, rz));
    }

    private static long key(int rx, int rz) {
        return (long) rx << 32 ^ rz & 0xFFFFFFFFL;
    }

    /** What a region plans by itself, before the halls that cross its borders. */
    private Network interior(int rx, int rz) {
        if (interiors.size() > 256) {
            interiors.clear();
        }
        return interiors.computeIfAbsent(key(rx, rz), k -> plan(rx, rz));
    }

    /** A hall from a station of one region straight to a station of the next. */
    private record Link(Leg leg, int ax, int az, int sideA, int bx, int bz, int sideB, int[] run) {
    }

    /**
     * The halls across the border between a region and the next one east ({@code alongX}) or south: stations in line
     * across it, as those under one road are. Only the two regions' own plans decide them, so both sides agree; a hall
     * to the south gives way to one to the east.
     */
    private List<Link> links(int rx, int rz, boolean alongX) {
        ConcurrentHashMap<Long, List<Link>> map = alongX ? linksX : linksZ;
        if (map.size() > 256) {
            map.clear();
        }
        return map.computeIfAbsent(key(rx, rz), k -> {
            Network a = interior(rx, rz), b = alongX ? interior(rx + 1, rz) : interior(rx, rz + 1);
            List<Station> all = new ArrayList<>(a.stations);
            all.addAll(b.stations);
            List<int[]> runs = new ArrayList<>(a.runs);
            runs.addAll(b.runs);
            if (!alongX) {
                for (int dx = -1; dx <= 0; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        for (Link link : links(rx + dx, rz + dz, true)) {
                            runs.add(link.run);
                        }
                    }
                }
            }
            List<Piece> mines = new ArrayList<>(a.mines);
            mines.addAll(b.mines);
            List<Station[]> pairs = new ArrayList<>();
            for (Station p : a.stations) {
                for (Station q : b.stations) {
                    if (p.deck != RoadRuins.NONE && q.deck != RoadRuins.NONE && (alongX ? p.z == q.z : p.x == q.x)
                            && Math.abs(p.x - q.x) + Math.abs(p.z - q.z) <= REACH) {
                        pairs.add(new Station[] {p, q});
                    }
                }
            }
            pairs.sort(Comparator.<Station[]>comparingInt(p -> Math.abs(p[0].x - p[1].x) + Math.abs(p[0].z - p[1].z))
                    .thenComparingInt(p -> p[0].x).thenComparingInt(p -> p[0].z));
            List<Link> out = new ArrayList<>();
            List<Station> used = new ArrayList<>();
            for (Station[] pair : pairs) {
                Station p = pair[0], q = pair[1];
                int sideP = alongX ? 1 : 2, sideQ = alongX ? 3 : 0;
                int[] run = {p.x, p.z, q.x, q.z};
                if (p.open[sideP] || q.open[sideQ] || used.contains(p) || used.contains(q) || blocked(all, runs, run, p, q)) {
                    continue;
                }
                boolean clear = true;
                for (Piece mine : mines) {
                    clear &= run[0] - 30 > mine.maxX || run[2] + 30 < mine.minX || run[1] - 30 > mine.maxZ || run[3] + 30 < mine.minZ;
                }
                Leg leg = clear ? straightLeg(p, q) : null;
                if (leg != null) {
                    used.add(p);
                    used.add(q);
                    runs.add(run);
                    out.add(new Link(leg, p.x, p.z, sideP, q.x, q.z, sideQ, run));
                }
            }
            return out;
        });
    }

    /** A region's plan with the halls across its four borders. */
    private Network whole(int rx, int rz) {
        Network in = interior(rx, rz), net = new Network();
        net.legs.addAll(in.legs);
        net.mines.addAll(in.mines);
        net.pieces.addAll(in.pieces);
        for (Station s : in.stations) {
            Station copy = new Station(s.x, s.z, s.y, s.underRoad, s.deck, s.hash);
            copy.roadX = s.roadX;
            System.arraycopy(s.open, 0, copy.open, 0, 4);
            net.stations.add(copy);
        }
        List<Link> links = new ArrayList<>(links(rx, rz, true));
        links.addAll(links(rx - 1, rz, true));
        links.addAll(links(rx, rz, false));
        links.addAll(links(rx, rz - 1, false));
        for (Link link : links) {
            net.legs.add(link.leg);
            net.pieces.add(link.leg);
            for (Station s : net.stations) {
                if (s.x == link.ax && s.z == link.az) {
                    s.open[link.sideA] = true;
                }
                if (s.x == link.bx && s.z == link.bz) {
                    s.open[link.sideB] = true;
                }
            }
        }
        // a station no hall reached is not built, unless a tower comes down to it
        net.stations.removeIf(s -> !s.linked() && s.deck == RoadRuins.NONE);
        net.pieces.addAll(net.stations);
        return net;
    }

    /** The nearest tower to a place: its middle and the height of its road, or null when none stands within reach. */
    public int[] nearestTower(int x, int z, int reach) {
        int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
        int[] best = null;
        long bestD = Long.MAX_VALUE;
        for (int r = 0, found = -1; r <= reach && (found < 0 || r <= found + 1); r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (Station s : network(rx + dx, rz + dz).stations) {
                        long d = (long) (s.x - x) * (s.x - x) + (long) (s.z - z) * (s.z - z);
                        if (s.deck != RoadRuins.NONE && d < bestD) {
                            bestD = d;
                            best = new int[] {s.x, s.deck, s.z};
                            found = found < 0 ? r : found;
                        }
                    }
                }
            }
        }
        return best;
    }

    /** Lays every tunnel block that falls in a rectangle of the world. */
    public void paint(int minX, int minZ, int maxX, int maxZ, Ground ground, Sink sink) {
        Canvas cv = null;
        for (int rx = Math.floorDiv(minX, REGION); rx <= Math.floorDiv(maxX, REGION); rx++) {
            for (int rz = Math.floorDiv(minZ, REGION); rz <= Math.floorDiv(maxZ, REGION); rz++) {
                for (Piece piece : network(rx, rz).pieces) {
                    if (piece.minX <= maxX && piece.maxX >= minX && piece.minZ <= maxZ && piece.maxZ >= minZ) {
                        if (cv == null) {
                            cv = new Canvas(sink, ground, minX, minZ, maxX, maxZ, seed);
                        }
                        cv.keep = null;
                        piece.paint(cv);
                    }
                }
            }
        }
    }

    private Network plan(int rx, int rz) {
        Network net = new Network();
        int x0 = rx * REGION + EDGE, z0 = rz * REGION + EDGE, x1 = (rx + 1) * REGION - 1 - EDGE, z1 = (rz + 1) * REGION - 1 - EDGE;
        List<RoadRuins.Group> groups = new ArrayList<>();
        roads.near(x0, z0, x1, z1, groups);
        // the towers of the long roads first, so nothing takes their place
        groups.sort(Comparator.<RoadRuins.Group, Boolean>comparing(g -> !g.holdsTower()).thenComparingLong(RoadRuins.Group::id));
        for (RoadRuins.Group group : groups) {
            if (group.ofLongRoad() && !group.holdsTower()) {
                continue;
            }
            int deck = roads.deck(group);
            int mid = group.piers() / 2, x = group.pierX(mid), z = group.pierZ(mid);
            // a tower stands where a road still reaches it: under a ruin of two piers or more
            if (deck != RoadRuins.NONE && group.piers() >= 2 && x >= x0 && x <= x1 && z >= z0 && z <= z1) {
                station(net, x, z, true, deck, group.id(), group.alongX());
            }
        }
        for (int cz = Math.floorDiv(z0, PYLON_CELL); cz <= Math.floorDiv(z1, PYLON_CELL); cz++) {
            for (int cx = Math.floorDiv(x0, PYLON_CELL); cx <= Math.floorDiv(x1, PYLON_CELL); cx++) {
                int x = cx * PYLON_CELL + 50 + (int) (300 * unit(cx, cz, 11)), z = cz * PYLON_CELL + 50 + (int) (300 * unit(cx, cz, 12));
                if (x >= x0 && x <= x1 && z >= z0 && z <= z1) {
                    station(net, x, z, false, RoadRuins.NONE, Noise.hash(seed, cx, cz, 13), false);
                }
            }
        }
        List<Station> s = net.stations;
        List<int[]> pairs = new ArrayList<>();
        for (int i = 0; i < s.size(); i++) {
            for (int j = i + 1; j < s.size(); j++) {
                int d = Math.abs(s.get(i).x - s.get(j).x) + Math.abs(s.get(i).z - s.get(j).z);
                if (d <= REACH) {
                    pairs.add(new int[] {d, i, j});
                }
            }
        }
        pairs.sort(Comparator.<int[]>comparingInt(p -> p[0]).thenComparingInt(p -> p[1]).thenComparingInt(p -> p[2]));
        List<int[]> runs = net.runs;
        for (int[] pair : pairs) {
            Station a = s.get(pair[1]), b = s.get(pair[2]);
            boolean nearer = false;
            for (Station c : s) {
                if (c != a && c != b && Math.max(Math.abs(c.x - a.x) + Math.abs(c.z - a.z), Math.abs(c.x - b.x) + Math.abs(c.z - b.z)) < pair[0]) {
                    nearer = true;
                    break;
                }
            }
            if (nearer) {
                continue;
            }
            if (a.x == b.x || a.z == b.z) {
                straight(net, runs, a, b);
                continue;
            }
            boolean first = unit(pair[1], pair[2], 21) < 0.5;
            if (!route(net, runs, a, b, first)) {
                route(net, runs, a, b, !first);
            }
        }
        // whatever still stands alone takes the nearest station it can reach, whoever else is nearer
        for (int[] pair : pairs) {
            Station a = s.get(pair[1]), b = s.get(pair[2]);
            if (a.linked() && b.linked()) {
                continue;
            }
            if (a.x == b.x || a.z == b.z) {
                straight(net, runs, a, b);
            } else if (!route(net, runs, a, b, false)) {
                route(net, runs, a, b, true);
            }
        }
        // every run of halls has a tower to come down by: what hangs together without one is not built
        int[] root = new int[s.size()];
        for (int i = 0; i < root.length; i++) {
            root[i] = i;
        }
        for (Way way : net.ways) {
            int a = s.indexOf(way.a), b = s.indexOf(way.b);
            while (root[a] != a) {
                a = root[a];
            }
            while (root[b] != b) {
                b = root[b];
            }
            root[a] = b;
        }
        boolean[] towered = new boolean[root.length];
        int[] of = new int[root.length];
        for (int i = 0; i < root.length; i++) {
            int r = i;
            while (root[r] != r) {
                r = root[r];
            }
            of[i] = r;
            towered[r] |= s.get(i).deck != RoadRuins.NONE;
        }
        for (Way way : net.ways) {
            if (!towered[of[s.indexOf(way.a)]]) {
                net.pieces.removeAll(way.pieces);
                net.legs.removeAll(way.pieces);
            }
        }
        List<Station> kept = new ArrayList<>();
        for (int i = 0; i < root.length; i++) {
            if (towered[of[i]]) {
                kept.add(s.get(i));
            }
        }
        s.clear();
        s.addAll(kept);
        collectors(net, rx, rz);
        return net;
    }

    /** Whether a station, and so a tower, can stand at a place: open trench under it, deep enough, clear of a region's edge. */
    static boolean towerStands(OblivionWorld world, int x, int z, OblivionColumn c) {
        int ix = Math.floorMod(x, REGION), iz = Math.floorMod(z, REGION);
        if (ix < EDGE || ix > REGION - 1 - EDGE || iz < EDGE || iz > REGION - 1 - EDGE) {
            return false;
        }
        for (int dx = -STATION_HALF; dx <= STATION_HALF; dx += STATION_HALF) {
            for (int dz = -STATION_HALF; dz <= STATION_HALF; dz += STATION_HALF) {
                world.sample(x + dx, z + dz, c);
                if (c.lava != OblivionColumn.LAVA_OCEAN || c.trench <= 0.5 || c.top + STATION_CLEAR > HIGHEST) {
                    return false;
                }
            }
        }
        return true;
    }

    private void station(Network net, int x, int z, boolean underRoad, int deck, long hash, boolean roadX) {
        int bed = 0;
        for (int dx = -STATION_HALF; dx <= STATION_HALF; dx += STATION_HALF) {
            for (int dz = -STATION_HALF; dz <= STATION_HALF; dz += STATION_HALF) {
                bed = Math.max(bed, bed(x + dx, z + dz));
            }
        }
        int low = Math.floorDiv(bed + STATION_CLEAR + FLIGHT - 1, FLIGHT) * FLIGHT;
        if (low > HIGHEST) {
            return;
        }
        for (Station other : net.stations) {
            if (Math.abs(other.x - x) < (underRoad ? 150 : 210) && Math.abs(other.z - z) < (underRoad ? 150 : 210)) {
                return;
            }
        }
        int y = low + FLIGHT * (int) (((HIGHEST - low) / FLIGHT + 1) * unit(x, z, 14));
        Station made = new Station(x, z, y, underRoad, underRoad ? deck : RoadRuins.NONE, hash);
        made.roadX = roadX;
        net.stations.add(made);
    }

    /** Two stations in line, as those under one road are: one hall straight from the one to the other. */
    private boolean straight(Network net, List<int[]> runs, Station a, Station b) {
        boolean alongX = a.z == b.z;
        int sideA = alongX ? (b.x > a.x ? 1 : 3) : (b.z > a.z ? 2 : 0), sideB = sideA + 2 & 3;
        int[] run = {Math.min(a.x, b.x), Math.min(a.z, b.z), Math.max(a.x, b.x), Math.max(a.z, b.z)};
        if (a.open[sideA] || b.open[sideB] || blocked(net.stations, runs, run, a, b)) {
            return false;
        }
        Leg leg = straightLeg(a, b);
        if (leg == null) {
            return false;
        }
        a.open[sideA] = true;
        b.open[sideB] = true;
        runs.add(run);
        net.legs.add(leg);
        net.pieces.add(leg);
        net.ways.add(new Way(a, b, List.of(leg)));
        return true;
    }

    /** The hall straight from a station to another in line with it, or null where it cannot be built. */
    private Leg straightLeg(Station a, Station b) {
        boolean alongX = a.z == b.z;
        int d = alongX ? b.x - a.x : b.z - a.z, len = Math.abs(d) - 2 * (STATION_HALF + 1) + 1;
        int sideA = alongX ? (d > 0 ? 1 : 3) : (d > 0 ? 2 : 0);
        if (len < 3 * BAY + 3 || Math.abs((b.y - a.y) / FLIGHT) > (len - 3) / BAY - 2) {
            return null;
        }
        long h = Noise.hash(seed, a.x * 31L + a.z, b.x * 31L + b.z, 23);
        Leg leg = leg(a, sideA, len, a.y, b.y, h, true);
        return leg != null ? leg : leg(a, sideA, len, a.y, b.y, h, false);
    }

    /** One way between two stations: out of {@code a} along x (or z when {@code turned}), an elbow, into {@code b}. */
    private boolean route(Network net, List<int[]> runs, Station a, Station b, boolean turned) {
        int dx = b.x - a.x, dz = b.z - a.z;
        int need = STATION_HALF + 1 + ELBOW_HALF + 1 + 3 * BAY + 3;
        if (Math.abs(dx) < need || Math.abs(dz) < need) {
            return false;
        }
        int ex = turned ? a.x : b.x, ez = turned ? b.z : a.z; // the elbow
        int sideA = turned ? (dz > 0 ? 2 : 0) : (dx > 0 ? 1 : 3), sideB = turned ? (dx > 0 ? 3 : 1) : (dz > 0 ? 0 : 2);
        if (a.open[sideA] || b.open[sideB]) {
            return false;
        }
        int[] runA = {Math.min(a.x, ex), Math.min(a.z, ez), Math.max(a.x, ex), Math.max(a.z, ez)};
        int[] runB = {Math.min(b.x, ex), Math.min(b.z, ez), Math.max(b.x, ex), Math.max(b.z, ez)};
        if (blocked(net.stations, runs, runA, a, b) || blocked(net.stations, runs, runB, a, b)) {
            return false;
        }
        int lenA = Math.abs(turned ? dz : dx) - (STATION_HALF + 1) - ELBOW_HALF, lenB = Math.abs(turned ? dx : dz) - (STATION_HALF + 1) - ELBOW_HALF;
        int flights = (b.y - a.y) / FLIGHT, baysA = (lenA - 3) / BAY, baysB = (lenB - 3) / BAY;
        if (Math.abs(flights) > baysA + baysB - 4) {
            return false;
        }
        int share = Math.round(flights * (float) baysA / (baysA + baysB));
        share = Math.max(-(baysA - 2), Math.min(baysA - 2, share));
        if (Math.abs(flights - share) > baysB - 2) {
            share = flights - Integer.signum(flights - share) * (baysB - 2);
        }
        int ey = a.y + share * FLIGHT;
        long h = Noise.hash(seed, a.x * 31L + a.z, b.x * 31L + b.z, 22);
        Leg legA = leg(a, sideA, lenA, a.y, ey, h, true), legB = leg(b, sideB, lenB, b.y, ey, h + 1, true);
        legA = legA != null ? legA : leg(a, sideA, lenA, a.y, ey, h, false);
        legB = legB != null ? legB : leg(b, sideB, lenB, b.y, ey, h + 1, false);
        if (legA == null || legB == null || bed(ex, ez) > ey - HALL_CLEAR) {
            return false;
        }
        a.open[sideA] = true;
        b.open[sideB] = true;
        runs.add(runA);
        runs.add(runB);
        net.legs.add(legA);
        net.legs.add(legB);
        net.pieces.add(legA);
        net.pieces.add(legB);
        Elbow elbow = new Elbow(ex, ez, ey, sideA + 2 & 3, sideB + 2 & 3, h);
        net.pieces.add(elbow);
        net.ways.add(new Way(a, b, List.of(legA, legB, elbow)));
        return true;
    }

    /** Whether a straight run would cut through another, or pass too near a station it does not serve. */
    private static boolean blocked(List<Station> stations, List<int[]> runs, int[] run, Station a, Station b) {
        int m = 40;
        for (int[] o : runs) {
            if (run[0] - m <= o[2] && run[2] + m >= o[0] && run[1] - m <= o[3] && run[3] + m >= o[1]) {
                return true;
            }
        }
        for (Station c : stations) {
            if (c != a && c != b && c.x >= run[0] - 60 && c.x <= run[2] + 60 && c.z >= run[1] - 60 && c.z <= run[3] + 60) {
                return true;
            }
        }
        return false;
    }

    /** A hall out of a station's side, or null where the bed stands in its way. */
    private Leg leg(Station from, int side, int len, int y0, int y1, long hash, boolean ruins) {
        int dir = side == 0 ? 3 : side == 1 ? 0 : side == 2 ? 1 : 2;
        int ox = from.x + (side == 1 ? STATION_HALF + 1 : side == 3 ? -STATION_HALF - 1 : 0), oz = from.z + (side == 2 ? STATION_HALF + 1 : side == 0 ? -STATION_HALF - 1 : 0);
        Leg leg = new Leg(ox, oz, dir, len, y0, hash);
        int n = leg.bays, flights = (y1 - y0) / FLIGHT;
        int[] roomDown = new int[n]; // the bed under each bay
        for (int i = 0; i < n; i++) {
            int t = leg.first + i * BAY + BAY / 2, b = 0;
            for (int u = -HALL_HALF; u <= HALL_HALF; u += HALL_HALF) {
                b = Math.max(b, bed(Canvas.wx(ox, dir, t, u), Canvas.wz(oz, dir, t, u)));
            }
            roomDown[i] = b;
        }
        int[] kind = leg.kind;
        // the flights the two ends ask for, in two or three places along the way
        int k = Math.abs(flights), places = k == 0 ? 0 : Math.min(k, n >= 9 ? 3 : n >= 5 ? 2 : 1);
        for (int p = 0, left = k; p < places; p++) {
            int here = (left + places - p - 1) / (places - p), at = 1 + (int) ((n - 2 - k) * (p + 0.5 + 0.6 * (Noise.unit(Noise.hash(hash, p, n, 1)) - 0.5)) / places) + (k - left);
            at = Math.max(1, Math.min(n - 1 - left, at));
            for (int j = 0; j < here; j++) {
                while (at < n && kind[at] != Leg.HALL) {
                    at++;
                }
                if (at >= n) {
                    return null;
                }
                kind[at++] = flights > 0 ? Leg.UP : Leg.DOWN;
            }
            left -= here;
        }
        // a dip or a rise of its own, where the way is long enough
        if (ruins && n >= 8 + k) {
            int depth = 1 + (int) (2 * Noise.unit(Noise.hash(hash, n, 2, 2)));
            boolean down = Noise.unit(Noise.hash(hash, n, 3, 3)) < 0.5 || Math.max(y0, y1) + depth * FLIGHT > 54;
            for (int tries = 0; tries < 6; tries++) {
                int i = 1 + (int) ((n - 2 * depth - 3) * Noise.unit(Noise.hash(hash, tries, 4, 4))), span = depth + 1 + (int) (4 * Noise.unit(Noise.hash(hash, tries, 5, 5)));
                int j = i + depth + span;
                if (j + depth >= n - 1) {
                    continue;
                }
                boolean free = true;
                for (int q = i; q < j + depth; q++) {
                    free &= kind[q] == Leg.HALL;
                }
                if (free) {
                    for (int q = 0; q < depth; q++) {
                        kind[i + q] = down ? Leg.DOWN : Leg.UP;
                        kind[j + q] = down ? Leg.UP : Leg.DOWN;
                    }
                    break;
                }
            }
        }
        // a flight up and a flight down keep two level bays between them: no hump or pit that leads nowhere
        for (int i = 0, last = -1; i < n; i++) {
            if (kind[i] == Leg.UP || kind[i] == Leg.DOWN) {
                if (last >= 0 && kind[last] != kind[i] && i - last < 3) {
                    return null;
                }
                last = i;
            }
        }
        // a stretch that gave way, between two bulkheads, a pool either side
        if (ruins && Noise.unit(Noise.hash(hash, n, 6, 6)) < 0.5) {
            int best = -1, bestLen = 0;
            for (int i = 1, run = 0; i < n - 1; i++) {
                run = kind[i] == Leg.HALL ? run + 1 : 0;
                if (run > bestLen) {
                    bestLen = run;
                    best = i - run + 1;
                }
            }
            if (bestLen >= 4) {
                int lost = 1 + (int) (Math.min(3, bestLen - 3) * Noise.unit(Noise.hash(hash, n, 7, 7)));
                int at = best + (int) ((bestLen - lost - 2 + 1) * Noise.unit(Noise.hash(hash, n, 8, 8)));
                kind[at] = Leg.POOL;
                for (int q = 1; q <= lost; q++) {
                    kind[at + q] = Leg.BROKEN;
                }
                kind[at + lost + 1] = Leg.POOL_AFTER;
            }
        }
        for (int i = 0; i < n; i++) {
            if (kind[i] == Leg.HALL && Noise.unit(Noise.hash(hash, i, 9, 9)) < 0.4) {
                kind[i] = Leg.PANEL;
            }
        }
        leg.shape();
        if (leg.floor[len - 1] != y1) {
            return null;
        }
        for (int i = 0; i < n; i++) {
            int t = leg.first + i * BAY;
            if (roomDown[i] > Math.min(leg.floor[t], leg.floor[Math.min(len - 1, t + BAY)]) - HALL_CLEAR) {
                return null;
            }
        }
        for (int t = 0; t < leg.first; t += 4) {
            if (bed(Canvas.wx(ox, dir, t, 0), Canvas.wz(oz, dir, t, 0)) > y0 - HALL_CLEAR) {
                return null;
            }
        }
        return leg;
    }

    /**
     * The mines: each opens through the side wall of a hall and runs out from it, a collector with its crosscuts. None
     * stands between two halls or at a station.
     */
    private void collectors(Network net, int rx, int rz) {
        List<Piece> taken = new ArrayList<>(net.pieces);
        taken.addAll(net.stations);
        int x0 = rx * REGION + 8, z0 = rz * REGION + 8, x1 = (rx + 1) * REGION - 9, z1 = (rz + 1) * REGION - 9;
        for (Leg leg : net.legs) {
            if (leg.bays < 3 || Noise.unit(Noise.hash(leg.hash, leg.len, 61, 61)) >= 0.7) {
                continue;
            }
            for (int tries = 0; tries < 5; tries++) {
                int bay = 1 + (int) ((leg.bays - 2) * Noise.unit(Noise.hash(leg.hash, tries, 62, 62)));
                if (leg.kind[bay] != Leg.HALL && leg.kind[bay] != Leg.PANEL) {
                    continue;
                }
                int side = Noise.unit(Noise.hash(leg.hash, tries, 63, 63)) < 0.5 ? 1 : -1, length = 30 + 6 * (int) (5 * Noise.unit(Noise.hash(leg.hash, tries, 64, 64)));
                int mid = leg.first + bay * BAY + 7, y = leg.floor[mid];
                Mine mine = new Mine(Canvas.wx(leg.ox, leg.dir, mid, side * 13), Canvas.wz(leg.oz, leg.dir, mid, side * 13), leg.dir + (side > 0 ? 1 : 3) & 3, y, length,
                        Noise.hash(leg.hash, bay, side, 65));
                if (mine.minX < x0 || mine.minZ < z0 || mine.maxX > x1 || mine.maxZ > z1 || !fits(mine)) {
                    continue;
                }
                boolean free = true;
                for (Piece other : taken) {
                    free &= other == leg || other.minX > mine.maxX + 12 || other.maxX < mine.minX - 12 || other.minZ > mine.maxZ + 12 || other.maxZ < mine.minZ - 12;
                }
                if (free) {
                    leg.kind[bay] = side > 0 ? Leg.MINE_POS : Leg.MINE_NEG;
                    net.mines.add(mine);
                    net.pieces.add(mine);
                    taken.add(mine);
                    break;
                }
            }
        }
    }

    /** Whether a mine stays under the lava or in the rock: nowhere may it come out into the open. */
    private boolean fits(Mine mine) {
        OblivionColumn c = column.get();
        for (int t = 0; t <= mine.length + Mine.END; t += 6) {
            for (int u = -Mine.WIDE; u <= Mine.WIDE; u += Mine.WIDE / 2) {
                world.sample(Canvas.wx(mine.ox, mine.dir, t, u), Canvas.wz(mine.oz, mine.dir, t, u), c);
                if (c.lava != OblivionColumn.LAVA_OCEAN && c.top < mine.y + 14) {
                    return false;
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ the canvas

    /**
     * Lays boxes given along and across a piece, turned to the world and cut to the rectangle asked for.
     * {@code dir} 0 runs east, 1 south, 2 west, 3 north.
     */
    static final class Canvas {
        final Sink sink;
        final Ground ground;
        final int cx0, cz0, cx1, cz1;
        final long seed;
        int ox, oz, dir;
        /** While set, only solids at or under {@code keep[0] + what the place gives} are laid: a stretch that gave way. */
        Leg keep;

        Canvas(Sink sink, Ground ground, int cx0, int cz0, int cx1, int cz1, long seed) {
            this.sink = sink;
            this.ground = ground;
            this.cx0 = cx0;
            this.cz0 = cz0;
            this.cx1 = cx1;
            this.cz1 = cz1;
            this.seed = seed;
        }

        static int wx(int ox, int dir, int t, int u) {
            return dir == 0 ? ox + t : dir == 1 ? ox - u : dir == 2 ? ox - t : ox + u;
        }

        static int wz(int oz, int dir, int t, int u) {
            return dir == 0 ? oz + u : dir == 1 ? oz + t : dir == 2 ? oz - u : oz - t;
        }

        void at(int ox, int oz, int dir) {
            this.ox = ox;
            this.oz = oz;
            this.dir = dir;
        }

        /** The stretch along the piece that the rectangle can touch. */
        int tMin() {
            return dir == 0 ? cx0 - ox : dir == 1 ? cz0 - oz : dir == 2 ? ox - cx1 : oz - cz1;
        }

        int tMax() {
            return dir == 0 ? cx1 - ox : dir == 1 ? cz1 - oz : dir == 2 ? ox - cx0 : oz - cz0;
        }

        /** A stair upside down, its whole side along the piece or against it. */
        Block hang(boolean along) {
            int d = along ? dir : dir + 2 & 3;
            return d == 0 ? Block.HANG_EAST : d == 1 ? Block.HANG_SOUTH : d == 2 ? Block.HANG_WEST : Block.HANG_NORTH;
        }

        Block stairs(boolean upAlong) {
            int d = upAlong ? dir : dir + 2 & 3;
            return d == 0 ? Block.STAIRS_EAST : d == 1 ? Block.STAIRS_SOUTH : d == 2 ? Block.STAIRS_WEST : Block.STAIRS_NORTH;
        }

        Block rail() {
            return (dir & 1) == 0 ? Block.RAIL_X : Block.RAIL_Z;
        }

        void fill(int t0, int t1, int u0, int u1, int y0, int y1, Block block) {
            fill(t0, t1, u0, u1, y0, y1, block, 1.0, 0);
        }

        /** The box on one side of the middle line only: {@code side} 1 as given, -1 mirrored. */
        void side(int side, int t0, int t1, int u0, int u1, int y0, int y1, Block block) {
            fill(t0, t1, side > 0 ? u0 : -u1, side > 0 ? u1 : -u0, y0, y1, block);
        }

        /** A box of which each block is laid with a chance, the same whoever asks. */
        void fill(int t0, int t1, int u0, int u1, int y0, int y1, Block block, double chance, int salt) {
            int xa = wx(ox, dir, t0, u0), xb = wx(ox, dir, t1, u1), za = wz(oz, dir, t0, u0), zb = wz(oz, dir, t1, u1);
            int x0 = Math.max(Math.min(xa, xb), cx0), x1 = Math.min(Math.max(xa, xb), cx1), z0 = Math.max(Math.min(za, zb), cz0), z1 = Math.min(Math.max(za, zb), cz1);
            if (y0 > y1 || t0 > t1 || u0 > u1) {
                return;
            }
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int top = y1;
                    if (keep != null) {
                        if (block == Block.AIR) {
                            continue;
                        }
                        top = Math.min(top, keep.kept(this, x, z));
                    }
                    for (int y = y0; y <= top; y++) {
                        if (chance >= 1.0 || Noise.unit(Noise.hash(seed, x * 31L + y, z, salt)) < chance) {
                            sink.set(x, y, z, block);
                        }
                    }
                }
            }
        }

        /** The same box either side of the middle line. */
        void both(int t0, int t1, int u0, int u1, int y0, int y1, Block block) {
            fill(t0, t1, u0, u1, y0, y1, block);
            fill(t0, t1, -u1, -u0, y0, y1, block);
        }

        /** A box carried down to the ground under each of its columns. */
        void foot(int t0, int t1, int u0, int u1, int top, Block block) {
            int xa = wx(ox, dir, t0, u0), xb = wx(ox, dir, t1, u1), za = wz(oz, dir, t0, u0), zb = wz(oz, dir, t1, u1);
            int x0 = Math.max(Math.min(xa, xb), cx0), x1 = Math.min(Math.max(xa, xb), cx1), z0 = Math.max(Math.min(za, zb), cz0), z1 = Math.min(Math.max(za, zb), cz1);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    for (int y = ground.top(x, z) + 1; y <= top; y++) {
                        sink.set(x, y, z, block);
                    }
                }
            }
        }

        double chance(int t, int u, int y, int salt) {
            return Noise.unit(Noise.hash(seed, wx(ox, dir, t, u) * 31L + y, wz(oz, dir, t, u), salt));
        }
    }

    // ------------------------------------------------------------------------------------------------ the hall

    /** A straight hall out of a station: a pier every {@link #BAY} blocks, each bay a window, a panel, a flight, a pool or a ruin. */
    public static final class Leg extends Piece {
        static final int HALL = 0, PANEL = 1, DOWN = 2, UP = 3, POOL = 4, BROKEN = 5, POOL_AFTER = 6, MINE_NEG = 7, MINE_POS = 8;
        public final int ox, oz, dir, len, bays;
        /** Where the first bay starts: what the length leaves over is plain hall before it. */
        final int first;
        final int y0;
        final long hash;
        final int[] kind;
        /** For each block along: the top of the floor, the first block of the roof, the bottom of the shell, the top of the roof. */
        public int[] floor, roof, under, over;
        /** Where a flight has the lower half of a step on its floor. */
        boolean[] slab;

        Leg(int ox, int oz, int dir, int len, int y0, long hash) {
            super(Math.min(Canvas.wx(ox, dir, 0, -HALL_HALF), Canvas.wx(ox, dir, len - 1, HALL_HALF)), Math.min(Canvas.wz(oz, dir, 0, -HALL_HALF), Canvas.wz(oz, dir, len - 1, HALL_HALF)),
                    Math.max(Canvas.wx(ox, dir, 0, -HALL_HALF), Canvas.wx(ox, dir, len - 1, HALL_HALF)), Math.max(Canvas.wz(oz, dir, 0, -HALL_HALF), Canvas.wz(oz, dir, len - 1, HALL_HALF)));
            this.ox = ox;
            this.oz = oz;
            this.dir = dir;
            this.len = len;
            this.y0 = y0;
            this.hash = hash;
            this.bays = (len - 3) / BAY;
            this.first = len - 3 - bays * BAY;
            this.kind = new int[bays];
        }

        public int kind(int bay) {
            return kind[bay];
        }

        /** Works the heights out from the bays. */
        void shape() {
            floor = new int[len];
            roof = new int[len];
            under = new int[len];
            over = new int[len];
            slab = new boolean[len];
            int f = y0, before = y0 + 16;
            for (int t = 0; t < first; t++) {
                set(t, f, f + 16, f - 2, f + 18);
            }
            for (int i = 0; i <= bays; i++) {
                int t0 = first + i * BAY, k = i < bays ? kind[i] : HALL;
                int end = k == DOWN ? f - FLIGHT : k == UP ? f + FLIGHT : f, here = Math.max(f, end) + 16;
                // a flight takes the whole bay, half a block to the block, so that two in a row are one stair
                for (int t = t0; t < Math.min(len, t0 + BAY); t++) {
                    int j = t - t0;
                    boolean pier = j < 3;
                    int c = pier ? Math.min(before, here) : here, o = (pier ? Math.max(before, here) : here) + 2;
                    if (k == DOWN) {
                        set(t, f - 1 - j / 2, c, f - 3 - 2 * (j / 4), o);
                    } else if (k == UP) {
                        set(t, f + (j + 1) / 2, c, f - 2 + 2 * (j / 4), o);
                    } else {
                        set(t, f, c, f - 2, o);
                    }
                    slab[t] = (k == DOWN || k == UP) && (j & 1) == 0;
                }
                f = end;
                before = here;
            }
        }

        private void set(int t, int f, int c, int b, int o) {
            floor[t] = f;
            roof[t] = c;
            under[t] = b;
            over[t] = o;
        }

        private int bayOf(int t) {
            return t < first ? -1 : Math.min(bays, (t - first) / BAY);
        }

        /** Whether a block along the hall lies in a stretch that gave way (the bulkheads at its ends do not). */
        boolean lost(int t) {
            int bay = bayOf(t);
            if (bay < 0 || bay > bays) {
                return false;
            }
            boolean pier = t - first - bay * BAY < 3;
            if (bay < bays && kind[bay] == BROKEN) {
                return !pier || bay > 0 && kind[bay - 1] == BROKEN;
            }
            return false;
        }

        /** How high the ruin still stands at a place of a lost stretch. */
        int kept(Canvas cv, int x, int z) {
            int t = dir == 0 ? x - ox : dir == 1 ? z - oz : dir == 2 ? ox - x : oz - z, u = dir == 0 ? z - oz : dir == 1 ? ox - x : dir == 2 ? oz - z : x - ox;
            int bay = bayOf(t), a = bay, b = bay;
            while (a > 0 && kind[a - 1] == BROKEN) {
                a--;
            }
            while (b < bays - 1 && kind[b + 1] == BROKEN) {
                b++;
            }
            double from = first + a * BAY + 3, to = first + (b + 1) * BAY - 1, mid = (from + to) / 2, far = Math.min(1.0, Math.abs(t - mid) / ((to - from) / 2 + 0.5));
            double wave = 0.5 * Math.sin(x * 0.55 + z * 0.31) + 0.3 * Math.sin(x * 0.23 - z * 0.47 + 1.7) + 0.2 * Math.sin(z * 0.9 + x * 0.13);
            double h = floor[Math.max(0, Math.min(len - 1, t))] - 5 + 24 * Math.pow(far, 1.6) + 5 * wave + 3 * Noise.unit(Noise.hash(cv.seed, x, z, 41));
            if (Math.abs(u) >= 7 && Math.abs(u) <= 9 && (t - first) % BAY < 3) {
                h += 5;
            }
            return (int) Math.floor(h);
        }

        @Override
        void paint(Canvas cv) {
            cv.at(ox, oz, dir);
            int ta = Math.max(0, cv.tMin() - 1), tb = Math.min(len - 1, cv.tMax() + 1);
            for (int t = ta; t <= tb; t++) {
                cv.keep = lost(t) ? this : null;
                column(cv, t);
            }
            for (int i = 0; i <= bays; i++) {
                int t0 = first + i * BAY;
                if (t0 + BAY + 1 < ta || t0 - 5 > tb) {
                    continue;
                }
                int k = i < bays ? kind[i] : HALL, prev = i > 0 ? kind[i - 1] : HALL;
                boolean wall = k == BROKEN && prev != BROKEN || prev == BROKEN && k != BROKEN;
                cv.keep = k == BROKEN && prev == BROKEN ? this : null;
                if (wall) {
                    bulkhead(cv, t0);
                } else {
                    pier(cv, t0, i % 4 == 0 && cv.keep == null);
                }
                if (i < bays) {
                    cv.keep = k == BROKEN ? this : null;
                    bay(cv, t0, k, i);
                }
            }
            cv.keep = null;
        }

        private void column(Canvas cv, int t) {
            int f = floor[t], c = roof[t], b = under[t], o = over[t];
            int bay = bayOf(t), k = bay >= 0 && bay < bays ? kind[bay] : HALL;
            cv.fill(t, t, -9, 9, f + 1, c - 1, Block.AIR);
            cv.fill(t, t, -12, 12, b, f, Block.BRICKS);
            cv.both(t, t, 10, 12, b, o, Block.BRICKS);
            cv.fill(t, t, -12, 12, c, o, Block.BRICKS);
            cv.fill(t, t, -9, 9, c, c, Block.POLISHED);
            if (k == DOWN || k == UP) {
                // the stair is as wide as the hall, the road going up its middle
                cv.fill(t, t, -4, 4, f, f, Block.TARMAC);
                if (slab[t]) {
                    cv.fill(t, t, -9, 9, f + 1, f + 1, Block.SLAB);
                    cv.fill(t, t, -4, 4, f + 1, f + 1, Block.TARMAC_SLAB);
                }
                cv.both(t, t, 10, 10, f + 8, f + 8, Block.CHISELED);
                cv.both(t, t, 10, 10, f + 9, f + 9, Block.CARMITE);
                cv.both(t, t, 10, 10, f + 10, f + 10, Block.CHISELED);
            } else {
                cv.fill(t, t, -4, 4, f, f, Block.TARMAC);
                cv.both(t, t, 5, 5, f, f, Block.HELLGLASS);
                cv.both(t, t, 5, 5, f - 1, f - 1, Block.SOUL_MAGMA);
            }
            cv.both(t, t, 12, 12, f, f, Block.POLISHED);
            cv.both(t, t, 12, 12, c, c, Block.POLISHED);
        }

        private void pier(Canvas cv, int t0, boolean pylon) {
            int t = Math.min(len - 1, t0 + 1), last = Math.min(len - 1, t0 + 2), f = Math.min(floor[t0], floor[last]), c = roof[t], b = under[t], o = over[t];
            boolean slope = floor[t0] != floor[last];
            cv.both(t0, t0 + 2, 7, 9, f + 1, c - 1, Block.POLISHED);
            cv.both(t0, t0 + 2, 6, 9, f + 1, f + (slope ? 3 : 2), Block.SMALL_BRICKS);
            cv.both(t0 + 1, t0 + 1, 7, 7, f + 5, c - 8, Block.CARMITE);
            cv.both(t0, t0 + 2, 7, 9, f + 4, f + 4, Block.CHISELED);
            cv.both(t0, t0 + 2, 7, 9, c - 7, c - 7, Block.CHISELED);
            for (int i = 0; i < 3; i++) {
                cv.both(t0, t0 + 2, 6 - i, 9, c - 6 + i, c - 6 + i, Block.BRICKS);
            }
            cv.fill(t0, t0 + 2, -9, 9, c - 3, c - 1, Block.POLISHED);
            cv.fill(t0, t0 + 2, -9, 9, c - 2, c - 2, Block.CARMITE);
            cv.fill(t0, t0 + 2, -1, 1, c - 3, c - 1, Block.CHISELED);
            cv.fill(t0 + 1, t0 + 1, 0, 0, c - 5, c - 4, Block.CHAIN);
            cv.fill(t0 + 1, t0 + 1, 0, 0, c - 6, c - 6, Block.LANTERN);
            if (!slope) {
                cv.fill(t0 + 1, t0 + 1, -4, 4, f, f, Block.CARMITE);
            }
            cv.both(t0, t0 + 2, 13, 13, b - 1, o + 1, Block.POLISHED);
            cv.fill(t0, t0 + 2, -13, 13, o + 1, o + 1, Block.POLISHED);
            cv.fill(t0, t0 + 2, -13, 13, b - 1, b - 1, Block.POLISHED);
            if (pylon) {
                cv.foot(Math.max(0, t0 - 2), Math.min(len - 1, t0 + 4), -3, 3, b - 2, Block.BRICKS);
                cv.fill(Math.max(0, t0 - 3), Math.min(len - 1, t0 + 5), -4, 4, b - 3, b - 2, Block.POLISHED);
            }
        }

        /** The wall the builders shut a lost stretch behind: a Carmite gate on each face, never to open. */
        private void bulkhead(Canvas cv, int t0) {
            int t = Math.min(len - 1, t0 + 1), f = floor[t], b = under[t], o = over[t];
            cv.fill(t0, t0 + 2, -12, 12, b, o, Block.POLISHED);
            cv.fill(t0, t0 + 2, -13, 13, b - 1, o + 1, Block.POLISHED);
            for (int tf = t0; tf <= t0 + 2; tf += 2) {
                cv.fill(tf, tf, -6, 6, f + 1, f + 12, Block.CHISELED);
                cv.fill(tf, tf, -5, 5, f + 1, f + 11, Block.CARMITE);
                cv.fill(tf, tf, 0, 0, f + 1, f + 11, Block.CARMITE_BRICKS);
                cv.fill(tf, tf, -5, 5, f + 6, f + 6, Block.CARMITE_BRICKS);
                cv.both(tf, tf, 5, 6, f + 12, f + 12, Block.POLISHED);
                cv.both(tf, tf, 6, 6, f + 11, f + 11, Block.POLISHED);
            }
            cv.foot(Math.max(0, t0 - 2), Math.min(len - 1, t0 + 4), -3, 3, b - 2, Block.BRICKS);
        }

        private void bay(Canvas cv, int t0, int k, int index) {
            int f = floor[t0 + 4], c = roof[t0 + 4], mid = t0 + 7;
            boolean flight = k == DOWN || k == UP;
            if (!flight) {
                cv.both(t0 + 3, t0 + 11, 9, 9, f + 1, f + 1, Block.SMALL_BRICKS);
            }
            cv.both(t0 + 3, t0 + 11, 10, 10, c - 3, c - 3, Block.CHISELED);
            cv.fill(t0 + 4, t0 + 10, -5, 5, c, c, Block.AIR);
            cv.fill(t0 + 4, t0 + 10, -5, 5, c + 1, c + 1, Block.CARMITE);
            cv.fill(t0 + 5, t0 + 9, -4, 4, c + 1, c + 1, Block.SMALL_BRICKS);
            cv.fill(mid - 1, mid + 1, -1, 1, c + 1, c + 1, Block.CHISELED);
            if (k == HALL || k == BROKEN) {
                cv.both(mid - 3, mid + 3, 10, 12, f + 4, f + 12, Block.POLISHED);
                for (int corner = 0; corner < 4; corner++) {
                    int tc = (corner & 1) == 0 ? mid - 3 : mid + 3, yc = corner < 2 ? f + 4 : f + 12;
                    cv.both(tc, tc, 10, 12, yc, yc, Block.CHISELED);
                }
                cv.both(mid - 2, mid + 2, 10, 10, f + 5, f + 10, Block.AIR);
                cv.both(mid - 1, mid + 1, 10, 10, f + 11, f + 11, Block.AIR);
                cv.both(mid - 2, mid + 2, 12, 12, f + 5, f + 10, Block.SOUL_LAVA);
                cv.both(mid - 1, mid + 1, 12, 12, f + 11, f + 11, Block.SOUL_LAVA);
                cv.both(mid - 2, mid + 2, 11, 11, f + 5, f + 10, Block.HELLGLASS);
                cv.both(mid - 1, mid + 1, 11, 11, f + 11, f + 11, Block.HELLGLASS);
            } else if (!flight) {
                cv.both(mid - 3, mid + 3, 10, 10, f + 4, f + 12, Block.CARMITE);
                cv.both(mid - 2, mid + 2, 10, 10, f + 5, f + 11, Block.AIR);
                cv.both(mid - 2, mid + 2, 11, 11, f + 5, f + 11, Block.SMALL_BRICKS);
                for (int r = 0; r < SPIRAL.length; r++) {
                    for (int col = 0; col < 5; col++) {
                        if (SPIRAL[r].charAt(col) == 'C') {
                            cv.both(mid - 2 + col, mid - 2 + col, 11, 11, f + 11 - r, f + 11 - r, Block.CARMITE_BRICKS);
                        }
                    }
                }
            }
            if (k == MINE_NEG || k == MINE_POS) {
                // the door of a mine, through the side wall
                int side = k == MINE_POS ? 1 : -1;
                cv.side(side, mid - 3, mid + 3, 10, 12, f + 1, f + 12, Block.POLISHED);
                cv.side(side, mid - 3, mid + 3, 10, 10, f + 1, f + 7, Block.CHISELED);
                cv.side(side, mid - 3, mid + 3, 10, 10, f + 8, f + 8, Block.CARMITE);
                cv.side(side, mid - 2, mid + 2, 9, 12, f + 1, f + 6, Block.AIR);
                cv.side(side, mid - 2, mid + 2, 11, 11, f + 1, f + 6, Block.GATE);
            }
            if (k == POOL || k == POOL_AFTER) {
                // the way out and in: the lava stands at the rim and does not rise into the hall
                int b = under[t0 + 4];
                cv.fill(t0 + 4, t0 + 10, -4, 4, f, f, Block.CHISELED);
                cv.fill(t0 + 5, t0 + 9, -3, 3, f, f, Block.AIR);
                cv.fill(t0 + 5, t0 + 9, -3, 3, b - 4, f - 1, Block.SOUL_LAVA);
                for (int y = b - 4; y <= b - 1; y++) {
                    cv.fill(t0 + 4, t0 + 10, -4, -4, y, y, Block.POLISHED);
                    cv.fill(t0 + 4, t0 + 10, 4, 4, y, y, Block.POLISHED);
                    cv.fill(t0 + 4, t0 + 4, -4, 4, y, y, Block.POLISHED);
                    cv.fill(t0 + 10, t0 + 10, -4, 4, y, y, Block.POLISHED);
                }
                for (int corner = 0; corner < 4; corner++) {
                    int tc = (corner & 1) == 0 ? t0 + 4 : t0 + 10, uc = corner < 2 ? -4 : 4;
                    cv.fill(tc, tc, uc, uc, f + 1, f + 2, Block.POLISHED);
                    cv.fill(tc, tc, uc, uc, f + 3, f + 3, Block.LANTERN_UP);
                }
            }
            if (k == BROKEN) {
                // what fell lies on what is left of the floor
                for (int t = t0 + 3; t <= t0 + 11; t++) {
                    for (int u = -11; u <= 11; u++) {
                        if (cv.chance(t, u, 0, 42) < 0.2) {
                            cv.fill(t, t, u, u, f + 1, f + 1, cv.chance(t, u, 1, 43) < 0.6 ? Block.RUBBLE : Block.SMALL_BRICKS);
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the elbow

    /** The square room where a way turns. */
    static final class Elbow extends Piece {
        final int x, z, y, sideA, sideB;
        final long hash;

        Elbow(int x, int z, int y, int sideA, int sideB, long hash) {
            super(x - ELBOW_HALF, z - ELBOW_HALF, x + ELBOW_HALF, z + ELBOW_HALF);
            this.x = x;
            this.z = z;
            this.y = y;
            this.sideA = sideA;
            this.sideB = sideB;
            this.hash = hash;
        }

        @Override
        void paint(Canvas cv) {
            int f = y, c = y + 16, b = y - 2;
            cv.at(x, z, 0);
            cv.fill(-13, 13, -13, 13, b, c + 2, Block.BRICKS);
            cv.fill(-9, 9, -9, 9, f + 1, c - 1, Block.AIR);
            cv.fill(-9, 9, -9, 9, f, f, Block.POLISHED);
            cv.fill(-9, 9, -9, 9, c, c, Block.POLISHED);
            cv.fill(-5, 5, -5, 5, f, f, Block.CARMITE);
            cv.fill(-4, 4, -4, 4, f, f, Block.POLISHED);
            cv.fill(-1, 1, -1, 1, f, f, Block.CHISELED);
            cv.fill(-5, 5, -5, 5, c, c, Block.AIR);
            cv.fill(-5, 5, -5, 5, c + 1, c + 1, Block.CARMITE);
            cv.fill(-4, 4, -4, 4, c + 1, c + 1, Block.SMALL_BRICKS);
            cv.fill(0, 0, 0, 0, c - 1, c, Block.CHAIN);
            cv.fill(0, 0, 0, 0, c - 2, c - 2, Block.LANTERN);
            cv.fill(-13, 13, -13, 13, b - 1, b - 1, Block.POLISHED);
            cv.fill(-13, 13, -13, 13, c + 3, c + 3, Block.POLISHED);
            cv.foot(-4, 4, -4, 4, b - 2, Block.BRICKS);
            for (int d = 0; d < 4; d++) {
                // the wall on the north of the canvas, turned to each side in its turn
                cv.at(x, z, d);
                int side = d == 0 ? 0 : d == 1 ? 1 : d == 2 ? 2 : 3;
                cv.fill(-9, -7, -9, -7, f + 1, c - 1, Block.POLISHED);
                cv.fill(-9, -7, -9, -7, f + 4, f + 4, Block.CHISELED);
                cv.fill(-9, -7, -9, -7, c - 7, c - 7, Block.CHISELED);
                cv.fill(-9, 9, -9, -9, c - 3, c - 1, Block.POLISHED);
                cv.fill(-9, 9, -9, -9, c - 2, c - 2, Block.CARMITE);
                if (side == sideA || side == sideB) {
                    cv.fill(-9, 9, -13, -10, f + 1, f + 12, Block.AIR);
                    for (int i = 0; i < 3; i++) {
                        cv.fill(-8 + i, 8 - i, -13, -10, f + 13 + i, f + 13 + i, Block.AIR);
                    }
                    cv.fill(-9, 9, -13, -10, f, f, Block.POLISHED);
                } else {
                    cv.fill(-5, 5, -10, -10, f + 3, f + 11, Block.CARMITE);
                    cv.fill(-4, 4, -10, -10, f + 4, f + 10, Block.SMALL_BRICKS);
                    cv.fill(-1, 1, -10, -10, f + 6, f + 8, Block.CHISELED);
                }
            }
            if ((hash >>> 9 & 3) == 0) {
                cv.at(x, z, (int) (hash >>> 12 & 3));
                cv.fill(7, 7, -8, -8, f + 1, f + 1, Block.CHEST);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the station

    private static void paintStation(Canvas cv, Station s) {
        int f = s.y, c = f + 22, b = f - 2;
        cv.at(s.x, s.z, 0);
        cv.fill(-22, 22, -22, 22, b, c + 2, Block.BRICKS);
        cv.fill(-19, 19, -19, 19, f + 1, c - 1, Block.AIR);
        cv.fill(-19, 19, -19, 19, f, f, Block.POLISHED);
        cv.fill(-19, 19, -19, 19, c, c, Block.POLISHED);
        for (int k = -5; k <= 5; k += 10) {
            cv.fill(k, k, -22, 22, f, f, Block.HELLGLASS);
            cv.fill(k, k, -22, 22, f - 1, f - 1, Block.SOUL_MAGMA);
            cv.fill(-22, 22, k, k, f, f, Block.HELLGLASS);
            cv.fill(-22, 22, k, k, f - 1, f - 1, Block.SOUL_MAGMA);
        }
        for (int k = -13; k <= 13; k += 26) {
            cv.fill(-13, 13, k, k, f, f, Block.CARMITE);
            cv.fill(k, k, -13, 13, f, f, Block.CARMITE);
        }
        for (int d = 0; d < 4; d++) {
            cv.at(s.x, s.z, d);
            // the wall on the north of the canvas, turned to each side in its turn: a way out or a sealed face
            cv.fill(-19, 19, -19, -19, f, f, Block.BRICKS);
            cv.fill(-10, 10, -22, -20, f + 1, f + 17, Block.POLISHED);
            cv.fill(-10, 10, -22, -20, f + 17, f + 17, Block.CARMITE);
            cv.fill(-1, 1, -22, -20, f + 16, f + 18, Block.CHISELED);
            cv.fill(-11, 11, -23, -23, b - 1, c + 3, Block.POLISHED);
            if (s.open[d]) {
                cv.fill(-9, 9, -23, -20, f + 1, f + 12, Block.AIR);
                for (int i = 0; i < 3; i++) {
                    cv.fill(-8 + i, 8 - i, -23, -20, f + 13 + i, f + 13 + i, Block.AIR);
                }
                cv.fill(-9, 9, -21, -21, f + 1, f + 12, Block.GATE);
                for (int i = 0; i < 3; i++) {
                    cv.fill(-8 + i, 8 - i, -21, -21, f + 13 + i, f + 13 + i, Block.GATE);
                }
                cv.fill(-9, 9, -23, -20, f, f, Block.POLISHED);
                for (int k = -5; k <= 5; k += 10) {
                    cv.fill(k, k, -23, -20, f, f, Block.HELLGLASS);
                    cv.fill(k, k, -23, -20, f - 1, f - 1, Block.SOUL_MAGMA);
                }
            } else {
                cv.fill(-9, 9, -20, -20, f + 1, f + 12, Block.CARMITE);
                cv.fill(0, 0, -20, -20, f + 1, f + 12, Block.CARMITE_BRICKS);
                cv.fill(-9, 9, -20, -20, f + 7, f + 7, Block.CARMITE_BRICKS);
                for (int i = 0; i < 3; i++) {
                    cv.fill(-8 + i, 8 - i, -20, -20, f + 13 + i, f + 13 + i, Block.CARMITE);
                }
            }
            cv.fill(-10, -10, -19, -19, f + 1, f + 2, Block.SMALL_BRICKS);
            cv.fill(10, 10, -19, -19, f + 1, f + 2, Block.SMALL_BRICKS);
            for (int w = -15; w <= 15; w += 30) {
                cv.fill(w - 3, w + 3, -22, -20, f + 5, f + 13, Block.POLISHED);
                cv.fill(w - 2, w + 2, -20, -20, f + 6, f + 11, Block.AIR);
                cv.fill(w - 1, w + 1, -20, -20, f + 12, f + 12, Block.AIR);
                cv.fill(w - 2, w + 2, -22, -22, f + 6, f + 11, Block.SOUL_LAVA);
                cv.fill(w - 1, w + 1, -22, -22, f + 12, f + 12, Block.SOUL_LAVA);
                cv.fill(w - 2, w + 2, -21, -21, f + 6, f + 11, Block.HELLGLASS);
                cv.fill(w - 1, w + 1, -21, -21, f + 12, f + 12, Block.HELLGLASS);
            }
            cv.fill(-19, 19, -20, -20, c - 3, c - 3, Block.CHISELED);
            for (int w = -13; w <= 13; w += 26) {
                // the stelae that flank the way in
                cv.fill(w - 1, w + 1, -18, -16, f + 1, f + 2, Block.SMALL_BRICKS);
                cv.fill(w, w, -17, -17, f + 3, f + 9, Block.POLISHED);
                cv.fill(w, w, -17, -17, f + 5, f + 7, Block.CARMITE);
                cv.fill(w - 1, w + 1, -18, -16, f + 10, f + 10, Block.CHISELED);
                cv.fill(w, w, -17, -17, f + 11, f + 11, Block.LANTERN_UP);
            }
            // the column of this corner, its lintels, its coffer and its dais
            if (s.deck == RoadRuins.NONE) {
                cv.fill(-11, -7, -11, -7, f + 1, c - 1, Block.POLISHED);
                cv.fill(-12, -6, -12, -6, f + 1, f + 2, Block.SMALL_BRICKS);
                cv.fill(-12, -6, -12, -6, c - 5, c - 4, Block.BRICKS);
                cv.fill(-13, -5, -13, -5, c - 3, c - 1, Block.BRICKS);
                cv.fill(-11, -7, -11, -7, f + 4, f + 4, Block.CHISELED);
                cv.fill(-11, -7, -11, -7, c - 7, c - 7, Block.CHISELED);
                cv.fill(-9, -9, -11, -11, f + 6, c - 9, Block.CARMITE);
                cv.fill(-9, -9, -7, -7, f + 6, c - 9, Block.CARMITE);
                cv.fill(-11, -11, -9, -9, f + 6, c - 9, Block.CARMITE);
                cv.fill(-7, -7, -9, -9, f + 6, c - 9, Block.CARMITE);
                cv.fill(-10, -8, -19, 19, c - 3, c - 1, Block.POLISHED);
                cv.fill(-10, -8, -19, 19, c - 2, c - 2, Block.CARMITE);
                cv.fill(-11, -7, -11, -7, c - 3, c - 1, Block.CHISELED);
            } else {
                cv.fill(-19, -17, -19, 19, c - 3, c - 1, Block.POLISHED);
                cv.fill(-19, -17, -19, 19, c - 2, c - 2, Block.CARMITE);
            }
            cv.fill(-18, -12, -18, -12, c, c, Block.AIR);
            cv.fill(-18, -12, -18, -12, c + 1, c + 1, Block.CARMITE);
            cv.fill(-17, -13, -17, -13, c + 1, c + 1, Block.SMALL_BRICKS);
            cv.fill(-19, -14, -19, -14, f + 1, f + 1, Block.SMALL_BRICKS);
            cv.fill(-18, -18, -18, -18, f + 2, f + 2, Block.POLISHED);
            cv.fill(-18, -18, -18, -18, f + 3, f + 3, Block.LANTERN_UP);
            if ((s.hash >>> 16 + d & 1) == 0) {
                cv.fill(-16, -16, -17, -17, f + 2, f + 2, Block.CHEST);
            }
            cv.fill(-16, -16, 0, 0, c - 5, c - 4, Block.CHAIN);
            cv.fill(-16, -16, 0, 0, c - 6, c - 6, Block.LANTERN);
        }
        cv.at(s.x, s.z, 0);
        if (s.deck != RoadRuins.NONE) {
            paintTower(cv, s);
            return;
        }
        // the station goes down to the bed as thick as it stands
        cv.foot(-22, 22, -22, 22, b - 1, Block.PIER);
        cv.fill(-7, 7, -7, 7, b - 3, b - 1, Block.POLISHED);
        cv.fill(-4, 4, -4, 4, f + 1, f + 1, Block.SMALL_BRICKS);
        cv.fill(-3, 3, -3, 3, f + 2, f + 2, Block.POLISHED);
        cv.fill(-1, 1, -1, 1, f + 3, f + 4, Block.POLISHED);
        cv.fill(-1, 1, -1, 1, f + 4, f + 4, Block.CHISELED);
        cv.fill(0, 0, 0, 0, f + 5, f + 5, Block.SOUL_MAGMA);
    }

    /**
     * The tower a road stands on, where an expedition begins: one massive pillar from the trench's bed to the road,
     * hollow from the station up. Inside there is no core: the stair goes round the wall behind a guard rail, half a
     * block to the step, and the middle is left to whoever flies or falls. A gatehouse on the road is its way in, a
     * vault opens off it in the lava's depth, and gates lead out into the station at its foot.
     */
    private static void paintTower(Canvas cv, Station s) {
        int f = s.y, b = f - 2, top = s.deck;
        // the flights are whole, so the first starts a little along its wall
        int turns = Math.floorDiv(top - f + FLIGHT - 1, FLIGHT), h0 = top - turns * FLIGHT;
        // the stair starts on the side that brings its last flight up beside the road, not across it
        int off = (turns - 1 & 1) == (s.roadX ? 0 : 1) ? 0 : 1;
        cv.at(s.x, s.z, 0);
        // outside it wears what the road's own piers wear
        // under the station it goes down to the bed as thick as the station
        cv.foot(-22, 22, -22, 22, b - 1, Block.PIER);
        cv.fill(-12, 12, -12, 12, f + 1, top, Block.PIER);
        cv.fill(-11, 11, -11, 11, f + 1, top, Block.BRICKS);
        for (int d = 0; d < 4; d++) {
            cv.at(s.x, s.z, d);
            // a buttress on each corner, and on each face a band of Carmite and a slit of glass every twelve blocks
            cv.foot(-13, -10, -13, -10, b - 1, Block.PIER);
            cv.fill(-13, -10, -13, -10, b, top, Block.PIER);
            for (int y = f; y < top - 2; y += 12) {
                int p0 = y + 5, p1 = Math.min(top - 2, y + 8);
                cv.fill(-9, 9, -12, -12, y + 1, y + 1, Block.CARMITE);
                if (p1 > p0) {
                    cv.fill(0, 0, -11, -10, p0, p1, Block.AIR);
                    cv.fill(0, 0, -12, -12, p0, p1, Block.HELLGLASS);
                }
            }
        }
        // the vault in the lava's depth, off the landing nearest to it
        int vault = Math.round((100 - h0) / (float) FLIGHT) - 1, land = h0 + (vault + 1) * FLIGHT;
        if (land >= f + 30 && land <= top - 14) {
            cv.at(s.x, s.z, vault + off & 3);
            cv.fill(2, 14, -22, -13, land - 1, land + 8, Block.PIER);
            cv.fill(3, 13, -21, -13, land, land + 7, Block.BRICKS);
            cv.fill(2, 14, -22, -22, land, land, Block.CARMITE);
            cv.fill(4, 12, -20, -14, land + 1, land + 6, Block.AIR);
            cv.fill(4, 12, -20, -14, land, land, Block.POLISHED);
            cv.fill(7, 9, -13, -10, land + 1, land + 4, Block.AIR);
            cv.fill(7, 9, -11, -11, land + 1, land + 4, Block.GATE);
            cv.fill(7, 9, -21, -21, land + 2, land + 4, Block.AIR);
            cv.fill(7, 9, -22, -22, land + 2, land + 4, Block.HELLGLASS);
            cv.fill(5, 5, -19, -19, land + 1, land + 1, Block.CHEST);
            cv.fill(11, 11, -19, -19, land + 1, land + 1, Block.CHEST);
            cv.fill(11, 11, -15, -14, land + 1, land + 1, Block.EBONY);
            cv.fill(8, 8, -17, -17, land + 6, land + 6, Block.LANTERN);
        }
        // the well
        cv.at(s.x, s.z, 0);
        cv.fill(-9, 9, -9, 9, f + 1, top - 1, Block.AIR);
        cv.fill(-9, 9, -9, 9, f, f, Block.POLISHED);
        cv.fill(-1, 1, -1, 1, f, f, Block.CHISELED);
        for (int d = 0; d < 4; d++) {
            cv.at(s.x, s.z, d);
            cv.fill(-5, 5, -5, -5, f, f, Block.CARMITE);
            if (d != off) {
                // out into the station
                cv.fill(-3, 3, -12, -10, f + 1, f + 8, Block.CHISELED);
                cv.fill(-2, 2, -12, -10, f + 1, f + 7, Block.AIR);
                cv.fill(-2, 2, -11, -11, f + 1, f + 7, Block.GATE);
            }
        }
        // the road over it: its tarmac across the top, an arch where it comes on at either end
        cv.at(s.x, s.z, 0);
        cv.fill(-12, 12, -12, 12, top + 1, top + 6, Block.AIR);
        cv.fill(-12, 12, -12, 12, top, top, Block.BRICKS);
        for (int d = 0; d < 4; d++) {
            cv.at(s.x, s.z, d);
            cv.fill(-12, 12, -12, -12, top, top, Block.CARMITE);
        }
        for (int e = s.roadX ? 1 : 0; e < 4; e += 2) {
            cv.at(s.x, s.z, e);
            // a stub of the road out past the wall, so one always leads here
            cv.fill(-4, 4, -18, -13, top - 1, top - 1, Block.PIER);
            cv.fill(-4, 4, -18, -13, top, top, Block.PIER);
            cv.fill(-3, 3, -18, 0, top, top, Block.TARMAC);
            cv.fill(-3, 3, -18, -13, top + 1, top + 6, Block.AIR);
            // a pointed arch: its curve cut with hung stairs, a steep gable of stairs over it from pier to pier
            cv.fill(-6, 6, -12, -11, top + 1, top + 8, Block.PIER);
            cv.fill(-6, -4, -10, -10, top + 1, top + 4, Block.PIER);
            cv.fill(4, 6, -10, -10, top + 1, top + 4, Block.PIER);
            for (int k = 0; k < 6; k++) {
                int y = top + 9 + k;
                cv.fill(k - 5, 5 - k, -12, -11, y, y, Block.BRICKS);
                cv.fill(k - 6, k - 6, -12, -11, y, y, cv.stairs(true));
                cv.fill(6 - k, 6 - k, -12, -11, y, y, cv.stairs(false));
            }
            cv.fill(0, 0, -12, -11, top + 15, top + 16, Block.WALL);
            cv.fill(0, 0, -12, -11, top + 12, top + 12, Block.HELLGLASS);
            cv.fill(-4, -4, -12, -12, top + 1, top + 5, Block.CARMITE);
            cv.fill(4, 4, -12, -12, top + 1, top + 5, Block.CARMITE);
            cv.fill(-3, 3, -12, -11, top + 1, top + 5, Block.AIR);
            for (int k = 0; k < 3; k++) {
                // two blocks up for each one in, the corner of every step taken off
                int y = top + 6 + 2 * k, half = 2 - k;
                cv.fill(-half, half, -12, -11, y, y + 1, Block.AIR);
                cv.fill(-half - 1, -half - 1, -12, -11, y, y, cv.hang(false));
                cv.fill(half + 1, half + 1, -12, -11, y, y, cv.hang(true));
            }
            cv.fill(0, 0, -11, -11, top + 11, top + 11, Block.CHAIN);
            cv.fill(0, 0, -11, -11, top + 10, top + 10, Block.LANTERN);
        }
        // the gatehouse where the last flight comes up, beside the road, its gate framed in Carmite
        cv.at(s.x, s.z, turns - 1 + off & 3);
        cv.fill(-3, 6, -10, -6, top + 1, top + 5, Block.BRICKS);
        cv.fill(6, 6, -10, -6, top + 1, top + 5, Block.CARMITE);
        cv.fill(-2, 6, -9, -7, top + 1, top + 4, Block.AIR);
        cv.fill(6, 6, -9, -7, top + 1, top + 4, Block.GATE);
        cv.fill(2, 2, -8, -8, top + 4, top + 4, Block.LANTERN);
        // the stair
        for (int n = 0; n < turns; n++) {
            int h = h0 + n * FLIGHT;
            cv.at(s.x, s.z, n + off & 3);
            for (int j = 0; j < 12; j++) {
                int t = j - 6, y = h + (j + 1) / 2;
                if (y <= f || y >= top) {
                    continue;
                }
                cv.fill(t, t, -9, -6, y, y, Block.BRICKS);
                if (y + 3 >= top) {
                    cv.fill(t, t, -9, -7, y + 1, top, Block.AIR);
                }
                if ((j & 1) == 0) {
                    cv.fill(t, t, -9, -7, y + 1, y + 1, Block.SLAB);
                }
                cv.fill(t, t, -6, -6, y + 1, y + 1, Block.WALL);
            }
            int landing = h + FLIGHT;
            if (landing < top) {
                cv.fill(6, 9, -9, -7, landing, landing, Block.BRICKS);
                cv.fill(6, 6, -6, -6, landing, landing, Block.BRICKS);
                cv.fill(6, 6, -6, -6, landing + 1, landing + 1, Block.WALL);
                cv.fill(9, 9, -9, -9, landing + 1, landing + 1, Block.LANTERN_UP);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the mine

    /**
     * A mine off the side of a hall: a timbered collector through a mass of rock, crosscuts off it to either side, each
     * to a chamber worked for Ebony, and a last chamber at its end. Narrower than a hall, and wide enough to walk.
     */
    public static final class Mine extends Piece {
        static final int WIDE = 30, END = 15;
        public final int ox, oz, dir, y, length;
        final long hash;
        final boolean sealed;
        /** The air of the mine: along from, to; across from, to; up from, to; Ebony in its walls, in thousandths. */
        final List<int[]> rooms = new ArrayList<>();
        /** The crosscuts: where along, which side, how long. */
        final List<int[]> cuts = new ArrayList<>();

        Mine(int ox, int oz, int dir, int y, int length, long hash) {
            super(Math.min(Canvas.wx(ox, dir, 0, -WIDE), Canvas.wx(ox, dir, length + END, WIDE)), Math.min(Canvas.wz(oz, dir, 0, -WIDE), Canvas.wz(oz, dir, length + END, WIDE)),
                    Math.max(Canvas.wx(ox, dir, 0, -WIDE), Canvas.wx(ox, dir, length + END, WIDE)), Math.max(Canvas.wz(oz, dir, 0, -WIDE), Canvas.wz(oz, dir, length + END, WIDE)));
            this.ox = ox;
            this.oz = oz;
            this.dir = dir;
            this.y = y;
            this.length = length;
            this.hash = hash;
            this.sealed = Noise.unit(Noise.hash(hash, 1, 1, 71)) < 0.5;
            rooms.add(new int[] {0, length - 1, -3, 3, y + 1, y + 6, 50});
            rooms.add(new int[] {length, length + 10, -5, 5, y + 1, y + 8, 150});
            int first = Noise.unit(Noise.hash(hash, 2, 2, 72)) < 0.5 ? 1 : -1;
            for (int at = 12, i = 0; at + 6 <= length - 4; at += 12, i++) {
                int side = (i & 1) == 0 ? first : -first, n = 8 + (int) (6 * Noise.unit(Noise.hash(hash, i, 3, 73)));
                cuts.add(new int[] {at, side, n});
                rooms.add(new int[] {at - 2, at + 2, side > 0 ? 4 : -3 - n, side > 0 ? 3 + n : -4, y + 1, y + 5, 100});
                rooms.add(new int[] {at - 3, at + 3, side > 0 ? 4 + n : -10 - n, side > 0 ? 10 + n : -4 - n, y + 1, y + 6, 220});
            }
        }

        @Override
        void paint(Canvas cv) {
            int f = y;
            cv.at(ox, oz, dir);
            // the rock, rough outside; then the Ebony in it; then the galleries cut through both
            for (int[] r : rooms) {
                cv.fill(Math.max(0, r[0] - 4), r[1] + 4, r[2] - 4, r[3] + 4, r[4] - 5, r[5] + 4, Block.ROCK, 0.5, 74);
            }
            for (int[] r : rooms) {
                cv.fill(Math.max(0, r[0] - 3), r[1] + 3, r[2] - 3, r[3] + 3, r[4] - 4, r[5] + 3, Block.ROCK);
            }
            for (int[] r : rooms) {
                cv.fill(Math.max(0, r[0] - 1), r[1] + 1, r[2] - 1, r[3] + 1, r[4], r[5] + 1, Block.EBONY, r[6] / 1000.0, 75);
            }
            for (int[] r : rooms) {
                cv.fill(r[0], r[1], r[2], r[3], r[4], r[5], Block.AIR);
                cv.fill(r[0], r[1], r[2], r[3], f, f, Block.RUBBLE, 0.3, 76);
            }
            // the collector: a laid floor, a rail down its middle, a frame of timber every six blocks
            cv.fill(0, length - 1, -3, 3, f, f, Block.SMALL_BRICKS);
            cv.fill(0, length - 1, -3, 3, f, f, Block.RUBBLE, 0.2, 77);
            cv.fill(1, length - 1, 0, 0, f + 1, f + 1, cv.rail());
            for (int t = 3, i = 0; t < length; t += 6, i++) {
                cv.both(t, t, 3, 3, f + 1, f + 5, Block.LOG);
                cv.fill(t, t, -3, 3, f + 6, f + 6, Block.PLANKS);
                if ((i & 1) == 0) {
                    cv.fill(t, t, 0, 0, f + 5, f + 5, Block.LANTERN);
                }
            }
            cv.foot(length / 2 - 2, length / 2 + 2, -2, 2, f - 5, Block.ROCK);
            for (int i = 0; i < cuts.size(); i++) {
                int at = cuts.get(i)[0], side = cuts.get(i)[1], n = cuts.get(i)[2];
                cv.side(side, at - 2, at - 2, 4 + n / 2, 4 + n / 2, f + 1, f + 4, Block.LOG);
                cv.side(side, at + 2, at + 2, 4 + n / 2, 4 + n / 2, f + 1, f + 4, Block.LOG);
                cv.side(side, at - 2, at + 2, 4 + n / 2, 4 + n / 2, f + 5, f + 5, Block.PLANKS);
                cv.side(side, at, at, 7 + n, 7 + n, f + 6, f + 6, Block.LANTERN);
                cv.side(side, at - 3, at - 3, 9 + n, 10 + n, f + 1, f + 1, Block.EBONY);
                cv.side(side, at - 3, at - 3, 10 + n, 10 + n, f + 2, f + 2, Block.EBONY);
                if (Noise.unit(Noise.hash(hash, i, 4, 78)) < 0.4) {
                    cv.side(side, at + 3, at + 3, 10 + n, 10 + n, f + 1, f + 1, Block.CHEST);
                }
                if (i == 0) {
                    // the first crosscut stops against Carmite: they could not cut it, and went no further
                    cv.side(side, at - 3, at + 3, 11 + n, 12 + n, f, f + 7, Block.RAW_CARMITE);
                }
            }
            // the last chamber
            int t = length;
            cv.fill(t + 5, t + 5, -3, -3, f + 8, f + 8, Block.LANTERN);
            cv.fill(t + 5, t + 5, 3, 3, f + 8, f + 8, Block.LANTERN);
            cv.fill(t + 1, t + 2, 5, 5, f + 1, f + 1, Block.EBONY);
            cv.fill(t + 1, t + 1, 5, 5, f + 2, f + 2, Block.EBONY);
            cv.fill(t + 8, t + 9, -5, -5, f + 1, f + 1, Block.EBONY);
            cv.fill(t + 9, t + 9, -5, -4, f + 2, f + 2, Block.EBONY);
            cv.fill(t + 9, t + 9, 4, 4, f + 1, f + 1, Block.CHEST);
            cv.foot(t + 3, t + 7, -2, 2, f - 5, Block.ROCK);
            if (sealed) {
                // dressed stone and a Carmite gate, never to open
                cv.fill(t + 11, t + 11, -4, 4, f + 1, f + 7, Block.CHISELED);
                cv.fill(t + 11, t + 11, -3, 3, f + 1, f + 6, Block.CARMITE);
                cv.fill(t + 11, t + 11, 0, 0, f + 1, f + 6, Block.CARMITE_BRICKS);
            }
        }
    }
}
