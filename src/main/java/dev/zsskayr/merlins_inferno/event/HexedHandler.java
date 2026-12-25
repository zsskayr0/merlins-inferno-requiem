package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Whoever is under Circe's hex hurts nobody but themselves. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HexedHandler {
    private HexedHandler() {}

    @SubscribeEvent
    static void strike(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity by && by != event.getEntity() && by.hasEffect(ModEffects.HEXED)) event.setCanceled(true);
    }
}
