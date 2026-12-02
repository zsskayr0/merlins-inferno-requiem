package dev.zsskayr.merlins_inferno.event;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * The last word on every incoming blow, after all the mod's multipliers: keeps the amount finite. /kill deals
 * Float.MAX_VALUE, and any boon on top turns it infinite; vanilla's absorption maths then makes NaN health
 * (inf - inf) that can neither die nor heal. A NaN blow is no blow.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class DamageCeiling {
    private DamageCeiling() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        float amount = event.getAmount();
        if (Float.isNaN(amount)) {
            event.setAmount(0.0F);
        } else if (amount > Float.MAX_VALUE) {
            event.setAmount(Float.MAX_VALUE);
        }
    }

    /** A player saved with NaN health (or absorption) before this guard existed is put right on joining. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        var player = event.getEntity();
        if (Float.isNaN(player.getHealth()) || Float.isNaN(player.getAbsorptionAmount())) {
            player.setAbsorptionAmount(0.0F);
            player.setHealth(player.getMaxHealth());
        }
    }
}
