package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A wyvern's egg under the arm of whoever carries it. It stays in a hand or it falls: see {@link EggCarrying}. */
public class WyvernEggItem extends BlockItem {
    public WyvernEggItem(WyvernEggBlock block, Properties properties) { super(block, properties); }
    public WyvernSpecies species() { return ((WyvernEggBlock) getBlock()).species; }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        // one that comes from nowhere is as any other of the wild
        if (!level.isClientSide && !stack.has(NestContent.EGG_DATA.get())) stack.set(NestContent.EGG_DATA.get(), EggData.wild(species(), level.random));
    }
    @Override public boolean canFitInsideContainerItems() { return false; }
    @Override public boolean hasCustomEntity(ItemStack stack) { return true; }
    /** Thrown or let go of, it is no loose item: it falls, and plants itself where it lands. */
    @Override public Entity createEntity(Level level, Entity from, ItemStack stack) {
        LooseEgg egg = LooseEgg.at(level, from.position(), stack.copy());
        egg.setDeltaMovement(from.getDeltaMovement());
        return egg;
    }
}
