package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import dev.zsskayr.merlins_inferno.worldgen.feature.YmirTouchedProcessor;

/**
 * One tree or ruin of the Emerald Grove (see {@link EmeraldGroveStructure}), turned about its foot. After the template
 * is pasted the piece fills under a ruin's foundation courses left hanging on a slope with masonry; a tree's roots stay
 * as they are, with only the plants under them turned to dirt (never soil heaped into the air or the water).
 */
public class EmeraldGrovePiece extends TemplateStructurePiece {
    private static final int FILL_DEPTH = 10;
    private static final List<Block> MASONRY = List.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
            Blocks.CHISELED_STONE_BRICKS, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE);

    private final Rotation rotation;
    private final BlockPos pivot;
    private final boolean ruin;

    public EmeraldGrovePiece(StructureTemplateManager manager, ResourceLocation template, BlockPos pos, Rotation rotation, BlockPos pivot, boolean ruin) {
        super(ModStructurePieceTypes.EMERALD_GROVE.get(), 0, manager, template, template.toString(), settings(rotation, pivot, ruin), pos);
        this.rotation = rotation;
        this.pivot = pivot;
        this.ruin = ruin;
    }

    public EmeraldGrovePiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructurePieceTypes.EMERALD_GROVE.get(), tag, manager,
                location -> settings(Rotation.valueOf(tag.getString("Rot")), new BlockPos(tag.getInt("PX"), tag.getInt("PY"), tag.getInt("PZ")), tag.getBoolean("Ruin")));
        this.rotation = Rotation.valueOf(tag.getString("Rot"));
        this.pivot = new BlockPos(tag.getInt("PX"), tag.getInt("PY"), tag.getInt("PZ"));
        this.ruin = tag.getBoolean("Ruin");
    }

    /** Share of a tree's trunk blocks that become Ymir-Touched Log/Wood. */
    public static final float YMIR_TOUCHED_CHANCE = 0.03F;

    private static StructurePlaceSettings settings(Rotation rotation, BlockPos pivot, boolean ruin) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(pivot)
                .setIgnoreEntities(true).addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        if (!ruin) {
            settings.addProcessor(new YmirTouchedProcessor(YMIR_TOUCHED_CHANCE));
        }
        return settings;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", rotation.name());
        tag.putInt("PX", pivot.getX());
        tag.putInt("PY", pivot.getY());
        tag.putInt("PZ", pivot.getZ());
        tag.putBoolean("Ruin", ruin);
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        // no data markers in these templates
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
        super.postProcess(level, structureManager, generator, random, box, chunkPos, pos);
        int lowest = this.templatePosition.getY() + (ruin ? 2 : this.pivot.getY() + 3);
        List<Block> footing = ruin ? MASONRY : List.of(ModBlocks.ROWANWOOD_LOG.get(), ModBlocks.ROWANWOOD_WOOD.get());
        BlockState fill = ruin ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (Block block : footing) {
            for (StructureTemplate.StructureBlockInfo info : this.template.filterBlocks(this.templatePosition, this.placeSettings, block)) {
                BlockPos at = info.pos();
                if (at.getY() > lowest || !box.isInside(at)) {
                    continue;
                }
                for (int dy = 1; dy <= FILL_DEPTH; dy++) {
                    cursor.set(at.getX(), at.getY() - dy, at.getZ());
                    BlockState below = level.getBlockState(cursor);
                    if (!below.canBeReplaced() && below.getFluidState().isEmpty()) {
                        break;
                    }
                    // a tree's roots are its own: no soil is heaped under them into the air or the water, only the
                    // plants they come down on give way to dirt
                    if (!ruin && (below.isAir() || !below.getFluidState().isEmpty())) {
                        break;
                    }
                    level.setBlock(cursor, fill, Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
