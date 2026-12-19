package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * What stands over a dungeon (a graveyard): one template laid on the ground, blended into the land around it.
 * <ul>
 * <li>Inside the footprint, ground and plants above the surface layer are cleared. Trees stay (the structure is placed after
 * the vegetation) and only give way where the template puts a block: the template's own air above the surface cuts nothing.</li>
 * <li>Around it, over about {@value #BLEND} blocks along a wandering contour, the terrain is eased from the graveyard's level back
 * to its own with a smooth curve: higher ground is shaved, lower ground is built up, a column holding a trunk is left alone.</li>
 * <li>Under it, the earth is packed down to the terrain so it never floats over a dip.</li>
 * </ul>
 */
public class DungeonSurfacePiece extends TemplateStructurePiece {
    private static final int MAX_FOUNDATION = 12;
    static final int BLEND = 12;
    /** How far the blend's contour wanders in and out, so the eased ground keeps no straight edge or square corner. */
    private static final double WOBBLE = 4;
    private static final int CLEAR_ABOVE = 40;
    private final int surfaceY;

    public DungeonSurfacePiece(StructureTemplateManager manager, ResourceLocation template, BlockPos origin, Rotation rotation, int surfaceY) {
        super(ModStructurePieceTypes.DUNGEON_SURFACE.get(), 0, manager, template, template.toString(), settings(rotation, surfaceY), origin);
        this.surfaceY = surfaceY;
    }

    public DungeonSurfacePiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructurePieceTypes.DUNGEON_SURFACE.get(), tag, manager,
                id -> settings(Rotation.valueOf(tag.getString("Rot")), tag.getInt("SurfaceY")));
        this.surfaceY = tag.getInt("SurfaceY");
    }

    private static StructurePlaceSettings settings(Rotation rotation, int surfaceY) {
        return DungeonRoomPiece.settings(rotation).addProcessor(new AirAbove(surfaceY));
    }

    /** Drops the template's air above the surface layer: below it (crypts, caches) air still carves, above it nothing is cut. */
    private static final class AirAbove extends StructureProcessor {
        private final int surfaceY;

        AirAbove(int surfaceY) {
            this.surfaceY = surfaceY;
        }

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos, StructureTemplate.StructureBlockInfo original,
                                                                 StructureTemplate.StructureBlockInfo placed, StructurePlaceSettings settings) {
            return placed.state().isAir() && placed.pos().getY() > surfaceY ? null : placed;
        }

        @Override
        protected StructureProcessorType<?> getType() {
            return StructureProcessorType.BLOCK_IGNORE;   // code-only processor, never serialized
        }
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.putInt("SurfaceY", surfaceY);
    }

    /** The footprint grown by the blending ring, so the chunks around the graveyard get eased too. */
    @Override
    public BoundingBox getBoundingBox() {
        BoundingBox b = template.getBoundingBox(placeSettings, templatePosition);
        int r = BLEND + (int) WOBBLE;
        return new BoundingBox(b.minX() - r, Math.min(b.minY(), surfaceY - 2 * BLEND) - MAX_FOUNDATION, b.minZ() - r,
                b.maxX() + r, Math.max(b.maxY(), surfaceY + CLEAR_ABOVE), b.maxZ() + r);
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        DungeonRoomPiece.restoreUnder(name, pos, level, box, placeSettings.getRotation());
    }

    /** Ground the blending may shave or build: earth, stone, sand, mud and what grows loose on them. */
    private static boolean natural(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY)
                || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD) || s.is(Blocks.SNOW) || s.is(BlockTags.REPLACEABLE_BY_TREES)
                || s.is(ModBlocks.MIRE_SOIL.get()) || s.is(ModBlocks.QUICKSILT.get()) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS);
    }

    private static boolean ground(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.is(BlockTags.REPLACEABLE_BY_TREES) && !s.is(BlockTags.FLOWERS)
                && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random, BoundingBox box,
                            ChunkPos chunkPos, BlockPos pos) {
        BoundingBox foot = template.getBoundingBox(placeSettings, templatePosition);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int r = BLEND + (int) WOBBLE;
        int x0 = Math.max(foot.minX() - r, box.minX()), x1 = Math.min(foot.maxX() + r, box.maxX());
        int z0 = Math.max(foot.minZ() - r, box.minZ()), z1 = Math.min(foot.maxZ() + r, box.maxZ());
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int dx = Math.max(0, Math.max(foot.minX() - x, x - foot.maxX()));
                int dz = Math.max(0, Math.max(foot.minZ() - z, z - foot.maxZ()));
                if (dx == 0 && dz == 0) {
                    // a tree standing in the heart of the graveyard is taken out whole; those near the edge stay and lean over it
                    int inset = Math.min(Math.min(x - foot.minX(), foot.maxX() - x), Math.min(z - foot.minZ(), foot.maxZ() - z));
                    if (inset >= CORE_INSET) {
                        for (int y = surfaceY - 1; y <= surfaceY + 3; y++) {
                            m.set(x, y, z);
                            if (level.getBlockState(m).is(BlockTags.LOGS)) {
                                fell(level, m.immutable(), box);
                                break;
                            }
                        }
                    }
                    // inside: ground and plants above the surface layer go
                    for (int y = surfaceY + 1; y <= surfaceY + CLEAR_ABOVE; y++) {
                        m.set(x, y, z);
                        if (natural(level.getBlockState(m))) {
                            level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                    continue;
                }
                double dist = Math.sqrt((double) dx * dx + (double) dz * dz) + (noise(x, z) - 0.5) * 2 * WOBBLE;
                double t = Math.max(0, Math.min(1, dist / BLEND));
                ease(level, m, x, z, t * t * (3 - 2 * t));
            }
        }
        super.postProcess(level, structureManager, generator, random, box, chunkPos, pos);
        // packed earth under the footprint
        for (int x = Math.max(foot.minX(), box.minX()); x <= Math.min(foot.maxX(), box.maxX()); x++) {
            for (int z = Math.max(foot.minZ(), box.minZ()); z <= Math.min(foot.maxZ(), box.maxZ()); z++) {
                for (int i = 1; i <= MAX_FOUNDATION; i++) {
                    m.set(x, foot.minY() - i, z);
                    BlockState s = level.getBlockState(m);
                    if (!s.isAir() && !s.canBeReplaced() && s.getFluidState().isEmpty()) {
                        break;
                    }
                    level.setBlock(m, (i == 1 ? Blocks.DIRT : Blocks.MUD).defaultBlockState(), 2);
                }
            }
        }
    }

    /** Trees whose trunk stands at least this far inside the footprint are felled. */
    private static final int CORE_INSET = 4;
    private static final int FELL_LIMIT = 6000;

    private static boolean tree(BlockState s) {
        return s.is(BlockTags.LOGS) || (s.is(BlockTags.LEAVES) && !s.getOptionalValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT).orElse(false))
                || s.is(Blocks.VINE) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.MANGROVE_PROPAGULE)
                || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.HANGING_ROOTS);
    }

    /**
     * Takes out the whole tree a trunk block belongs to: logs, its own (non-persistent) leaves, vines and roots connected to it,
     * as far as this chunk and its neighbours (what world generation may write here).
     */
    private void fell(WorldGenLevel level, BlockPos start, BoundingBox chunk) {
        BoundingBox reach = new BoundingBox(chunk.minX() - 16, level.getMinBuildHeight(), chunk.minZ() - 16, chunk.maxX() + 16,
                level.getMaxBuildHeight(), chunk.maxZ() + 16);
        // a node is a block plus how far it is from the felled wood through foliage: leaves never lead back into another
        // tree's wood, and foliage is followed at most 6 blocks out, so a neighbour whose canopy touches is spared
        java.util.ArrayDeque<long[]> queue = new java.util.ArrayDeque<>();
        java.util.HashSet<BlockPos> seen = new java.util.HashSet<>();
        queue.add(new long[]{start.asLong(), 0});
        seen.add(start);
        int n = 0;
        while (!queue.isEmpty() && n < FELL_LIMIT) {
            long[] node = queue.poll();
            BlockPos p = BlockPos.of(node[0]);
            BlockState s = level.getBlockState(p);
            boolean wood = s.is(BlockTags.LOGS) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MUDDY_MANGROVE_ROOTS);
            if (!tree(s) || (wood && node[1] > 0)) {
                continue;
            }
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            n++;
            long depth = wood ? 0 : node[1] + 1;
            if (depth > 6) {
                continue;
            }
            for (int ox = -1; ox <= 1; ox++) {
                for (int oy = -1; oy <= 1; oy++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        BlockPos q = p.offset(ox, oy, oz);
                        if (q.getY() < surfaceY - 2 || !reach.isInside(q) || seen.contains(q)) {
                            continue;
                        }
                        BlockState qs = level.getBlockState(q);
                        boolean qWood = qs.is(BlockTags.LOGS) || qs.is(Blocks.MANGROVE_ROOTS) || qs.is(Blocks.MUDDY_MANGROVE_ROOTS);
                        if (qWood && !wood) {
                            continue;              // foliage never leads into wood (it may be a neighbour's); left unmarked for its own trunk
                        }
                        seen.add(q);
                        if (qWood) {
                            queue.addFirst(new long[]{q.asLong(), 0});
                        } else {
                            queue.add(new long[]{q.asLong(), depth});
                        }
                    }
                }
            }
        }
    }

    /** Smooth value noise in [0, 1) on a 6-block lattice, stable per world position. */
    private double noise(int x, int z) {
        double fx = x / 6.0, fz = z / 6.0;
        int ix = (int) Math.floor(fx), iz = (int) Math.floor(fz);
        double ax = fx - ix, az = fz - iz;
        ax = ax * ax * (3 - 2 * ax);
        az = az * az * (3 - 2 * az);
        long s = templatePosition.asLong();
        double a = Masonry.roll(s, new BlockPos(ix, 0, iz), 41), b = Masonry.roll(s, new BlockPos(ix + 1, 0, iz), 41);
        double c = Masonry.roll(s, new BlockPos(ix, 0, iz + 1), 41), e = Masonry.roll(s, new BlockPos(ix + 1, 0, iz + 1), 41);
        return (a * (1 - ax) + b * ax) * (1 - az) + (c * (1 - ax) + e * ax) * az;
    }

    /**
     * One column of the ring: its ground moves from its own height toward the graveyard's ({@code t} = 0 at the edge, 1 where the
     * land is left as it was). Shaved or built-up ground is topped with grass; a column with a trunk standing on it is kept.
     */
    private void ease(WorldGenLevel level, BlockPos.MutableBlockPos m, int x, int z, double t) {
        if (t >= 1) {
            return;
        }
        // worldgen chunks carry the _WG heightmaps; a piece laid in a live level (the spawn Covenant shrine) has only the final ones
        Heightmap.Types surface = level instanceof net.minecraft.server.level.ServerLevel ? Heightmap.Types.WORLD_SURFACE : Heightmap.Types.WORLD_SURFACE_WG;
        int g = level.getHeight(surface, x, z) - 1;
        while (g > surfaceY - 2 * BLEND && !ground(level.getBlockState(m.set(x, g, z)))) {
            g--;
        }
        if (level.getBlockState(m.set(x, g + 1, z)).is(BlockTags.LOGS)) {
            return;
        }
        int target = (int) Math.round(surfaceY + (g - surfaceY) * t);
        if (g > target) {
            for (int y = g; y > target; y--) {
                m.set(x, y, z);
                if (natural(level.getBlockState(m))) {
                    level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            for (int y = target + 1; y <= target + 2; y++) {
                m.set(x, y, z);
                BlockState s = level.getBlockState(m);
                if (s.is(BlockTags.REPLACEABLE_BY_TREES) || s.is(BlockTags.FLOWERS)) {
                    level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            m.set(x, target, z);
            if (level.getBlockState(m).is(BlockTags.DIRT)) {
                level.setBlock(m, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        } else if (g < target) {
            for (int y = g + 1; y <= target; y++) {
                m.set(x, y, z);
                BlockState s = level.getBlockState(m);
                if (s.isAir() || s.canBeReplaced()) {
                    level.setBlock(m, (y == target ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
                }
            }
        }
    }
}
