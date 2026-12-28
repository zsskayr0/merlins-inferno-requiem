package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One nest as it is to stand, each kind in its own manner and no two seeds alike: a crater of dark glass, woven branches,
 * roots over moss, walls of ice. After the drawings in merlins_inferno_docs/docs/wyvern/nest/v02. Places are counted from the
 * Nest block, the ground it stands on being one below; the open side is to the south until the whole is turned.
 */
public final class NestPlan {
    /** What a player hands over for it. Anything of the group will do, and is what the nest is then made of. */
    public enum Material {
        DARK_STONE, MAGMA, LOGS, STONE, EARTH, LEAVES, MOSS, FLOWERS, ICE, SNOW;
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public TagKey<Item> tag() { return ModTags.Items.nest(id()); }
    }
    /** What it would best be made of there. */
    enum Look {
        SMOOTH_BASALT(Material.DARK_STONE, () -> Blocks.SMOOTH_BASALT), BASALT(Material.DARK_STONE, () -> Blocks.BASALT), BLACKSTONE(Material.DARK_STONE, () -> Blocks.BLACKSTONE),
        OBSIDIAN(Material.DARK_STONE, () -> Blocks.OBSIDIAN), TUFF(Material.DARK_STONE, () -> Blocks.TUFF), GLASS(Material.DARK_STONE, () -> Blocks.TINTED_GLASS),
        MAGMA(Material.MAGMA, () -> Blocks.MAGMA_BLOCK),
        SPRUCE(Material.LOGS, () -> Blocks.SPRUCE_LOG), DARK_OAK(Material.LOGS, () -> Blocks.DARK_OAK_LOG), BARE(Material.LOGS, () -> Blocks.STRIPPED_DARK_OAK_LOG),
        BARK(Material.LOGS, () -> Blocks.JUNGLE_WOOD), COBBLE(Material.STONE, () -> Blocks.COBBLESTONE), ROCK(Material.STONE, () -> Blocks.STONE),
        ANDESITE(Material.STONE, () -> Blocks.ANDESITE), MOSSY(Material.STONE, () -> Blocks.MOSSY_COBBLESTONE), COARSE(Material.EARTH, () -> Blocks.COARSE_DIRT), PODZOL(Material.EARTH, () -> Blocks.PODZOL),
        AMBER(Material.LEAVES, () -> ModBlocks.AMBER_LEAVES.get()), AZALEA(Material.LEAVES, () -> Blocks.AZALEA_LEAVES), BLOSSOM(Material.LEAVES, () -> Blocks.FLOWERING_AZALEA_LEAVES),
        MOSS(Material.MOSS, () -> Blocks.MOSS_BLOCK), TULIP(Material.FLOWERS, () -> Blocks.PINK_TULIP), ALLIUM(Material.FLOWERS, () -> Blocks.ALLIUM), BLUET(Material.FLOWERS, () -> Blocks.AZURE_BLUET),
        DAISY(Material.FLOWERS, () -> Blocks.OXEYE_DAISY), FERN(Material.FLOWERS, () -> Blocks.FERN), GRASS(Material.FLOWERS, () -> Blocks.SHORT_GRASS),
        BLUE_ICE(Material.ICE, () -> Blocks.BLUE_ICE), PACKED_ICE(Material.ICE, () -> Blocks.PACKED_ICE), SNOW(Material.SNOW, () -> Blocks.SNOW_BLOCK);
        final Material material;
        final Supplier<Block> block;
        Look(Material material, Supplier<Block> block) {
            this.material = material;
            this.block = block;
        }
    }
    /** One block of it; along is the way a log lies. */
    public record Cell(BlockPos pos, Look look, Direction.Axis along) {
        public Material material() { return look.material; }
        public Block best() { return look.block.get(); }
        /** This block as it goes there. */
        public BlockState with(Block block) {
            BlockState state = block.defaultBlockState();
            if (state.hasProperty(RotatedPillarBlock.AXIS)) state = state.setValue(RotatedPillarBlock.AXIS, along);
            if (state.hasProperty(LeavesBlock.PERSISTENT)) state = state.setValue(LeavesBlock.PERSISTENT, true);
            return state;
        }
    }

