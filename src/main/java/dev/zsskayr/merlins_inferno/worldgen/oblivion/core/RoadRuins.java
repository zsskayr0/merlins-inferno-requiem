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
    private static final int[] PIERS = {1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5, 6, 6};

    /**
     * @param alongX whether the road runs east to west
     * @param across the lowest coordinate the group takes across its road
     * @param start the lowest coordinate it takes along it
     * @param pick chooses the piece among those with as many piers
     * @param chest decides whether a chest was left on the road and where; see {@link #hasChest()}
     */
    public record Group(long id, boolean alongX, int across, int start, int piers, boolean turned, int pick, int lift, long chest) {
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
                LOW + (int) Math.floorMod(g >>> 40, (long) (HIGH - LOW + 1)), hash(stretch, slot, alongX ? 6 : 7));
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
        return decks.computeIfAbsent(group.id, id -> {
            OblivionColumn column = new OblivionColumn();
            int ground = Integer.MIN_VALUE;
            for (int pier = 0; pier < group.piers; pier++) {
                world.sample(group.pierX(pier), group.pierZ(pier), column);
                if (column.volcano > 0 || column.lava == OblivionColumn.LAVA_CRATER) {
                    return NONE;
                }
                ground = Math.max(ground, column.lava != OblivionColumn.LAVA_NONE ? column.fluidTop : column.top);
            }
            int deck = ground + group.lift;
            return deck + 8 > top ? NONE : deck;
        });
    }
}
