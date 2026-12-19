package dev.zsskayr.merlins_inferno.event;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/**
 * Sanctified's two combat traits, both keyed off the ATTACKER currently having the effect (not off
 * a weapon/item tag, unlike {@code DemonbloodCombatHandler} - Sanctified is a status the attacker
 * carries, so anything they hit with counts, bare fists included):
 * <ul>
 *     <li>bonus damage against {@link EntityTypeTags#UNDEAD}: +8% of the blow per level;</li>
 *     <li>contagion - a melee hit (not a projectile/indirect source) copies the attacker's current
 *     Sanctified instance onto the victim.</li>
 * </ul>
 * Both are player-only: a mob that merely got Sanctified (say, from a Seraphium weapon) must NOT
 * hand it back to the player who inflicted it - that made every such fight an endless ping-pong
 * until someone died. A mob type only takes part when explicitly listed in
 * {@link ModTags.EntityTypes#SANCTIFIED_CARRIERS} (empty by default).
 */
public final class SanctifiedCombatHandler {
    private static final float UNDEAD_BONUS_PER_LEVEL = 0.08F;

    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity sourceEntity = event.getSource().getEntity();
        if (!(sourceEntity instanceof LivingEntity attacker)) {
            return;
        }

        if (!canUseSanctified(attacker)) {
            return;
        }

        if (dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark.isSmite(event.getSource())) {
            return; // the Smite echoes blows that already carried the bonus
        }
        // A Prophet's Sanctified is their Fervor: the bonus reads the Fervor itself, so neither milk nor another source moves it.
        boolean prophet = attacker instanceof net.minecraft.world.entity.player.Player player && dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark.bears(player);
        MobEffectInstance sanctified = attacker.getEffect(ModEffects.SANCTIFIED);
        int level = prophet ? dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark.fervorLevel((net.minecraft.world.entity.player.Player) attacker)
                : sanctified == null ? 0 : sanctified.getAmplifier() + 1;
        if (level > 0 && event.getEntity().getType().is(EntityTypeTags.UNDEAD)) {
            event.setAmount(event.getAmount() * (1.0F + UNDEAD_BONUS_PER_LEVEL * level));
        }
        if (sanctified == null) {
            return;
        }

        // Melee only: a projectile/indirect hit has a direct entity different from the causing one.
        // A Prophet's Sanctified is their Fervor: their blows consecrate one level at a time instead (ProphetHandler).
        if (event.getSource().getDirectEntity() == sourceEntity
                && !dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark.bears(attacker)) {
            event.getEntity().addEffect(new MobEffectInstance(sanctified));
        }
    }

    /** Players always; mobs only when a data pack (or this mod) opts their type in. */
    public static boolean canUseSanctified(LivingEntity attacker) {
        return attacker instanceof Player || attacker.getType().is(ModTags.EntityTypes.SANCTIFIED_CARRIERS);
    }
}
