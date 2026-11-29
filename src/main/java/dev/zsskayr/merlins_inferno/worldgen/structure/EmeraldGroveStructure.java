package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenChunkGenerator;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenTerrain;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The Emerald Grove: Rowanwood trees of every size around one primordial tree at the grove's heart, and the ruins of
 * the people who lived under them.
 *
 * <p>The grove is laid out on a lattice of {@value #CELL}-block cells (the structure set places one start every 2 chunks,
 * so every cell asks once). Each cell holds at most one thing, a little off its centre: the heart tree if the grove's
 * heart falls in it, else a ruin, a great tree or a tree. The cells agree among themselves without ever looking at the
 * world, so any chunk can work out its neighbours: a cell gives way to every neighbour that outranks it (the heart
 * outranks all) and takes the first of its candidates that fits beside them, or stays an open glade. Fitting is tested on the real outlines seen from above, turned as placed: the wood from head
 * height up keeps clear of the neighbour's by more than {@value #BRANCH_GAP} blocks each side, and no more than a fifth of
 * the smaller crown may lie under the other, so the crowns meet and interlock at their edges while light still comes
 * through between them (a simulated grove has about 45% of its ground under leaves).
 *
 * <p>JSON: {@code {"type": "merlins_inferno:emerald_grove", "heart": [...], "great": [...], "trees": [...], "ruins": [...],
 * "great_chance": 0.2, "ruin_chance": 0.1, ...}}, template ids under {@code structure/}.
 */
