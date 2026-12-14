package dev.zsskayr.merlins_inferno.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/**
 * What makes a Hyde hold its own against a crowd of mobs:
 * <ul>
 *   <li>demon bite: Evil I against passive and neutral creatures, Bane of Humanity I against humans, as a share of the blow;</li>
 *   <li>demon hide: 35% less damage from mobs;</li>
 *   <li>blood hunger: it heals 12% of the damage it deals.</li>
 * </ul>
 * None of the hide applies to players, and players are bitten with the old, lighter jaws (the taming duel is unchanged).
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeCombat {
    private static final float HIDE = .35F, BLOOD_HUNGER = .12F;
    private static final double BITE_ON_PLAYERS = 8;

    private HydeCombat() {}

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        var source = event.getSource().getEntity();
        LivingEntity victim = event.getEntity();
        if (victim instanceof HydeEntity && source instanceof LivingEntity && !(source instanceof Player)) {
            event.setAmount(event.getAmount() * (1 - HIDE));
        }
        if (!(source instanceof HydeEntity hyde)) return;
        if (victim instanceof Player) {
            event.setAmount(event.getAmount() * (float)(BITE_ON_PLAYERS / hyde.getAttributeValue(Attributes.ATTACK_DAMAGE)));
            return;
        }
        var type = victim.getType();
        if (type.is(ModTags.EntityTypes.DEMON)) return;
        float bonus = InnateEnchantments.evilBonus(victim, 1);
        if (type.is(ModTags.EntityTypes.HUMANS)) bonus = Math.max(bonus, InnateEnchantments.baneBonus(1));
        if (bonus > 0) event.setAmount(event.getAmount() * (1 + bonus));
    }

    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof HydeEntity hyde && hyde.isAlive() && event.getEntity() != hyde) {
            hyde.heal(event.getNewDamage() * BLOOD_HUNGER);
        }
    }
}
