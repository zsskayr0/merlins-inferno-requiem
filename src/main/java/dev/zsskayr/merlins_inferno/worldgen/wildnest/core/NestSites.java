package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where in the Evergarden the nests are. The land is laid out in squares, each with one nest at most, for which a place is
 * looked for all over the square: the right biome, even enough to take it, no river through it. Always the same for a seed.
 */
public final class NestSites {
    /** {@code spacing}: how wide a square is; {@code apart}: how much of it is left free towards the next; both in chunks. {@code sizes}: how common each size is. */
    public record Rules(int spacing, int apart, int salt, List<Integer> sizes, Map<Kind, Set<EvergardenBiome>> homes) {}

    /** How far the middle of the land about each size of nest is from its edge. */
    private static final int[][] REACH = {{84, 122, 132}, {52, 76, 98}, {58, 88, 116}, {82, 112, 132}};
    /** The highest any nest of that size comes over its lowest layer, and the last layer of the world but a few. */
    private static final int[] TALL = {104, 110, 142};
    private static final int TOP = 316;
    private static final int LOOKS = 480, TRIES = 60, SEA_TOP = 62;

    private final EvergardenWorld world;
    private final Rules rules;
    private final Map<Long, Optional<NestSite>> found = new ConcurrentHashMap<>();
    private final ThreadLocal<Column> column = ThreadLocal.withInitial(Column::new);

    public NestSites(EvergardenWorld world, Rules rules) { this.world = world; this.rules = rules; }

    public static int reach(Kind kind, int size) { return REACH[kind.ordinal()][size]; }
    public EvergardenWorld world() { return world; }

