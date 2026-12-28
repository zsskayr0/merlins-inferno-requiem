package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.item.wyvern.CharmItem;
import dev.zsskayr.merlins_inferno.item.wyvern.EmberFlaskItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A furnace burning an Ember Flask cooks faster, the hotter the flask. */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class CharmFurnaceMixin {
    @Shadow protected NonNullList<ItemStack> items;
    @Shadow int litTime;
    @Shadow int cookingProgress;
    @Shadow int cookingTotalTime;

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void merlins_inferno$fans(Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity furnace, CallbackInfo told) {
        CharmFurnaceMixin one = (CharmFurnaceMixin) (Object) furnace;
        ItemStack fuel = one.items.get(1);
        if (one.litTime <= 0 || one.cookingProgress <= 0 || !(fuel.getItem() instanceof EmberFlaskItem) || !CharmItem.tempered(fuel)) return;
        // once more each tick, up to thrice, short of done: the furnace finishes it itself
        one.cookingProgress = Math.min(one.cookingProgress + 1 + EmberFlaskItem.stage(fuel) / 2, one.cookingTotalTime - 1);
    }
}
