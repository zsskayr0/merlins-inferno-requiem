package dev.zsskayr.merlins_inferno.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.zsskayr.merlins_inferno.item.KrandalShieldItem;

/** The Krandal Scute Shield, raised, stops fire and Soul Lava outright. Each burn it stops wears it by one. */
public class KrandalShieldHandler {
    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !KrandalShieldItem.raised(victim) || !KrandalShieldItem.turns(event.getSource())) return;
        event.setCanceled(true);
        victim.clearFire();
        victim.getUseItem().hurtAndBreak(1, victim, LivingEntity.getSlotForHand(victim.getUsedItemHand()));
    }
}
