package dev.zsskayr.merlins_inferno.worldgen.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.GiantTree;

/**
 * Places one {@link GiantTree}. The tree spans several chunks, so each chunk rebuilds the same shape from the saved
 * kind and seed and sets only the blocks inside its own box. Logs push through whatever is in the way; leaves only
 * fill air and plants, and are persistent so the far ends of the crown never decay.
 */
public class GiantTreePiece extends StructurePiece {
    private final GiantTree.Kind kind;
    private final long seed;
    private final BlockPos foot;
    /** The last tree built, shared by the chunks of one tree as they generate one after another. */
    private static volatile Built lastBuilt;

    private record Built(GiantTree.Kind kind, long seed, GiantTree tree) {
    }

    public GiantTreePiece(GiantTree.Kind kind, long seed, BlockPos foot) {
        super(ModStructurePieceTypes.GIANT_TREE.get(), 0, box(kind, foot));
        this.kind = kind;
        this.seed = seed;
        this.foot = foot;
    }

    public GiantTreePiece(CompoundTag tag) {
        super(ModStructurePieceTypes.GIANT_TREE.get(), tag);
        this.kind = GiantTree.Kind.valueOf(tag.getString("Kind"));
        this.seed = tag.getLong("Seed");
        this.foot = new BlockPos(tag.getInt("FootX"), tag.getInt("FootY"), tag.getInt("FootZ"));
    }

    private static BoundingBox box(GiantTree.Kind kind, BlockPos foot) {
        int reach = kind.reach();
        return new BoundingBox(foot.getX() - reach, foot.getY() - GiantTree.ROOT_DEPTH, foot.getZ() - reach,
                foot.getX() + reach, foot.getY() + kind.maxHeight(), foot.getZ() + reach);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Kind", kind.name());
        tag.putLong("Seed", seed);
        tag.putInt("FootX", foot.getX());
        tag.putInt("FootY", foot.getY());
        tag.putInt("FootZ", foot.getZ());
    }

    private GiantTree tree() {
        Built built = lastBuilt;
        if (built == null || built.kind != kind || built.seed != seed) {
            built = new Built(kind, seed, new GiantTree(kind, seed));
            lastBuilt = built;
        }
        return built.tree;
    }

    private Block logBlock() {
        return switch (kind) {
            case OAK -> Blocks.OAK_LOG;
            case DARK_OAK -> Blocks.DARK_OAK_LOG;
            case SPRUCE -> Blocks.SPRUCE_LOG;
            case ASHWOOD -> ModBlocks.ASHWOOD_LOG.get();
            case BIRCH -> Blocks.BIRCH_LOG;
        };
    }

    private Block leavesBlock() {
        return switch (kind) {
            case OAK -> Blocks.OAK_LEAVES;
            case DARK_OAK -> Blocks.DARK_OAK_LEAVES;
            case SPRUCE -> Blocks.SPRUCE_LEAVES;
            case ASHWOOD -> ModBlocks.ASHWOOD_LEAVES.get();
            case BIRCH -> Blocks.BIRCH_LEAVES;
        };
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
        GiantTree tree = tree();
        BlockState leaves = leavesBlock().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState[] logs = {
                null,
                logBlock().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y),
                logBlock().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                logBlock().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z)};
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < tree.positions.length; i++) {
            int packed = tree.positions[i];
            cursor.set(foot.getX() + GiantTree.x(packed), foot.getY() + GiantTree.y(packed), foot.getZ() + GiantTree.z(packed));
            if (!box.isInside(cursor) || level.isOutsideBuildHeight(cursor)) {
                continue;
            }
            BlockState there = level.getBlockState(cursor);
            if (tree.kinds[i] == GiantTree.LEAVES) {
                if (there.isAir() || there.canBeReplaced() || there.is(BlockTags.LEAVES)) {
                    level.setBlock(cursor, leaves, Block.UPDATE_CLIENTS);
                }
            } else if (!there.is(Blocks.BEDROCK) && there.getFluidState().isEmpty()) {
                level.setBlock(cursor, logs[tree.kinds[i]], Block.UPDATE_CLIENTS);
            }
        }
    }
}
