package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the remains of the old roads stand. The roads ran straight and far apart, most of them east to
 * west (which is how a map shows them lying down) and a few north to south; what is left of one is a group of one to six
 * piers here and there along its line. Two groups near each other are always on the same line, one after the other: none
 * stands beside another, and a group of a north-south road gives way to any east-west one near it.
 *
 * <p>A group has one road height, set over the highest ground under its piers, so the height changes from group to group
 * and never from pier to pier.
 */
public final class RoadRuins {
    /** Blocks between two piers, across a road, and from a piece's bottom to its road. */
    public static final int SPAN = 30, WIDTH = 29, DECK = 85;
    public static final int MAX_PIERS = 6, NONE = Integer.MIN_VALUE;
    /** A line in every stretch this wide, somewhere in its middle: two lines are never closer than 385. */
    static final int LINE = 1024, LINE_EDGE = 192, LINE_PLAY = 640;
    /** A line is cut into slots this long; a slot holds one group at most. */
    static final int SLOT = 256;
    static final double CHANCE = 0.55, CHANCE_NORTH_SOUTH = 0.2;
    /** No group of a north-south road this close to one of an east-west road. */
    static final int CLEAR = 150;
    /** How many of the ruins still keep a chest on their road. */
    static final double CHEST = 0.3;
    /** The road stands this far over the highest ground under its piers. */
    static final int LOW = 40, HIGH = 92;
    /** What a road over a trench stands above the lava at the least; a quarter of its lift comes on top. */
    static final int TRENCH_LOW = 14;
    /**
     * A long road: a line is cut into stretches this long, and some hold one road of fifteen or seventeen piers, laid as
     * three ruins end to end at one height. It always comes to a tower, so it lies where a tower can stand.
     */
    static final int LONG = 1024, LONG_TRIES = 16, LONG_CLEAR = 90;
    static final double LONG_CHANCE = 0.7;
    private static final int[] PIERS = {1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5, 6, 6};

    /**
     * @param alongX whether the road runs east to west
     * @param across the lowest coordinate the group takes across its road
     * @param start the lowest coordinate it takes along it
     * @param pick chooses the piece among those with as many piers
     * @param chest decides whether a chest was left on the road and where; see {@link #hasChest()}
     */
    public record Group(long id, boolean alongX, int across, int start, int piers, boolean turned, int pick, int lift, long chest,
            int roadStart, int roadPiers) {
        /** Whether it is one of the three ruins of a long road. */
        public boolean ofLongRoad() {
            return roadPiers > 0;
        }

        /** Whether the tower of its long road stands under it: under its own middle pier. */
        public boolean holdsTower() {
            return roadPiers > 0 && start + piers / 2 * SPAN == roadStart + roadPiers / 2 * SPAN;
        }

        /** Whether somebody left a chest on this stretch of road. */
        public boolean hasChest() {
            return (chest >>> 11) * 0x1.0p-53 < CHEST;
        }

        public int length() {
            return piers * SPAN;
        }

        public int minX() {
            return alongX ? start : across;
        }

        public int minZ() {
            return alongX ? across : start;
        }

        public int maxX() {
            return minX() + (alongX ? length() : WIDTH) - 1;
        }

        public int maxZ() {
            return minZ() + (alongX ? WIDTH : length()) - 1;
        }

        /** A quarter turn clockwise, this many times, takes a piece (which runs south) to where the group stands. */
        public int turns() {
            return alongX ? (turned ? 3 : 1) : (turned ? 2 : 0);
        }

        /** The piece's own coordinates under a block of the world; valid inside the group's box. */
        public int pieceX(int x, int z) {
            int dx = x - minX(), dz = z - minZ();
            return switch (turns()) {
                case 0 -> dx;
                case 1 -> dz;
                case 2 -> WIDTH - 1 - dx;
                default -> WIDTH - 1 - dz;
            };
        }

        public int pieceZ(int x, int z) {
            int dx = x - minX(), dz = z - minZ(), length = length();
            return switch (turns()) {
                case 0 -> dz;
                case 1 -> length - 1 - dx;
                case 2 -> length - 1 - dz;
                default -> dx;
            };
        }

        /** The middle of a pier, in the world. */
        public int pierX(int pier) {
            return alongX ? start + SPAN / 2 + pier * SPAN : across + WIDTH / 2;
        }

        public int pierZ(int pier) {
            return alongX ? across + WIDTH / 2 : start + SPAN / 2 + pier * SPAN;
        }
    }