public class EmeraldGroveStructure extends Structure {
    public static final MapCodec<EmeraldGroveStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.listOf().fieldOf("heart").forGetter(s -> s.heart),
            ResourceLocation.CODEC.listOf().fieldOf("great").forGetter(s -> s.great),
            ResourceLocation.CODEC.listOf().fieldOf("trees").forGetter(s -> s.trees),
            ResourceLocation.CODEC.listOf().fieldOf("ruins").forGetter(s -> s.ruins),
            Codec.floatRange(0, 1).fieldOf("great_chance").forGetter(s -> s.greatChance),
            Codec.floatRange(0, 1).fieldOf("ruin_chance").forGetter(s -> s.ruinChance)
    ).apply(instance, EmeraldGroveStructure::new));

    /** Cell size in blocks; must match the structure set's spacing (2 chunks). */
    public static final int CELL = 32;
    private static final int CELL_CHUNKS = CELL / 16;
    private static final int JITTER = 8;
    private static final int BRANCH_GAP = 2;
    /** Share of the smaller crown that may lie under the neighbour's. */
    private static final double CROWN_SHARE = 0.2;
    /** How many cells away a neighbour can still reach (two of the great trees side by side span some 150 blocks). */
    private static final int REACH_CELLS = 6;
    /** A ruin wants ground no rougher than this across its footprint. */
    private static final int RUIN_UNEVENNESS = 9;

    private final List<ResourceLocation> heart, great, trees, ruins;
    private final float greatChance, ruinChance;

    public EmeraldGroveStructure(Structure.StructureSettings settings, List<ResourceLocation> heart, List<ResourceLocation> great,
            List<ResourceLocation> trees, List<ResourceLocation> ruins, float greatChance, float ruinChance) {
        super(settings);
        this.heart = heart;
        this.great = great;
        this.trees = trees;
        this.ruins = ruins;
        this.greatChance = greatChance;
        this.ruinChance = ruinChance;
    }

    // ------------------------------------------------------------------------------------------------- templates

    /**
     * What placing needs to know about a template: its foot, and its outline seen from above, as offsets from the foot:
     * the wood from head height up (widened by {@link #BRANCH_GAP}) and the crown. A ruin's wood and crown are both
     * its footprint, the wood widened.
     */
    static final class Shape {
        final BlockPos pivot;
        final int footY;
        final boolean ruin;
        final double reach;
        final int[] wood, crown;
        private final int minX, minZ, width, depth;
        private final boolean[] woodMap, crownMap;

        Shape(BlockPos pivot, int footY, boolean ruin, boolean[][] woodTop, boolean[][] crownTop) {
            this.pivot = pivot;
            this.footY = footY;
            this.ruin = ruin;
            int depthZ = woodTop.length, widthX = woodTop[0].length;
            boolean[][] widened = new boolean[depthZ + 2 * BRANCH_GAP][widthX + 2 * BRANCH_GAP];
            for (int z = 0; z < depthZ; z++) {
                for (int x = 0; x < widthX; x++) {
                    if (!woodTop[z][x]) {
                        continue;
                    }
                    for (int dz = -BRANCH_GAP; dz <= BRANCH_GAP; dz++) {
                        for (int dx = -BRANCH_GAP + Math.abs(dz); dx <= BRANCH_GAP - Math.abs(dz); dx++) {
                            widened[z + dz + BRANCH_GAP][x + dx + BRANCH_GAP] = true;
                        }
                    }
                }
            }
            this.minX = -BRANCH_GAP - pivot.getX();
            this.minZ = -BRANCH_GAP - pivot.getZ();
            this.width = widthX + 2 * BRANCH_GAP;
            this.depth = depthZ + 2 * BRANCH_GAP;
            this.woodMap = new boolean[width * depth];
            this.crownMap = new boolean[width * depth];
            List<Integer> w = new ArrayList<>(), c = new ArrayList<>();
            double far = 0;
            for (int z = 0; z < depth; z++) {
                for (int x = 0; x < width; x++) {
                    int ox = x + minX, oz = z + minZ;
                    if (widened[z][x]) {
                        woodMap[z * width + x] = true;
                        w.add(pack(ox, oz));
                    }
                    int tz = z - BRANCH_GAP, tx = x - BRANCH_GAP;
                    if (tz >= 0 && tz < depthZ && tx >= 0 && tx < widthX && crownTop[tz][tx]) {
                        crownMap[z * width + x] = true;
                        c.add(pack(ox, oz));
                        far = Math.max(far, Math.hypot(ox, oz));
                    }
                }
            }
            this.wood = w.stream().mapToInt(Integer::intValue).toArray();
            this.crown = c.stream().mapToInt(Integer::intValue).toArray();
            this.reach = far + BRANCH_GAP;
        }

        static int pack(int dx, int dz) {
            return (dx & 0xFFFF) << 16 | (dz & 0xFFFF);
        }

        static int dx(int packed) {
            return (short) (packed >>> 16);
        }

        static int dz(int packed) {
            return (short) packed;
        }

        boolean woodAt(int dx, int dz) {
            int x = dx - minX, z = dz - minZ;
            return x >= 0 && z >= 0 && x < width && z < depth && woodMap[z * width + x];
        }

        boolean crownAt(int dx, int dz) {
            int x = dx - minX, z = dz - minZ;
            return x >= 0 && z >= 0 && x < width && z < depth && crownMap[z * width + x];
        }
    }

    private static final Map<ResourceLocation, Shape> SHAPES = new ConcurrentHashMap<>();

    static Shape shape(StructureTemplateManager manager, ResourceLocation id, boolean ruin) {
        Shape known = SHAPES.get(id);
        if (known != null) {
            return known;
        }
        StructureTemplate template = manager.getOrCreate(id);
        Vec3i size = template.getSize();
        StructurePlaceSettings plain = new StructurePlaceSettings();
        boolean[][] woodTop = new boolean[Math.max(1, size.getZ())][Math.max(1, size.getX())];
        boolean[][] crownTop = new boolean[Math.max(1, size.getZ())][Math.max(1, size.getX())];
        Shape shape;
        if (ruin) {
            for (Block block : RUIN_BLOCKS) {
                for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, plain, block)) {
                    woodTop[info.pos().getZ()][info.pos().getX()] = true;
                    crownTop[info.pos().getZ()][info.pos().getX()] = true;
                }
            }
            shape = new Shape(new BlockPos(size.getX() / 2, 0, size.getZ() / 2), 0, true, woodTop, crownTop);
        } else {
            List<BlockPos> wood = new ArrayList<>();
            for (Block block : List.of(ModBlocks.ROWANWOOD_LOG.get(), ModBlocks.ROWANWOOD_WOOD.get())) {
                for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, plain, block)) {
                    wood.add(info.pos());
                }
            }
            int foot = wood.stream().mapToInt(BlockPos::getY).min().orElse(0);
            double cx = 0, cz = 0;
            int n = 0;
            for (BlockPos p : wood) {
                if (p.getY() <= foot + 2) {
                    cx += p.getX();
                    cz += p.getZ();
                    n++;
                }
                // roots spread over the ground and may touch; what must keep apart is the wood from head height up
                if (p.getY() > foot + 4) {
                    woodTop[p.getZ()][p.getX()] = true;
                    crownTop[p.getZ()][p.getX()] = true;
                }
            }
            for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, plain, ModBlocks.ROWANWOOD_LEAVES.get())) {
                crownTop[info.pos().getZ()][info.pos().getX()] = true;
            }
            BlockPos pivot = n == 0 ? new BlockPos(size.getX() / 2, foot, size.getZ() / 2)
                    : new BlockPos((int) Math.round(cx / n), foot, (int) Math.round(cz / n));
            shape = new Shape(pivot, foot, false, woodTop, crownTop);
        }
        SHAPES.put(id, shape);
        return shape;
    }

    /** Every block a ruin template can hold that has a footprint (masonry and moss; vines and leaves do not count). */
    private static final List<Block> RUIN_BLOCKS = List.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
            Blocks.CHISELED_STONE_BRICKS, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE, Blocks.MOSS_BLOCK,
            Blocks.STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_SLAB,
            Blocks.STONE_BRICK_WALL, Blocks.MOSSY_STONE_BRICK_WALL, Blocks.COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS,
            Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL);

    /** A template offset turned the way the piece turns it about its pivot ({@code StructureTemplate.transform}). */
    static int[] turn(int dx, int dz, Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> new int[] {-dz, dx};
            case CLOCKWISE_180 -> new int[] {-dx, -dz};
            case COUNTERCLOCKWISE_90 -> new int[] {dz, -dx};
            default -> new int[] {dx, dz};
        };
    }

    static Rotation inverse(Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> rotation;
        };
    }

    // ---------------------------------------------------------------------------------------------------- planning

    /** What one cell holds. */
    record Plan(ResourceLocation template, Shape shape, int x, int z, Rotation rotation, long priority) {
    }

    private static final Plan EMPTY = new Plan(null, null, 0, 0, Rotation.NONE, 0);
    private static final Map<Long, Plan> PLANS = new ConcurrentHashMap<>();
    private static volatile long plannedSeed;

    private static long key(int i, int j) {
        return ((long) i << 32) ^ (j & 0xFFFFFFFFL);
    }

    private Plan plan(StructureTemplateManager manager, long seed, int i, int j) {
        if (plannedSeed != seed || PLANS.size() > 200_000) {
            PLANS.clear();
            plannedSeed = seed;
        }
        Plan known = PLANS.get(key(i, j));
        if (known != null) {
            return known;
        }
        Plan made = decide(manager, seed, i, j);
        Plan raced = PLANS.putIfAbsent(key(i, j), made);
        return raced != null ? raced : made;
    }

    private Plan decide(StructureTemplateManager manager, long seed, int i, int j) {
        EvergardenWorld world = EvergardenTerrain.world();
        long h = Noise.hash(seed, i, j, 0x47524F56L);
        int x = i * CELL + CELL / 2 + (int) Math.round((Noise.unit(h) - 0.5) * 2 * JITTER);
        int z = j * CELL + CELL / 2 + (int) Math.round((Noise.unit(Noise.hash(seed, i, j, 2)) - 0.5) * 2 * JITTER);
        Column c = new Column();
        boolean isHeart = otherPriority(seed, i, j) == Long.MAX_VALUE;
        if (isHeart) {
            double[] heartAt = world.groveHeart(i * CELL + CELL / 2, j * CELL + CELL / 2);
            x = (int) heartAt[0];
            z = (int) heartAt[1];
        }
        world.sample(x, z, c);
        if (c.biome != EvergardenBiome.EMERALD_GROVE || c.water != Column.WATER_NONE) {
            return EMPTY;
        }
        Rotation rotation = Rotation.values()[(int) (Noise.unit(Noise.hash(seed, i, j, 3)) * 4) & 3];
        long priority = isHeart ? Long.MAX_VALUE : h >>> 1;

        List<ResourceLocation> candidates = new ArrayList<>();
        List<Boolean> isRuin = new ArrayList<>();
        double roll = Noise.unit(Noise.hash(seed, i, j, 4));
        if (isHeart) {
            addShuffled(candidates, isRuin, heart, false, seed, i, j);
        } else {
            if (roll < ruinChance && even(world, x, z)) {
                addShuffled(candidates, isRuin, ruins, true, seed, i, j);
            }
            if (roll < ruinChance + greatChance) {
                addShuffled(candidates, isRuin, great, false, seed, i, j);
            }
            addShuffled(candidates, isRuin, trees, false, seed, i, j);
        }
        for (int k = 0; k < candidates.size(); k++) {
            Shape shape = shape(manager, candidates.get(k), isRuin.get(k));
            if (isHeart || fits(manager, seed, i, j, x, z, shape, rotation, priority)) {
                return new Plan(candidates.get(k), shape, x, z, rotation, priority);
            }
        }
        return EMPTY;
    }

    private static void addShuffled(List<ResourceLocation> out, List<Boolean> kinds, List<ResourceLocation> pool, boolean ruin, long seed, int i, int j) {
        List<ResourceLocation> copy = new ArrayList<>(pool);
        for (int n = copy.size() - 1; n > 0; n--) {
            int m = (int) (Noise.unit(Noise.hash(seed, i * 31 + n, j, 5 + (ruin ? 1 : 0))) * (n + 1));
            ResourceLocation t = copy.get(n);
            copy.set(n, copy.get(m));
            copy.set(m, t);
        }
        for (ResourceLocation id : copy) {
            out.add(id);
            kinds.add(ruin);
        }
    }

    /** Ground calm enough for a ruin around (x, z). */
    private static boolean even(EvergardenWorld world, int x, int z) {
        Column c = new Column();
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int[] d : new int[][] {{0, 0}, {18, 0}, {-18, 0}, {0, 18}, {0, -18}}) {
            world.sample(x + d[0], z + d[1], c);
            if (c.water != Column.WATER_NONE) {
                return false;
            }
            lo = Math.min(lo, c.top);
            hi = Math.max(hi, c.top);
        }
        return hi - lo <= RUIN_UNEVENNESS;
    }

    /** Whether a shape at (x, z) clears every neighbour that outranks this cell. */
    private boolean fits(StructureTemplateManager manager, long seed, int i, int j, int x, int z, Shape shape, Rotation rotation, long priority) {
        for (int dj = -REACH_CELLS; dj <= REACH_CELLS; dj++) {
            for (int di = -REACH_CELLS; di <= REACH_CELLS; di++) {
                if (di == 0 && dj == 0) {
                    continue;
                }
                long other = otherPriority(seed, i + di, j + dj);
                if (other < priority || (other == priority && (di < 0 || (di == 0 && dj < 0)))) {
                    continue; // this cell outranks that one; it will make room
                }
                Plan n = plan(manager, seed, i + di, j + dj);
                if (n == EMPTY) {
                    continue;
                }
                if (Math.hypot(n.x() - x, n.z() - z) >= shape.reach + n.shape().reach) {
                    continue;
                }
                if (!clear(shape, x, z, rotation, n)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** No wood within reach of the neighbour's wood, and at most a fifth of the smaller crown under the other. */
    private static boolean clear(Shape shape, int x, int z, Rotation rotation, Plan other) {
        Shape o = other.shape();
        Rotation back = inverse(other.rotation());
        for (int packed : shape.wood) {
            int[] w = turn(Shape.dx(packed), Shape.dz(packed), rotation);
            int[] local = turn(x + w[0] - other.x(), z + w[1] - other.z(), back);
            if (o.woodAt(local[0], local[1])) {
                return false;
            }
        }
        int shared = 0, limit = (int) (CROWN_SHARE * Math.min(shape.crown.length, o.crown.length));
        for (int packed : shape.crown) {
            int[] w = turn(Shape.dx(packed), Shape.dz(packed), rotation);
            int[] local = turn(x + w[0] - other.x(), z + w[1] - other.z(), back);
            if (o.crownAt(local[0], local[1]) && ++shared > limit) {
                return false;
            }
        }
        return true;
    }

    /** A neighbour's rank, known without planning it. */
    private static long otherPriority(long seed, int i, int j) {
        EvergardenWorld world = EvergardenTerrain.world();
        long h = Noise.hash(seed, i, j, 0x47524F56L);
        int x = i * CELL + CELL / 2, z = j * CELL + CELL / 2;
        double[] heartAt = world.groveHeart(x, z);
        if (heartAt != null && Math.floorDiv((int) heartAt[0], CELL) == i && Math.floorDiv((int) heartAt[1], CELL) == j) {
            return Long.MAX_VALUE;
        }
        return h >>> 1;
    }

    // ----------------------------------------------------------------------------------------------------- placing

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        if (!(context.chunkGenerator() instanceof EvergardenChunkGenerator)) {
            return Optional.empty();
        }
        ChunkPos chunk = context.chunkPos();
        int i = Math.floorDiv(chunk.x, CELL_CHUNKS), j = Math.floorDiv(chunk.z, CELL_CHUNKS);
        if (chunk.x != i * CELL_CHUNKS || chunk.z != j * CELL_CHUNKS) {
            return Optional.empty();
        }
        Plan plan = plan(context.structureTemplateManager(), context.seed(), i, j);
        if (plan == EMPTY) {
            return Optional.empty();
        }
        EvergardenWorld world = EvergardenTerrain.world();
        Column c = new Column();
        world.sample(plan.x(), plan.z(), c);
        int ground = c.top;
        Shape shape = plan.shape();
        if (shape.ruin) {
            ground = Integer.MAX_VALUE;
            int r = (int) Math.min(30, shape.reach * 0.6);
            for (int[] d : new int[][] {{0, 0}, {r, 0}, {-r, 0}, {0, r}, {0, -r}}) {
                world.sample(plan.x() + d[0], plan.z() + d[1], c);
                ground = Math.min(ground, c.top);
            }
        }
        // a tree's lowest layer of wood is sunk one block; a ruin's two foundation courses go under the ground, so
        // its old floor lies on it
        BlockPos pivotWorld = new BlockPos(plan.x(), ground - 1, plan.z());
        BlockPos templatePos = pivotWorld.subtract(new BlockPos(shape.pivot.getX(), shape.footY, shape.pivot.getZ()));
        BlockPos pivot = new BlockPos(shape.pivot.getX(), shape.footY, shape.pivot.getZ());
        return Optional.of(new Structure.GenerationStub(pivotWorld, builder -> builder.addPiece(new EmeraldGrovePiece(
                context.structureTemplateManager(), plan.template(), templatePos, plan.rotation(), pivot, shape.ruin))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.EMERALD_GROVE.get();
    }
}