    private record Key(WyvernSpecies kind, NestSize size, int seed, int turns) {}
    private static final Map<Key, NestPlan> KNOWN = new LinkedHashMap<>(16, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, NestPlan> eldest) { return size() > 64; }
    };
    private static final double FRONT = Math.PI / 2;
    private static final Look[] ROUGH = {Look.SPRUCE, Look.DARK_OAK, Look.SPRUCE, Look.BARE, Look.DARK_OAK};

    /** In the order in which it is built: from the middle outward and from the ground up. */
    public final List<Cell> cells;
    private final Map<Material, Integer> wants = new EnumMap<>(Material.class);

    /** The same one for the same seed, always; turns are quarters, clockwise from above. */
    public static synchronized NestPlan of(WyvernSpecies kind, NestSize size, int seed, int turns) {
        return KNOWN.computeIfAbsent(new Key(kind, size, seed, turns & 3), k -> new NestPlan(k.kind, k.size, k.seed, k.turns));
    }
    public Map<Material, Integer> wants() { return wants; }

    private final double k;
    private final int r;
    private final Random random;
    private final Map<BlockPos, Cell> at = new HashMap<>();

    private NestPlan(WyvernSpecies kind, NestSize size, int seed, int turns) {
        k = size.scale;
        r = (int) Math.ceil(9.5 * k + 1.6);
        random = new Random(seed * 31L + kind.ordinal() * 7L + size.ordinal());
        switch (kind) {
            case SOLSTICE -> crater();
            case TEMPEST -> branches();
            case VERDANT -> roots();
            case BOREAL -> ice();
        }
        // the block itself, and room round it for whoever tends the eggs
        at.keySet().removeIf(p -> p.getY() > 0 && p.getX() * p.getX() + p.getZ() * p.getZ() < 3);
        Map<Cell, Double> order = new HashMap<>();
        for (Cell c : at.values()) order.put(c, c.pos.getY() * 1.6 + Math.hypot(c.pos.getX(), c.pos.getZ()) * .55 + new Random(c.pos.asLong() ^ seed).nextDouble() * 1.5);
        List<Cell> all = new ArrayList<>(at.values());
        all.sort(java.util.Comparator.<Cell>comparingDouble(order::get).thenComparingLong(c -> c.pos.asLong()));
        List<Cell> turned = new ArrayList<>(all.size());
        for (Cell c : all) {
            BlockPos p = c.pos.below();
            for (int i = 0; i < turns; i++) p = new BlockPos(-p.getZ(), p.getY(), p.getX());
            Direction.Axis along = (turns & 1) == 0 || c.along == Direction.Axis.Y ? c.along : c.along == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            turned.add(new Cell(p, c.look, along));
            wants.merge(c.look.material, 1, Integer::sum);
        }
        cells = List.copyOf(turned);
        at.clear();
    }

    // ---- the pencil: y is 0 on the ground here

    private void put(int x, int y, int z, Look look) { put(x, y, z, look, Direction.Axis.Y); }
    private void put(int x, int y, int z, Look look, Direction.Axis along) {
        BlockPos p = new BlockPos(x, y, z);
        at.put(p, new Cell(p, look, along));
    }
    private int top(int x, int z) {
        for (int y = 16; y >= 0; y--) if (at.containsKey(new BlockPos(x, y, z))) return y;
        return 0;
    }
    private Look at(int x, int y, int z) {
        Cell c = at.get(new BlockPos(x, y, z));
        return c == null ? null : c.look;
    }
    private Look any(Look... looks) { return looks[random.nextInt(looks.length)]; }
    private double between(double a, double b) { return a + (b - a) * random.nextDouble(); }
    private interface Spot { void at(int x, int z, double far, double turn); }
    /** Every column of it: how far from the middle, as if it were drawn at full size, and which way. */
    private void round(Spot spot) {
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.hypot(x, z);
            if (d <= r + .3) spot.at(x, z, d / k, Math.atan2(z, x));
        }
    }
    private static double away(double turn, double from) { return Math.abs(Math.floorMod((long) Math.round((turn - from + Math.PI) * 1e6), (long) (2 * Math.PI * 1e6)) / 1e6 - Math.PI); }
    /** Slow waves over the ground, -1 to 1. */
    private double[][] waves() {
        double[][] w = new double[5][3];
        for (double[] one : w) {
            one[0] = between(.25, .9);
            one[1] = between(.25, .9);
            one[2] = random.nextDouble() * 7;
        }
        return w;
    }
    private static double wave(double[][] w, double x, double z) {
        double sum = 0;
        for (int i = 0; i < w.length; i++) sum += Math.sin(w[i][0] * x + w[i][1] * z * (i % 2 == 0 ? 1 : -1) + w[i][2]);
        return sum / w.length;
    }
    private static Direction.Axis along(double turn) { return Math.abs(Math.cos(turn)) > .7 ? Direction.Axis.X : Direction.Axis.Z; }

    /** A crater of melted rock, dark glass on its rim and spikes of it at the back. */
    private void crater() {
        double[][] w = waves();
        double high = 1.3 + 3.4 * k, turn = random.nextDouble() * 6;
        round((x, z, d, t) -> {
            double rim = 6.5 + .5 * Math.sin(3 * t + turn), n = wave(w, x, z);
            if (d > 9.3 + .6 * Math.sin(5 * t + turn)) return;
            double h = d < 2.8 ? 0 : d < rim ? high * Math.pow((d - 2.8) / (rim - 2.8), 1.3) : high * (1 - (d - rim) / (9.4 - rim));
            if (d > 3.2) h += n * .7 * k;
            double a = away(t, FRONT);
            if (a < .75) h *= .12 + .6 * Math.max(0, a - .3);
            int top = Math.max(0, (int) Math.round(h));
            Look look = d < 2.9 ? random.nextDouble() < (d > 1.4 ? .55 : .15) ? Look.MAGMA : Look.SMOOTH_BASALT
                    : d < rim - 1.3 ? any(Look.SMOOTH_BASALT, Look.BLACKSTONE, Look.OBSIDIAN, Look.MAGMA, Look.SMOOTH_BASALT)
                    : d < rim + .8 ? any(Look.OBSIDIAN, Look.OBSIDIAN, Look.BLACKSTONE, top > 1 ? Look.GLASS : Look.OBSIDIAN)
                    : n < .2 ? any(Look.BASALT, Look.BLACKSTONE, Look.SMOOTH_BASALT, Look.BLACKSTONE) : any(Look.TUFF, Look.SMOOTH_BASALT);
            for (int y = 0; y <= top; y++) put(x, y, z, y == top ? look : y == top - 1 && look == Look.GLASS ? Look.OBSIDIAN : Look.BLACKSTONE);
        });
        int spikes = (int) Math.round(1 + 5 * k);
        for (int i = 0; i < spikes; i++) {
            double t = FRONT + Math.PI + (i - (spikes - 1) / 2.0) * .62, q = 6.7 * k;
            int x = (int) Math.round(q * Math.cos(t)), z = (int) Math.round(q * Math.sin(t)), y = top(x, z);
            int tall = (int) Math.round((1.5 + 3 * k) * (1 - .24 * Math.abs(t - FRONT - Math.PI)) + random.nextDouble());
            for (int j = 1; j <= tall; j++) put(x, y + j, z, j < tall ? Look.OBSIDIAN : Look.GLASS);
        }
    }

    /** Branches woven round a bed of leaves, higher at the back, where old ones still have their crowns. */
    private void branches() {
        double[][] w = waves();
        int rows = (int) Math.round(1 + 3.2 * k), base = k < .6 ? 0 : k < .9 ? 1 : 2;
        round((x, z, d, t) -> {
            for (int b = 0; b <= base; b++) if (d > 5 && d < 9.2 - b * 1.1 + .7 * wave(w, x * 2, z * 2) && (base > 0 || d < 6.8))
                put(x, b, z, any(Look.ROCK, Look.ANDESITE, Look.COBBLE, Look.MOSSY, Look.COARSE, Look.COBBLE));
            if (d < 4.8 + .5 / k) put(x, 0, z, d < 4.6 ? any(Look.AMBER, Look.AMBER, Look.PODZOL, Look.PODZOL, Look.COARSE) : Look.PODZOL);
        });
        // the way in is level with the bed
        at.keySet().removeIf(p -> p.getY() > 0 && away(Math.atan2(p.getZ(), p.getX()), FRONT) < .42);
        for (int row = 0; row < rows; row++) {
            double rad = 5.9 + .5 * row, cut = .42 + .22 * row, wide = row < rows - 1 ? 1.05 : .62;
            int y = base + 1 + row, chance = 95 - 6 * row;
            round((x, z, d, t) -> {
                if (Math.abs(d - rad) * k >= wide || away(t, FRONT) <= cut || random.nextInt(100) >= chance) return;
                Direction.Axis lies = Math.abs(Math.cos(t)) > .72 ? Direction.Axis.Z : Math.abs(Math.sin(t)) > .72 || random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z;
                put(x, y, z, any(ROUGH), lies);
            });
        }
        int ends = (int) Math.round(3 + 7 * k);
        for (int i = 0; i < ends; i++) {
            double t = FRONT + .9 + i * (2 * Math.PI - 1.8) / (ends - 1);
            int x = (int) Math.round(7 * k * Math.cos(t)), z = (int) Math.round(7 * k * Math.sin(t)), y = Math.max(base + 1, top(x, z));
            Direction.Axis lies = along(t);
            put(x, y, z, Look.SPRUCE, lies);
            put(x + (lies == Direction.Axis.X ? Math.cos(t) > 0 ? 1 : -1 : 0), y, z + (lies == Direction.Axis.Z ? Math.sin(t) > 0 ? 1 : -1 : 0), Look.SPRUCE, lies);
        }
        round((x, z, d, t) -> {
            int y = top(x, z);
            if (d > 5 && d < 7.6 && y > base && random.nextInt(100) < 12) put(x, y + 1, z, Look.AMBER);
        });
        if (k < .6) return;
        double[][] old = {{FRONT + Math.PI - .75 + between(-.2, .2), 3.5 + 5 * k}, {FRONT + Math.PI + .65 + between(-.2, .2), 2.5 + 4.5 * k}};
        for (double[] one : old) {
            int tall = (int) Math.round(one[1]), x = 0, z = 0;
            for (int j = 0; j < tall; j++) {
                double f = j / one[1], q = (7.2 - (k > .9 ? 2.6 : 1) * f * f) * k;
                put(x = (int) Math.round(q * Math.cos(one[0])), base + 1 + j, z = (int) Math.round(q * Math.sin(one[0])), Look.DARK_OAK);
            }
            for (int i = -2; i <= 2; i++) for (int j = 0; j < 3; j++) for (int l = -2; l <= 2; l++)
                if (Math.abs(i) * .8 + Math.abs(j - .7) + Math.abs(l) * .8 < 1.5 + k && random.nextInt(10) < 9 && at(x + i, base + tall + j, z + l) == null) put(x + i, base + tall + j, z + l, Look.AMBER);
        }
    }

    /** Roots that climb out of the ground on both sides of a mossy hollow and lean together at the back. */
    private void roots() {
        double[][] w = waves();
        round((x, z, d, t) -> {
            if (d > 9.2 + .5 * wave(w, x * 2, z * 2)) return;
            int top = d < 4 || away(t, FRONT) < .6 ? 0 : Math.max(0, (int) Math.round((1 - Math.abs(d - 6.6) / 2.8) * (1 + 1.8 * k) + wave(w, x, z) * .6));
            for (int y = 0; y <= top; y++) put(x, y, z, Look.MOSS);
        });
        int many = k < .6 ? 2 : k < .9 ? 4 : 6;
        for (int i = 0; i < many; i++) {
            int side = i % 2 == 0 ? -1 : 1, pair = i / 2;
            double from = FRONT + side * (.75 + .22 * pair), to = FRONT + side * (Math.PI + .1 - .16 * pair), tall = (2 + 6.4 * k) * (1 - .2 * pair), sway = random.nextDouble() * 6;
            for (int j = 0; j < 70; j++) {
                double f = j / 69.0, t = from + (to - from) * f, q = (6.9 + .9 * pair - (k > .6 ? 2.1 * f * f : 0) + .4 * Math.sin(6 * f + sway)) * k;
                double y = tall * Math.pow(f, 1.15) + .5 * Math.sin(8 * f + sway), thick = (.62 + .55 * k) * (1 - .45 * f), cx = q * Math.cos(t), cz = q * Math.sin(t);
                for (int x = (int) Math.floor(cx - thick); x <= cx + thick + 1; x++) for (int z = (int) Math.floor(cz - thick); z <= cz + thick + 1; z++)
                    if (Math.hypot(x - cx, z - cz) < thick) for (int h = Math.max(0, (int) Math.round(y - thick * 1.3)); h <= Math.round(y); h++)
                        put(x, h, z, Math.floorMod(x * 7 + h * 5 + z * 3, 9) != 0 ? Look.BARK : Look.MOSS, Math.abs(Math.cos(t)) > .7 ? Direction.Axis.Z : Direction.Axis.X);
            }
        }
        round((x, z, d, t) -> {
            int y = top(x, z), chance = random.nextInt(100);
            Look on = at(x, y, z);
            if (d < 2.6 || on == null) return;
            if (on == Look.BARK && y > 2 && chance < 18) put(x, y + 1, z, any(Look.AZALEA, Look.BLOSSOM, Look.BLOSSOM));
            else if (on == Look.MOSS && chance < 36 && !(away(t, FRONT) < .5 && d < 6))
                put(x, y + 1, z, any(Look.FERN, Look.GRASS, Look.TULIP, Look.ALLIUM, Look.BLUET, Look.DAISY, Look.BLOSSOM));
        });
    }

    /** Blades of ice raised in a crescent against the wind, leaning over a bed of snow. */
    private void ice() {
        double[][] w = waves();
        round((x, z, d, t) -> {
            if (d > 9.3 + .7 * wave(w, x * 2, z * 2)) return;
            int top = d < 4.6 || away(t, FRONT) < .65 ? 0 : Math.max(0, (int) Math.round((1 - Math.abs(d - 7) / 2.6) * (.8 + 1.5 * k) + wave(w, x, z) * .5));
            for (int y = 0; y <= top; y++) put(x, y, z, y == top ? Look.SNOW : Look.PACKED_ICE);
        });
        int blades = (int) Math.round(4 + 9 * k);
        double back = FRONT + Math.PI + between(-.25, .25);
        for (int i = 0; i < blades; i++) {
            double t = back + (i - (blades - 1) / 2.0) * (4.1 / blades);
            int tall = (int) Math.round(2.4 + 7 * k - away(t, back) * (1 + 1.9 * k) + between(-.8, 1.1));
            for (int j = 0; j < tall; j++) {
                double f = j / (double) tall, q = (7.1 - 2 * f * f) * k, thick = (.55 + .75 * k) * (1 - f) + .36, cx = q * Math.cos(t), cz = q * Math.sin(t);
                for (int x = (int) Math.floor(cx - thick); x <= cx + thick + 1; x++) for (int z = (int) Math.floor(cz - thick); z <= cz + thick + 1; z++)
                    if (Math.hypot(x - cx, z - cz) < thick) put(x, j + 1, z, f < .35 && random.nextInt(4) < 3 ? Look.BLUE_ICE : Look.PACKED_ICE);
            }
        }
        round((x, z, d, t) -> {
            int y = top(x, z);
            if (y > 1 && at(x, y, z) != Look.SNOW && random.nextInt(10) < 3) put(x, y, z, Look.SNOW);
        });
    }
}
