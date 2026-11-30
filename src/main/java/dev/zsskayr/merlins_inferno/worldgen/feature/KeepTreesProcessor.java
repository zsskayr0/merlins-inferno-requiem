package dev.zsskayr.merlins_inferno.worldgen.feature;

import com.mojang.serialization.MapCodec;

import dev.zsskayr.merlins_inferno.registry.ModStructureProcessorTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Lets a pasted tree weave into the trees already standing instead of cutting through them: wherever the world already
 * holds wood, leaves or a vine, the template's block is left out and the standing tree keeps its own. Masonry already
 * standing (a graveyard's stones, a mausoleum) is kept the same way.
 */
public class KeepTreesProcessor extends StructureProcessor {
    public static final KeepTreesProcessor INSTANCE = new KeepTreesProcessor();
    public static final MapCodec<KeepTreesProcessor> CODEC = MapCodec.unit(() -> INSTANCE);

    @Override
    public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos,
            StructureTemplate.StructureBlockInfo blockInfo, StructureTemplate.StructureBlockInfo relativeBlockInfo,
            StructurePlaceSettings settings) {
        BlockState standing = level.getBlockState(relativeBlockInfo.pos());
        if (standing.is(BlockTags.LOGS) || standing.is(BlockTags.LEAVES) || standing.is(Blocks.VINE) || built(standing)) {
            return null;
        }
        return relativeBlockInfo;
    }

    /** Masonry and fittings of a structure already standing there (a graveyard, a mausoleum): kept as well. */
    private static boolean built(BlockState state) {
        return state.is(BlockTags.WALLS) || state.is(BlockTags.STAIRS) || state.is(BlockTags.SLABS) || state.is(BlockTags.STONE_BRICKS)
                || state.is(Blocks.IRON_BARS) || state.is(Blocks.CHEST) || state.is(Blocks.COBWEB) || state.is(Blocks.CHISELED_STONE_BRICKS)
                || state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.COBBLESTONE);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureProcessorTypes.KEEP_TREES.get();
    }
}
