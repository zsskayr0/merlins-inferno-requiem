package dev.zsskayr.merlins_inferno.event;

import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.entity.LivingEntity;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.effect.DemonicPactAura;
import dev.zsskayr.merlins_inferno.effect.DemonicPactEffect;
import dev.zsskayr.merlins_inferno.item.DarkCovenItem;
import dev.zsskayr.merlins_inferno.registry.ModEffects;

/** The Demonic Pact's own aura and Resistance (what Resistance II gave, 40% off): only at the last stage, where the coven becomes a pact. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class DemonicPactHandler {
    private static final float PACT_DAMAGE_FACTOR = 0.6F;

    private DemonicPactHandler() {
    }

    /** The aura others see while a coven lasts, with or without the sword in hand. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level() instanceof net.minecraft.server.level.ServerLevel level && player.tickCount % 5 == 0) {
            var pact = player.getEffect(ModEffects.DEMONIC_PACT);
            if (pact != null) {
                DemonicPactAura.emit(level, player, pact.getAmplifier());
            }
        }
    }

    /**
     * The coven's Strength follows the sword in hand (players and Cain alike): checked each tick only while the Pact is on,
     * dropped when the Pact ends, and set right once when an entity joins a level (a save from before this rule).
     */
    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity living && !living.level().isClientSide()
                && living.hasEffect(ModEffects.DEMONIC_PACT)) {
            DemonicPactEffect.syncStrength(living);
        }
    }

    @SubscribeEvent
    public static void onPactRemoved(MobEffectEvent.Remove event) {
        if (event.getEffect().is(ModEffects.DEMONIC_PACT)) {
            DemonicPactEffect.clearStrength(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onPactExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().is(ModEffects.DEMONIC_PACT)) {
            DemonicPactEffect.clearStrength(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof LivingEntity living && !event.getLevel().isClientSide()) {
            DemonicPactEffect.syncStrength(living);
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        var pact = event.getEntity().getEffect(ModEffects.DEMONIC_PACT);
        if (pact != null && pact.getAmplifier() == DarkCovenItem.MAX_STAGE && !event.getSource().is(DamageTypeTags.BYPASSES_RESISTANCE)) {
            event.setAmount(event.getAmount() * PACT_DAMAGE_FACTOR);
        }
    }
}
