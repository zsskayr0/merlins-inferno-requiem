package dev.zsskayr.merlins_inferno.entity.wyvern.spring;

import dev.zsskayr.merlins_inferno.registry.ModTags;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Spring, spreading out of one place for good. It creeps from one open block to the next along whatever they lie against, so it
 * goes over the land, up its walls and under its roofs, but never through them. Some ground takes it slower than the rest, so
 * that it ends in lobes and patches; {@code widest} is only as far as it can ever get.
 */
public final class SpringGrowth {
    /** Metres round it that go at once, the furthest it gets, and how much further it creeps in a second: there in 13 seconds. */
    public static final double START = 4, WIDEST = 45, QUICK = 3.67;
    /** How far it is let creep in all. Slow ground makes that a shorter way than it looks. */
    public static final double CREEPS = WIDEST * 1.15;
    /** Blocks changed in a tick, and places looked at. */
    public static final int PACE = 48, LOOKS = 900;
    private static final int HANGS = 4;
    /** A head this old grows no longer by itself. */
    private static final int GROWN = GrowingPlantHeadBlock.MAX_AGE;
    private static final List<int[]> STEPS = new ArrayList<>();
    static {
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++)
            if (Math.abs(x) + Math.abs(y) + Math.abs(z) == 1 || Math.abs(x) + Math.abs(y) + Math.abs(z) == 2) STEPS.add(new int[]{x, y, z});
    }
    private record Place(BlockPos at, double far) {}

    private final SpringGround ground;
    private final BlockPos from;
    private final double widest;
    private final long seed;
    private final RandomSource random;
    private final PriorityQueue<Place> edge = new PriorityQueue<>(Comparator.comparingDouble(Place::far));
    private final LongOpenHashSet seen = new LongOpenHashSet(), reached = new LongOpenHashSet();

    public SpringGrowth(SpringGround ground, BlockPos from, double widest, long seed) {
        this.ground = ground;
        this.from = from.immutable();
        this.widest = widest;
        this.seed = seed;
        random = RandomSource.create(seed);
        for (int up = 0; up < 3; up++) {
            BlockPos at = this.from.above(up);
            if (!ground.there(at) || !ground.open(at, ground.at(at))) continue;
            seen.add(at.asLong());
            edge.add(new Place(at, 0));
            break;
        }
    }
    public BlockPos from() { return from; }
    /** Whether it has come to that open block, changed anything there or not. */
    public boolean reached(BlockPos at) { return reached.contains(at.asLong()); }
    /** Nothing left that it could still get to. */
    public boolean done() { return edge.isEmpty(); }

    /** Lets it creep up to {@code reach}, changing no more than about {@code pace} blocks. How many it changed. */
    public int grow(double reach, int pace) {
        int changed = 0;
        for (int looked = 0; looked < LOOKS && changed < pace && !edge.isEmpty() && edge.peek().far <= reach; looked++) {
            Place place = edge.poll();
            reached.add(place.at.asLong());
            changed += touch(place.at);
            spread(place);
        }
        return changed;
    }

    private void spread(Place place) {
        for (int[] step : STEPS) {
            BlockPos at = place.at.offset(step[0], step[1], step[2]);
            if (seen.contains(at.asLong()) || at.distSqr(from) > widest * widest || !ground.there(at) || !ground.open(at, ground.at(at))) continue;
            boolean corner = Math.abs(step[0]) + Math.abs(step[1]) + Math.abs(step[2]) == 2;
            if (corner && !round(place.at, step) || !touches(at)) continue;
            seen.add(at.asLong());
            // never cheaper than the way itself, or its limit would show as a circle
            edge.add(new Place(at, place.far + (corner ? 1.414 : 1) * (1 + .75 * Math.pow(cloud(at, 6, 1), 1.8))));
        }
    }
    /** Round an edge, not through the crack between two blocks. */
    private boolean round(BlockPos at, int[] step) {
        for (int axis = 0; axis < 3; axis++) {
            if (step[axis] == 0) continue;
            BlockPos by = at.offset(axis == 0 ? step[0] : 0, axis == 1 ? step[1] : 0, axis == 2 ? step[2] : 0);
            if (ground.there(by) && ground.open(by, ground.at(by))) return true;
        }
        return false;
    }
    private boolean touches(BlockPos at) {
        for (Direction side : Direction.values()) {
            BlockPos by = at.relative(side);
            if (!ground.there(by)) continue;
            BlockState state = ground.at(by);
            if (!ground.open(by, state) && !ground.is(state, BlockTags.LEAVES)) return true;
        }
        return false;
    }

    // ---- what grows

    /** Everything round one open block, and then in it. */
    private int touch(BlockPos at) {
        if (ground.spared(at)) return 0;
        double t = Math.clamp((Math.sqrt(at.distSqr(from)) / widest - .25) / .75, 0, 1), thick = 1.15 - .97 * t * t * (3 - 2 * t);
        boolean ruin = ground.ruin(at);
        int changed = 0;
        for (Direction side : Direction.values()) {
            BlockPos by = at.relative(side);
            if (!ground.there(by)) continue;
            BlockState was = ground.at(by), to = turned(at, was, side, ruin);
            if (to != null && chance(by, thick * (side == Direction.DOWN ? 1.1 : side == Direction.UP ? .6 : .85))) changed += put(List.of(new SpringGround.Change(by, to)));
        }
        if (!ground.at(at).isAir()) return changed;
        int grown = floor(at, thick, ruin);
        if (grown == 0) grown = wall(at, thick, ruin);
        if (grown == 0) grown = roof(at, thick, ruin);
        return changed + grown;
    }
    /** What a block beside an open one turns to, or null. */
    private BlockState turned(BlockPos at, BlockState was, Direction side, boolean ruin) {
        // soil only from above: grass under something solid would be dirt again
        if (ground.is(was, ModTags.Blocks.SPRING_SOIL)) return side != Direction.DOWN ? null : Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyDirtBlock.SNOWY, ground.is(ground.at(at), BlockTags.SNOW));
        if (ground.is(was, ModTags.Blocks.SPRING_STONE)) return Blocks.MOSS_BLOCK.defaultBlockState();
        return ruin && ground.is(was, ModTags.Blocks.SPRING_WEATHERS) ? mossy(was) : null;
    }
    /** Its mossy kind, laid the same way; null when it has none. */
    static BlockState mossy(BlockState was) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(was.getBlock()), mossy = id.withPrefix("mossy_");
        return BuiltInRegistries.BLOCK.containsKey(mossy) ? BuiltInRegistries.BLOCK.get(mossy).withPropertiesOf(was) : null;
    }

    private int floor(BlockPos at, double thick, boolean ruin) {
        BlockPos under = at.below();
        BlockState on = ground.at(under);
        boolean moss = on.is(Blocks.MOSS_BLOCK);
        if (!moss && !ground.is(on, ModTags.Blocks.SPRING_CLINGS)) {
            boolean laid = ruin && ground.is(on, ModTags.Blocks.SPRING_WORKED) && ground.sturdy(under, on, Direction.UP);
            return laid && chance(at, thick * .28) ? plant(at, Blocks.MOSS_CARPET.defaultBlockState()) : 0;
        }
        if (!chance(at, thick * .62)) return 0;
        double r = random.nextDouble();
        if (moss) {
            if (r < .42) return plant(at, Blocks.MOSS_CARPET.defaultBlockState());
            r = (r - .42) / .58;
        }
        Block plant = r < .52 ? Blocks.SHORT_GRASS : r < .64 ? Blocks.TALL_GRASS : r < .77 ? Blocks.FERN : r < .82 ? Blocks.LARGE_FERN : flower(at);
        return plant == null ? 0 : plant(at, plant.defaultBlockState());
    }
    /** The same few kinds near each other, as they seed themselves. */
    private Block flower(BlockPos at) {
        List<Block> all = ground.flowers();
        return all.isEmpty() ? null : all.get(Math.floorMod((int) (hash(at.getX() >> 3, at.getY() >> 4, at.getZ() >> 3, 7) * 9973) + random.nextInt(2), all.size()));
    }
    private int plant(BlockPos at, BlockState state) {
        if (!ground.lives(at, state)) return 0;
        if (!(state.getBlock() instanceof DoublePlantBlock)) return put(List.of(new SpringGround.Change(at, state)));
        BlockPos top = at.above();
        if (!ground.there(top) || !ground.at(top).isAir()) return 0;
        return put(List.of(new SpringGround.Change(at, state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER)), new SpringGround.Change(top, state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER))));
    }
    private boolean clings(BlockPos by, BlockState state, Direction side, boolean ruin) {
        return ground.there(by) && (ground.is(state, ModTags.Blocks.SPRING_CLINGS) || ruin && (ground.is(state, ModTags.Blocks.SPRING_WORKED) || ground.is(state, ModTags.Blocks.SPRING_WEATHERS)))
                && ground.sturdy(by, state, side.getOpposite());
    }
    private int wall(BlockPos at, double thick, boolean ruin) {
        for (Direction side : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
            BlockPos by = at.relative(side);
            if (!clings(by, ground.at(by), side, ruin)) continue;
            boolean dark = ground.light(at) < 8;
            if (dark && chance(at, thick * .16)) return put(List.of(new SpringGround.Change(at, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(side), true))));
            if (!chance(at, thick * (dark ? .08 : .17))) return 0;
            BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side), true);
            return hang(at, 1 + random.nextInt(HANGS), 0, (last, i) -> vine);
        }
        return 0;
    }
    /** Under a roof only, never beneath the open sky. */
    private int roof(BlockPos at, double thick, boolean ruin) {
        BlockPos by = at.above();
        if (!clings(by, ground.at(by), Direction.UP, ruin) || ground.sky(at)) return 0;
        if (chance(at, thick * .10)) {
            int vines = hang(at, 1 + random.nextInt(HANGS), 3, (last, i) -> (last ? Blocks.CAVE_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, GROWN) : Blocks.CAVE_VINES_PLANT.defaultBlockState())
                    .setValue(CaveVines.BERRIES, random.nextInt(3) == 0));
            if (vines > 0) return vines;
        }
        return chance(at, thick * .16) ? put(List.of(new SpringGround.Change(at, Blocks.HANGING_ROOTS.defaultBlockState()))) : 0;
    }
    private interface Hanging { BlockState of(boolean last, int i); }
    /** So many of it, one under the other, as far as there is air and {@code clear} blocks more. */
    private int hang(BlockPos at, int most, int clear, Hanging what) {
        int room = 0;
        while (room < most + clear && ground.there(at.below(room)) && ground.at(at.below(room)).isAir() && !ground.spared(at.below(room))) room++;
        int length = Math.min(most, room - clear);
        if (length < 1) return 0;
        List<SpringGround.Change> all = new ArrayList<>(length);
        for (int i = 0; i < length; i++) all.add(new SpringGround.Change(at.below(i), what.of(i == length - 1, i)));
        return put(all);
    }
    private int put(List<SpringGround.Change> all) { return ground.put(all) ? all.size() : 0; }

    // ---- chance

    /** Likelier in some patches than in others. */
    private boolean chance(BlockPos at, double p) { return random.nextDouble() < p + (p < 1 ? (cloud(at, 4, 2) - .5) * 1.3 * p : 0); }
    private double hash(int x, int y, int z, int salt) {
        long h = seed ^ x * 341873128712L ^ y * 132897987541L ^ z * 914744123L ^ salt * 2654435761L;
        h = (h ^ h >>> 31) * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 29) * 0xBF58476D1CE4E5B9L;
        return ((h ^ h >>> 32) & 0xFFFFFF) / (double) 0x1000000;
    }
    /** Smooth from place to place, 0 to 1, {@code wide} blocks from one height of it to the next. */
    private double cloud(BlockPos at, double wide, int salt) {
        double x = at.getX() / wide, y = at.getY() / wide, z = at.getZ() / wide, sum = 0;
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double f = ease(x - i), g = ease(y - j), h = ease(z - k);
        for (int c = 0; c < 8; c++) sum += hash(i + (c & 1), j + (c >> 1 & 1), k + (c >> 2), salt) * ((c & 1) == 0 ? 1 - f : f) * ((c >> 1 & 1) == 0 ? 1 - g : g) * (c >> 2 == 0 ? 1 - h : h);
        return sum;
    }
    private static double ease(double t) { return t * t * (3 - 2 * t); }
}
