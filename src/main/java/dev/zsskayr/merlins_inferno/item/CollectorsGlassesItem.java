package dev.zsskayr.merlins_inferno.item;

import dev.zsskayr.merlins_inferno.compat.OptionalCurios;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Worn in place of a helmet or in the Curios head slot, they read everything in the blood of any mount, for as long as they are worn. They do not wear out. */
public final class CollectorsGlassesItem extends Item implements Equipable {
    public CollectorsGlassesItem(Properties properties) { super(properties); }

    public static boolean worn(LivingEntity by) {
        if (by.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof CollectorsGlassesItem) return true;
        for (ItemStack stack : OptionalCurios.equipped(by)) if (stack.getItem() instanceof CollectorsGlassesItem) return true;
        return false;
    }

    /** Whether they are to be seen on that one: not when they are hidden with the eye of their Curios slot. */
    public static ItemStack visible(LivingEntity on) {
        ItemStack head = on.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof CollectorsGlassesItem) return head;
        for (ItemStack stack : OptionalCurios.visible(on)) if (stack.getItem() instanceof CollectorsGlassesItem) return stack;
        return ItemStack.EMPTY;
    }

    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }
    @Override public Holder<SoundEvent> getEquipSound() { return ModSounds.GLASSES_EQUIP; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) { return swapWithEquipmentSlot(this, level, player, hand); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
