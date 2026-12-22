package dev.zsskayr.merlins_inferno.worldgen.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import dev.zsskayr.merlins_inferno.portal.OblivionDimension;
import dev.zsskayr.merlins_inferno.portal.OblivionPortals;
import dev.zsskayr.merlins_inferno.portal.OblivionSwords;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;

/**
 * The sword of {@link OblivionSwordStructure}: the {@code oblivion_sword} template, with the ground under its footprint filled in
 * as travel does it. Its opening is lit later, on the server thread ({@link OblivionSwords#queue}), and it carries where the island
 * it answers to stands in the Nether.
 */
public class OblivionSwordPiece extends TemplateStructurePiece {
    /** How far under the footprint a gap (rift edge, cave roof) is filled to stand the sword on solid ground. */
    private static final int FILL_DEPTH = 24;

    private final BlockPos nether;
    private final BlockPos exit;

    public OblivionSwordPiece(StructureTemplateManager templateManager, BlockPos pos, BlockPos nether, BlockPos exit) {
        super(ModStructurePieceTypes.OBLIVION_SWORD.get(), 0, templateManager, OblivionDimension.SWORD_TEMPLATE,
                OblivionDimension.SWORD_TEMPLATE.toString(), makeSettings(), pos);
        this.nether = nether;
        this.exit = exit;
    }

    public OblivionSwordPiece(StructureTemplateManager templateManager, CompoundTag tag) {
        super(ModStructurePieceTypes.OBLIVION_SWORD.get(), tag, templateManager, location -> makeSettings());
        this.nether = BlockPos.of(tag.getLong("Nether"));
        this.exit = BlockPos.of(tag.getLong("Exit"));
    }

    private static StructurePlaceSettings makeSettings() {
        return new StructurePlaceSettings().setIgnoreEntities(true);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putLong("Nether", this.nether.asLong());
        tag.putLong("Exit", this.exit.asLong());
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        // No data markers in this template.
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
        BlockPos origin = this.templatePosition;
        BlockPos.MutableBlockPos under = new BlockPos.MutableBlockPos();
        for (int x = 0; x < OblivionSwords.SWORD_WIDTH; x++) {
            for (int z = 0; z < OblivionSwords.SWORD_DEPTH; z++) {
                for (int dy = 1; dy <= FILL_DEPTH; dy++) {
                    under.set(origin.getX() + x, origin.getY() - dy, origin.getZ() + z);
                    if (!chunkBox.isInside(under) || !level.getBlockState(under).canBeReplaced()) {
                        break;
                    }
                    level.setBlock(under, Blocks.BLACKSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        super.postProcess(level, structureManager, generator, random, chunkBox, chunkPos, pos);
        OblivionSwords.queue(new OblivionPortals.Link(origin.offset(4, 1, 1), this.nether, this.exit));
    }
}
