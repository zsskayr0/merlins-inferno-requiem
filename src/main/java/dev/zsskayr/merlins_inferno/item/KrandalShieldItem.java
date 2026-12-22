package dev.zsskayr.merlins_inferno.item;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.SoulLavaBlock;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * A slab of a Krandal's back on a slab of Blightstone. A shield like any other, and the hide of a thing that lives in Soul
 * Lava: raised, it turns fire and Soul Lava as it turns a blow. See {@code event.KrandalShieldHandler}.
 */
public class KrandalShieldItem extends ShieldItem implements GeoItem {
    /** Ebony's own: a bar of it holds the slab together. */
    public static final int DURABILITY = 10000;

    /** A slab of stone and hide on the arm: this much slower on foot while it is in either hand. The full Ebony set costs .03. */
    public static final double WEIGHT = .04;
    private static final ResourceLocation WEIGHT_ID = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "krandal_shield_weight");

    /** What the item carries: its weight, in whichever hand holds it. */
    public static ItemAttributeModifiers weight() {
        return ItemAttributeModifiers.builder().add(Attributes.MOVEMENT_SPEED,
                new AttributeModifier(WEIGHT_ID, -WEIGHT, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.HAND).build();
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public KrandalShieldItem(Properties properties) {
        super(properties);
    }

    /** Fire of any kind, and Soul Lava, which nothing else stops. */
    public static boolean turns(DamageSource source) {
        return source.is(DamageTypeTags.IS_FIRE) || source.is(SoulLavaBlock.BURN);
    }
    /** Held up, in either hand. */
    public static boolean raised(LivingEntity entity) {
        return entity.isBlocking() && entity.getUseItem().getItem() instanceof KrandalShieldItem;
    }

    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ModItems.KRANDAL_SCUTE.get());
    }

    // Nothing on it moves; it is a GeckoLib item for the model alone, which no block model can hold.
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) { }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
