package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Nothing but the great ones hunts a wyvern that is out of sight, nor its rider; and a blow of the rider's gives both away. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WyvernVeilHandler {
    private WyvernVeilHandler() {}

    @SubscribeEvent static void hunted(LivingChangeTargetEvent event) {
        var prey = event.getNewAboutToBeSetTarget();
        if (prey != null && WyvernEntity.unseen(prey) && !RootedEffect.great(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent static void struck(LivingDamageEvent.Post event) {
        var by = event.getSource().getEntity();
        if (by != null && by != event.getEntity() && by.getVehicle() instanceof WyvernEntity wyvern) wyvern.reveal();
    }
}