    private final OblivionWorld world;
    private final long seed;
    private final int top;
    private final ConcurrentHashMap<Long, Integer> decks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, LongRoad> longRoads = new ConcurrentHashMap<>();
    private static final LongRoad NO_ROAD = new LongRoad(0, 0, 0, 0);

    private record LongRoad(int start, int piers, long hash, int lift) {
    }

    public RoadRuins(OblivionWorld world, long seed, int top) {
        this.world = world;
        this.seed = seed ^ 0x52_4F_41_44_53L;
        this.top = top;
    }

    private long hash(long a, long b, long salt) {
        long h = seed + salt * 0x9E3779B97F4A7C15L;
        h = (h ^ a * 0xC2B2AE3D27D4EB4FL) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 29 ^ b * 0x165667B19E3779F9L) * 0x94D049BB133111EBL;
        return h ^ h >>> 32;
    }

    /** Where the line of a stretch lies, across its road. */
    int line(boolean alongX, int stretch) {
        return stretch * LINE + LINE_EDGE + (int) Math.floorMod(hash(stretch, alongX ? 1 : 0, 1), (long) LINE_PLAY);
    }

    /** The group of a slot, or null: an empty slot, or a north-south group with an east-west one near it. */
    Group group(boolean alongX, int stretch, int slot) {
        long h = hash(stretch, slot, alongX ? 2 : 3);
        if ((h >>> 11) * 0x1.0p-53 >= (alongX ? CHANCE : CHANCE_NORTH_SOUTH)) {
            return null;
        }
        long g = hash(stretch, slot, alongX ? 4 : 5);
        int piers = PIERS[(int) Math.floorMod(g, (long) PIERS.length)];
        int length = piers * SPAN;
        int start = slot * SLOT + (int) Math.floorMod(g >>> 8, (long) (SLOT - length + 1));
        if (alongX) {
            // a long road has its stretch of the line to itself
            for (int part = Math.floorDiv(start - LONG_CLEAR, LONG); part <= Math.floorDiv(start + length + LONG_CLEAR, LONG); part++) {
                LongRoad road = longRoad(stretch, part);
                if (road != NO_ROAD && start < road.start + road.piers * SPAN + LONG_CLEAR && start + length > road.start - LONG_CLEAR) {
                    return null;
                }
            }
        }
        if (!alongX) {
            int across = line(false, stretch);
            List<Group> crossing = new ArrayList<>(1);
            along(true, across - CLEAR, start - CLEAR, across + WIDTH - 1 + CLEAR, start + length - 1 + CLEAR, crossing);
            if (!crossing.isEmpty()) {
                return null;
            }
        }
        long id = ((long) stretch << 33 ^ (long) slot << 1 & 0x1FFFFFFFEL) ^ (alongX ? 1 : 0);
        return new Group(id, alongX, line(alongX, stretch), start, piers, (g >>> 20 & 1) == 0, (int) (g >>> 24 & 0xFFFF),
                LOW + (int) Math.floorMod(g >>> 40, (long) (HIGH - LOW + 1)), hash(stretch, slot, alongX ? 6 : 7), 0, 0);
    }

    /** The long road of a part of an east-west line, or {@link #NO_ROAD}. */
    private LongRoad longRoad(int stretch, int part) {
        if (longRoads.size() > 4096) {
            longRoads.clear();
        }
        return longRoads.computeIfAbsent((long) stretch << 32 ^ part & 0xFFFFFFFFL, k -> {
            if ((hash(stretch, part, 8) >>> 11) * 0x1.0p-53 >= LONG_CHANCE) {
                return NO_ROAD;
            }
            int z = line(true, stretch) + WIDTH / 2;
            OblivionColumn column = new OblivionColumn();
            for (int i = 0; i < LONG_TRIES; i++) {
                long g = hash(stretch, part * 64L + i, 9);
                int piers = (g & 1) == 0 ? 15 : 17, length = piers * SPAN;
                int start = part * LONG + (int) Math.floorMod(g >>> 8, (long) (LONG - length + 1));
                if (!TrenchTunnels.towerStands(world, start + SPAN / 2 + piers / 2 * SPAN, z, column)) {
                    continue;
                }
                boolean clear = true;
                for (int pier = 0; pier < piers && clear; pier++) {
                    world.sample(start + SPAN / 2 + pier * SPAN, z, column);
                    clear = column.volcano <= 0 && column.lava != OblivionColumn.LAVA_CRATER;
                }
                if (clear) {
                    return new LongRoad(start, piers, g, LOW + (int) Math.floorMod(g >>> 40, (long) (HIGH - LOW + 1)));
                }
            }
            return NO_ROAD;
        });
    }

    /** The three ruins of a long road. */
    private void longGroups(int stretch, int part, LongRoad road, int alongLow, int alongHigh, List<Group> out) {
        int[] sizes = road.piers == 15 ? new int[] {5, 5, 5} : new int[] {6, 5, 6};
        for (int i = 0, start = road.start; i < 3; start += sizes[i++] * SPAN) {
            if (start > alongHigh || start + sizes[i] * SPAN <= alongLow) {
                continue;
            }
            long g = hash(stretch, part * 4L + i, 10);
            // slots this far out are never a ruin's own, so the name is free
            long id = ((long) stretch << 33 ^ (long) (0x40000000 + part * 4 + i) << 1 & 0x1FFFFFFFEL) ^ 1;
            out.add(new Group(id, true, line(true, stretch), start, sizes[i], (g >>> 20 & 1) == 0, (int) (g >>> 24 & 0xFFFF), road.lift,
                    hash(stretch, part * 4L + i, 11), road.start, road.piers));
        }
    }

    /** Adds the groups whose blocks may fall in a rectangle of the world. */
    public void near(int minX, int minZ, int maxX, int maxZ, List<Group> out) {
        along(true, minX, minZ, maxX, maxZ, out);
        along(false, minX, minZ, maxX, maxZ, out);
    }

    private void along(boolean alongX, int minX, int minZ, int maxX, int maxZ, List<Group> out) {
        {
            int acrossLow = alongX ? minZ : minX, acrossHigh = alongX ? maxZ : maxX, alongLow = alongX ? minX : minZ, alongHigh = alongX ? maxX : maxZ;
            for (int stretch = Math.floorDiv(acrossLow - WIDTH, LINE); stretch <= Math.floorDiv(acrossHigh, LINE); stretch++) {
                int across = line(alongX, stretch);
                if (across > acrossHigh || across + WIDTH <= acrossLow) {
                    continue;
                }
                for (int slot = Math.floorDiv(alongLow, SLOT); slot <= Math.floorDiv(alongHigh, SLOT); slot++) {
                    Group group = group(alongX, stretch, slot);
                    if (group != null && group.start <= alongHigh && group.start + group.length() > alongLow) {
                        out.add(group);
                    }
                }
                for (int part = Math.floorDiv(alongLow, LONG); alongX && part <= Math.floorDiv(alongHigh, LONG); part++) {
                    LongRoad road = longRoad(stretch, part);
                    if (road != NO_ROAD) {
                        longGroups(stretch, part, road, alongLow, alongHigh, out);
                    }
                }
            }
        }
    }

    /**
     * The height of a group's road, or {@link #NONE} where it cannot stand: on a volcano, or too high for the world.
     * The same for every pier of the group.
     */
    public int deck(Group group) {
        if (decks.size() > 4096) {
            decks.clear();
        }
        // the ruins of a long road stand at one height: that of all its piers
        boolean whole = group.roadPiers > 0;
        long key = whole ? (group.across * 0x9E3779B1L ^ group.roadStart) | 1L << 62 : group.id & ~(1L << 62);
        int piers = whole ? group.roadPiers : group.piers, first = whole ? group.roadStart - group.start : 0;
        return decks.computeIfAbsent(key, id -> {
            OblivionColumn column = new OblivionColumn();
            int ground = Integer.MIN_VALUE;
            boolean trench = false;
            for (int pier = 0; pier < piers; pier++) {
                world.sample(group.pierX(0) + (group.alongX ? first + pier * SPAN : 0), group.pierZ(0) + (group.alongX ? 0 : first + pier * SPAN), column);
                if (column.volcano > 0 || column.lava == OblivionColumn.LAVA_CRATER) {
                    return NONE;
                }
                ground = Math.max(ground, column.lava != OblivionColumn.LAVA_NONE ? column.fluidTop : column.top);
                trench |= column.lava == OblivionColumn.LAVA_OCEAN && column.trench > 0.5;
            }
            // over a trench the road runs low, near the lava: its piers go a long way down as it is
            int deck = ground + (trench ? TRENCH_LOW + group.lift / 4 : group.lift);
            return deck + 8 > top ? NONE : deck;
        });
    }
}
