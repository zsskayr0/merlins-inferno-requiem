package dev.zsskayr.merlins_inferno.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Armor for a creature's BODY slot. Like horse armor it has no durability; unlike it, only the species it was made for
 * accepts it (see {@link CreatureArmor}).
 */
public class CreatureArmorItem extends Item implements Equipable {
    private final CreatureArmor armor;

    public CreatureArmorItem(CreatureArmor armor, Properties properties) {
        super(properties.stacksTo(1).fireResistant().attributes(armor.modifiers()));
        this.armor = armor;
    }

    public CreatureArmor armor() { return armor; }

    public boolean fits(Entity creature) { return armor.fits(creature); }

    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.BODY; }

    @Override public Holder<SoundEvent> getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }

    /** Read from the stack, so the numbers shown are always the numbers applied. */
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.merlins_inferno.equipment." + armor.species())
                .withStyle(ChatFormatting.GRAY));
        for (var entry : stack.getAttributeModifiers().modifiers()) {
            double amount = entry.modifier().amount();
            // Knockback resistance is a 0-1 share; the rest are points.
            String value = entry.attribute().is(Attributes.KNOCKBACK_RESISTANCE)
                    ? number(amount * 100) + "%" : number(amount);
            tooltip.add(Component.translatable("tooltip.merlins_inferno.equipment.stat",
                    Component.translatable(entry.attribute().value().getDescriptionId()), value)
                    .withStyle(ChatFormatting.BLUE));
        }
    }

    private static String number(double amount) {
        return (amount > 0 ? "+" : "") + ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(amount);
    }
}
