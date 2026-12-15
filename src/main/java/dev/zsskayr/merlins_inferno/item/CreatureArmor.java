package dev.zsskayr.merlins_inferno.item;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Every creature armor in one table: tune the numbers here. A set covers the whole creature, adds to its own hide and
 * never touches movement, stamina or health.
 */
public enum CreatureArmor {
    DEMONBLOOD_HYDE("hyde", "demonblood", 8, 2, 0),
    EBONY_HYDE("hyde", "ebony", 12, 4, .10);

    /** One id for all sets: swapping one for another replaces the modifier instead of stacking a second one. */
    public static final ResourceLocation MODIFIER = id("creature_armor");

    private final String species;
    private final String material;
    private final double armor, toughness, knockbackResistance;

    CreatureArmor(String species, String material, double armor, double toughness, double knockbackResistance) {
        this.species = species;
        this.material = material;
        this.armor = armor;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    public String species() { return species; }
    public String material() { return material; }
    public double armor() { return armor; }
    public double toughness() { return toughness; }
    public double knockbackResistance() { return knockbackResistance; }

    public boolean fits(Entity creature) {
        return id(species).equals(BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType()));
    }

    /** Vanilla applies these while the stack sits in the BODY slot, and takes them away when it leaves. */
    public ItemAttributeModifiers modifiers() {
        var builder = ItemAttributeModifiers.builder();
        add(builder, Attributes.ARMOR, armor);
        add(builder, Attributes.ARMOR_TOUGHNESS, toughness);
        add(builder, Attributes.KNOCKBACK_RESISTANCE, knockbackResistance);
        // The item writes its own tooltip lines from the same component.
        return builder.build().withTooltip(false);
    }

    private static void add(ItemAttributeModifiers.Builder builder, Holder<Attribute> attribute, double amount) {
        if (amount != 0) builder.add(attribute,
                new AttributeModifier(MODIFIER, amount, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.BODY);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }
}
