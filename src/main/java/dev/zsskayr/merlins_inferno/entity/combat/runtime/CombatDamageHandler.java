package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * Where the engine meets the damage pipeline, for every {@link CombatHost}: what its blows do to armour, how much more it
 * takes while it is open, the rule that no blow crosses more than one phase, and what each blow costs its poise.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CombatDamageHandler {
    private CombatDamageHandler() {
    }

    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        DamageSource source = event.getSource();
        if (event.getEntity() instanceof CombatHost host && host.brain() != null) {
            float more = host.brain().vulnerability() * host.brain().rules().damageFrom(source);
            if (more != 1) event.setAmount(event.getAmount() * more);
        }
        if (source.getEntity() instanceof CombatHost attacker && attacker.brain() != null) {
            float kept = attacker.brain().rules().armourKept(source);
            if (kept < 1) event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * kept);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof CombatHost host) || host.brain() == null || event.getEntity().level().isClientSide()) return;
        // An operator's /kill is not a blow.
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setNewDamage(host.brain().clamp(event.getNewDamage()));
    }

    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof CombatHost host) || host.brain() == null || event.getEntity().level().isClientSide()) return;
        if (event.getNewDamage() > 0) host.brain().damaged(event.getSource(), event.getNewDamage());
    }
}
