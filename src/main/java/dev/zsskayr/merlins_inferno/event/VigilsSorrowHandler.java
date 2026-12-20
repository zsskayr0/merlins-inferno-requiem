package dev.zsskayr.merlins_inferno.event;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * Vigil's Sorrow's own traits (Angelical legendary sword). Every hit, player wielders only (see
 * {@link SanctifiedCombatHandler#canUseSanctified}):
 * <ul>
 *   <li><b>Sanctified II:</b> inflicted on the victim outright, whatever it is.</li>
 *   <li><b>Giant-slayer:</b> {@link #STRONGER_MULTIPLIER}x damage to anything with more maximum health than the wielder.</li>
 * </ul>
 * Its built-in Holy I is not here: it is {@link InnateEnchantments#holyLevel}, applied by {@link InnateEnchantmentHandler} like every other
 * route weapon's, so a Holy book on the blade raises it instead of stacking on top of it.
 */
public final class VigilsSorrowHandler {
    private static final int SANCTIFIED_DURATION = 200; // 10s, like Seraphium's on-hit application
    private static final int SANCTIFIED_AMPLIFIER = 1;  // level II
    public static final float STRONGER_MULTIPLIER = 1.5F;

    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity source = event.getSource().getEntity();
        if (!(source instanceof LivingEntity attacker) || !CombatWeapon.of(event.getSource()).is(ModItems.VIGILS_SORROW.get())
                || !SanctifiedCombatHandler.canUseSanctified(attacker)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        victim.addEffect(new MobEffectInstance(ModEffects.SANCTIFIED, SANCTIFIED_DURATION, SANCTIFIED_AMPLIFIER));
        if (victim.getMaxHealth() > attacker.getMaxHealth()) {
            event.setAmount(event.getAmount() * STRONGER_MULTIPLIER);
        }
    }
}