    /** The nest of the square that chunk lies in, if there is room for one. */
    public Optional<NestSite> in(int chunkX, int chunkZ) {
        int i = Math.floorDiv(chunkX, rules.spacing), k = Math.floorDiv(chunkZ, rules.spacing);
        return found.computeIfAbsent((long) i << 32 | k & 0xFFFFFFFFL, key -> Optional.ofNullable(look(i, k)));
    }
    /** The nest whose land that column lies in, its own edge being so much further out; or null. */
    public NestSite at(int x, int z, int beyond) {
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
            NestSite site = in((x >> 4) + i * rules.spacing, (z >> 4) + k * rules.spacing).orElse(null);
            if (site != null && hypot(x - site.x(), z - site.z()) < reach(site.kind(), site.size()) + beyond) return site;
        }
        return null;
    }

    private NestSite look(int i, int k) {
        int seed = (int) (world.seed() ^ world.seed() >>> 32) + rules.salt;
        Dice dice = new Dice((int) (long) (hash(i, seed, k, rules.salt) * 4294967296.0));
        int room = Math.max(1, rules.spacing - rules.apart);
        List<int[]> spots = new ArrayList<>();
        List<EvergardenBiome> lands = new ArrayList<>();
        Column c = column.get();
        for (int n = 0; n < LOOKS; n++) {
            int x = (i * rules.spacing + dice.below(room) << 4) + 8, z = (k * rules.spacing + dice.below(room) << 4) + 8;
            world.sample(x + 2, z + 2, c); // where the game looks up the biome of that place
            spots.add(new int[]{x, z});
            lands.add(c.biome);
        }
        // whichever comes first, so that those at home in the rarer lands come to their own
        List<Kind> kinds = new ArrayList<>(List.of(Kind.values()));
        for (int n = kinds.size() - 1; n > 0; n--) Collections.swap(kinds, n, dice.below(n + 1));
        int wanted = size(dice), form = dice.below(1 << 16);
        for (Kind kind : kinds) for (int size = wanted; size >= 0; size--) {
            int tries = 0;
            for (int n = 0; n < LOOKS && tries < TRIES; n++) {
                if (!rules.homes.getOrDefault(kind, Set.of()).contains(lands.get(n))) continue;
                tries++;
                NestSite site = fits(kind, size, form, spots.get(n)[0], spots.get(n)[1]);
                if (site != null) return site;
            }
        }
        return null;
    }
    private int size(Dice dice) {
        double left = dice.next() * rules.sizes.stream().mapToInt(Integer::intValue).sum();
        for (int size = 0; size < rules.sizes.size(); size++) if ((left -= rules.sizes.get(size)) < 0) return size;
        return 0;
    }

    /** Ground, and what it is: whether sea lies over it, whether the biome is one of theirs. */
    private record Look(double turn, double out, int top, boolean sea, boolean theirs) {}

    /** The nest set down there the way it fits best, or null. */
    private NestSite fits(Kind kind, int size, int form, int x, int z) {
        int reach = reach(kind, size);
        boolean coast = kind == Kind.SOLSTICE;
        Set<EvergardenBiome> homes = rules.homes.get(kind);
        List<Look> edge = new ArrayList<>(), inner = new ArrayList<>();
        for (int[] ring : new int[][]{{0, 1}, {100, 24}, {45, 8}, {75, 16}}) for (int n = 0; n < ring[1]; n++) {
            double t = n * 2 * PI / ring[1], r = reach * ring[0] / 100.0;
            Look look = look(homes, coast, Shapes.round(x + cos(t) * r), Shapes.round(z + sin(t) * r), t, ring[0] / 100.0);
            if (look == null) return null;
            (ring[0] == 100 ? edge : inner).add(look);
        }
        if (!coast && edge.stream().filter(Look::theirs).count() < edge.size() * .6) return null;
        NestSite best = null;
        double least = Double.MAX_VALUE;
        for (int n = 0; n < 4; n++) {
            int turn = n + form & 3; // the first of those that do as well
            // FRONT is a quarter turn, and every turn of the nest is one more
            double front = Shapes.FRONT + turn * PI / 2, off;
            int y;
            if (coast) {
                y = SEA_TOP - 3;
                off = shore(edge, front);
            } else {
                double mean = edge.stream().mapToInt(Look::top).average().orElse(0);
                y = Shapes.round(mean - 5);
                off = 0;
                for (Look l : edge) {
                    double d = l.top - y - 5;
                    boolean back = kind == Kind.BOREAL && apart(l.turn, front) > 1.2;
                    if (d > (back ? 34 : 17) || d < (back ? -24 : -17)) off = Double.MAX_VALUE;
                    off += back && d > 0 ? d * .2 : Math.abs(d);
                }
                for (Look l : inner) if (l.top - y > 30 || l.top - y < -20) off = Double.MAX_VALUE;
            }
            if (y + TALL[size] > TOP) continue;
            if (off < least) { least = off; best = new NestSite(kind, size, form, x, y, z, turn); }
        }
        return best != null && dry(best, reach, coast) ? best : null;
    }
    private Look look(Set<EvergardenBiome> homes, boolean coast, int x, int z, double turn, double out) {
        Column c = column.get();
        world.sample(x, z, c);
        boolean sea = c.biome.ocean() || c.top < SEA_TOP;
        if (wet(c) || c.volcano > 0 || c.nest > 0 || c.grove > 0 || !coast && sea) return null;
        return new Look(turn, out, c.top, sea, homes.contains(c.biome));
    }
    private static boolean wet(Column c) { return c.water == Column.WATER_RIVER || c.water == Column.WATER_LAKE || c.water == Column.WATER_CRATER; }

    /** How badly the sea lies for a volcano that looks out over it: all of it before it, and low land behind. */
    private static double shore(List<Look> edge, double front) {
        double off = 0;
        int before = 0, sea = 0, behind = 0, land = 0;
        for (Look l : edge) {
            double t = apart(l.turn, front);
            if (t < 1) { before++; if (l.sea) sea++; }
            if (t > 2) { behind++; if (!l.sea) land++; }
            double d = l.top - (l.sea ? SEA_TOP - 8 : SEA_TOP + 3);
            if (d > 18 || d < -34) return Double.MAX_VALUE;
            off += Math.abs(d);
        }
        return sea < before * .8 || land < behind * .6 ? Double.MAX_VALUE : off + (before - sea) * 40 + (behind - land) * 20;
    }

    /** No river or lake anywhere in it, looked for closely, and no volcano or grove that the first look missed. */
    private boolean dry(NestSite site, int reach, boolean coast) {
        Column c = column.get();
        for (int i = -reach - 6; i <= reach + 6; i += 7) for (int k = -reach - 6; k <= reach + 6; k += 7) {
            if (hypot(i, k) > reach + 6) continue;
            world.sample(site.x() + i, site.z() + k, c);
            if (wet(c) || c.grove > 0 || !coast && c.top < SEA_TOP) return false;
        }
        return true;
    }
}
