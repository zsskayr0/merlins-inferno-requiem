package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;

/** Whoever rides a wyvern that throws itself aside is out of the way with it. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WyvernDodgeHandler {
    private WyvernDodgeHandler() {}

    @SubscribeEvent static void check(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity().getVehicle() instanceof WyvernEntity wyvern && wyvern.untouchable()
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setInvulnerable(true);
    }
}
