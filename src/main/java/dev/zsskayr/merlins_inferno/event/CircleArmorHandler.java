package dev.zsskayr.merlins_inferno.event;

import net.minecraft.core.Holder;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.zsskayr.merlins_inferno.registry.ModArmorMaterials;

/**
 * What Circle 2's armor is worth past the game's ceiling of 30 armor: each piece cuts a share of what the armor let through, whatever
 * formula worked that out. The ceiling itself is left alone, so nobody else's armor changes. Damage that ignores armor ignores this too.
 */
public final class CircleArmorHandler {
    /** Share of the damage cut by one piece. */
    public static final float LUMINITE_CUT = 0.010F, EBONY_CUT = 0.015F, ELDREN_CUT = 0.020F;

    static float cut(Holder<ArmorMaterial> material) {
        if (material.is(ModArmorMaterials.LUMINITE.getKey())) return LUMINITE_CUT;
        if (material.is(ModArmorMaterials.EBONY.getKey())) return EBONY_CUT;
        if (material.is(ModArmorMaterials.ELDREN.getKey())) return ELDREN_CUT;
        return 0;
    }

    /** The share cut by all they wear, piece by piece: sets may be mixed. */
    public static float worn(LivingEntity wearer) {
        float cut = 0;
        for (ItemStack stack : wearer.getArmorSlots()) if (stack.getItem() instanceof ArmorItem armor) cut += cut(armor.getMaterial());
        return cut;
    }

    /** What the armor takes off a blow, once {@code cut} of the rest is taken off as well. */
    public static float reduction(float damage, float byArmor, float cut) {
        return byArmor + Math.max(0, damage - byArmor) * cut;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) return;
        float cut = worn(event.getEntity());
        if (cut > 0) event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, byArmor) -> reduction(container.getNewDamage(), byArmor, cut));
    }
}
