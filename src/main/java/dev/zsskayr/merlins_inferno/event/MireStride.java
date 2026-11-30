package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.MireSoilBlock;
import dev.zsskayr.merlins_inferno.registry.ModEnchantments;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Druid's Touch on boots is to Mire Soil what Soul Speed is to soul sand: the mud no longer slows the wearer, who
 * strides over it a little faster than over firm ground (Soul Speed I's bonus). The bonus is a speed modifier put on
 * while standing on Mire Soil and taken off as soon as the wearer steps off it or takes the boots off.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class MireStride {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mire_stride");
    /** Soul Speed I: 0.03 × (1 + 0.35). */
    private static final double BONUS = 0.0405;

    private MireStride() {
    }

    /** True when the entity's boots carry Druid's Touch. */
    public static boolean striding(LivingEntity entity) {
        var boots = entity.getItemBySlot(EquipmentSlot.FEET);
        if (boots.isEmpty()) {
            return false;
        }
        var touch = entity.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ModEnchantments.DRUIDS_TOUCH);
        return touch.isPresent() && EnchantmentHelper.getItemEnchantmentLevel(touch.get(), boots) > 0;
    }

    /** Called each tick the wearer stands on Mire Soil. */
    public static void stride(LivingEntity entity) {
        if (entity.level().isClientSide) {
            return;
        }
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(ID) == null) {
            speed.addTransientModifier(new AttributeModifier(ID, BONUS, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    @SubscribeEvent
    public static void afterTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide) {
            return;
        }
        AttributeInstance speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || speed.getModifier(ID) == null) {
            return;
        }
        boolean onMire = living.onGround() && living.level().getBlockState(living.getOnPos()).getBlock() instanceof MireSoilBlock;
        if (!onMire || !striding(living)) {
            speed.removeModifier(ID);
        }
    }
}
