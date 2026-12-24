package dev.zsskayr.merlins_inferno.block.flora;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * One item for a whole family. Like a painting, a fresh one becomes any of its plants that fit the place; one picked from the world,
 * by hand or with the middle button, carries its species and stays that plant.
 */
public class FloraItem extends BlockItem {
    private final List<Block> blocks;

    /** @param blocks the blocks of the family, the one that names it first */
    public FloraItem(Properties properties, Block... blocks) {
        super(blocks[0], properties);
        this.blocks = List.of(blocks);
    }

    /** The plant this stack is bound to, or null for any of the family. */
    @Nullable
    public FloraSpecies species(ItemStack stack) {
        BlockItemStateProperties bound = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        for (Block block : blocks) {
            FloraSpecies species = bound.get(((FloraFamily) block).species());
            if (species != null) return species;
        }
        return null;
    }

    /** 0 for any plant, then the species of the family in order, in eighths: what the item model asks. */
    public float modelIndex(ItemStack stack) {
        FloraSpecies species = species(stack);
        if (species == null) return 0;
        int before = 0;
        for (Block block : blocks) {
            for (FloraSpecies other : ((FloraFamily) block).species().getPossibleValues()) if (other.ordinal() < species.ordinal()) before++;
        }
        return (before + 1) / 8F;
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide || species(context.getItemInHand()) != null) return super.place(context);
        // The server draws the plant. Drawing here as well would show another one for a moment.
        BlockPlaceContext place = context.canPlace() ? updatePlacementContext(context) : null;
        BlockState state = place == null ? null : getPlacementState(place);
        if (state == null) return InteractionResult.FAIL;
        BlockPos pos = place.getClickedPos();
        SoundType sound = state.getSoundType(level, pos, context.getPlayer());
        level.playSound(context.getPlayer(), pos, getPlaceSound(state, level, pos, context.getPlayer()), SoundSource.BLOCKS,
                (sound.getVolume() + 1) / 2, sound.getPitch() * .8F);
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        FloraSpecies bound = species(context.getItemInHand());
        List<BlockState> fitting = new ArrayList<>();
        for (Block block : blocks) {
            BlockState state = block.getStateForPlacement(context);
            if (state == null || !canPlace(context, state)) continue;
            FloraFamily family = (FloraFamily) block;
            for (FloraSpecies species : family.species().getPossibleValues()) {
                if (bound == null || bound == species) fitting.add(family.withSpecies(state, species));
            }
        }
        return fitting.isEmpty() ? null : Util.getRandom(fitting, context.getLevel().random);
    }

    /** Clears the block of the upper half first, as vanilla's item for tall plants does. */
    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (state.hasProperty(DoublePlantBlock.HALF)) {
            BlockPos above = context.getClickedPos().above();
            Level level = context.getLevel();
            level.setBlock(above, (level.isWaterAt(above) ? Blocks.WATER : Blocks.AIR).defaultBlockState(), 27);
        }
        return super.placeBlock(context, state);
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        FloraSpecies species = species(stack);
        return species == null ? getDescriptionId() : getDescriptionId() + "." + species.getSerializedName();
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockToItem, Item item) {
        super.registerBlocks(blockToItem, item);
        for (Block block : blocks) blockToItem.put(block, item);
    }
}
