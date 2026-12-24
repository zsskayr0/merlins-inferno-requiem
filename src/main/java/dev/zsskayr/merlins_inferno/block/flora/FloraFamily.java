package dev.zsskayr.merlins_inferno.block.flora;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A block that is one of several plants. */
public interface FloraFamily {
    /**
     * Its plants. Asked for while the block is still being built, so it must be a constant. A block of a single plant leaves it out of
     * its states, since the game takes no property with one value: read and set it through the two methods below.
     */
    EnumProperty<FloraSpecies> species();

    default FloraSpecies speciesOf(BlockState state) {
        return state.hasProperty(species()) ? state.getValue(species()) : species().getPossibleValues().iterator().next();
    }

    default BlockState withSpecies(BlockState state, FloraSpecies plant) {
        return state.trySetValue(species(), plant);
    }

    /** The item of this very plant, the same that its loot table gives. */
    default ItemStack stackOf(BlockState state) {
        ItemStack stack = new ItemStack(state.getBlock());
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(species(), speciesOf(state)));
        return stack;
    }
}
