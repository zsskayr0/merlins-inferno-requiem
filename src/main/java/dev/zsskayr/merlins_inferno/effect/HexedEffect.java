package dev.zsskayr.merlins_inferno.effect;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * "Hexed" - Circe's spell: for a few seconds the bearer is slow, hurts nothing ({@code event.HexedHandler}) and sounds like a pig.
 * Nothing on the screen names it: the bearer hears it. It leaves whoever it held alone for a while afterwards, and never takes hold in the Druidic Trance.
 */
public class HexedEffect extends MobEffect {
    public static final int TICKS = 80, SPARED = 60;
    private static final double SLOWED = -.6;
    private static final int GRUNTS_EVERY = 26;
    private static final String READY = "merlins_inferno_hex_ready";

    public HexedEffect(MobEffectCategory category, int color) {
        super(category, color);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hexed_slow"), SLOWED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    /** Hexes it, unless it is in the Trance or was hexed a moment ago; whether the spell took hold. */
    public static boolean hex(LivingEntity victim, Entity by) {
        long now = victim.level().getGameTime();
        if (victim.hasEffect(ModEffects.DRUIDIC_TRANCE) || now < victim.getPersistentData().getLong(READY)) return false;
        if (!victim.addEffect(new MobEffectInstance(ModEffects.HEXED, TICKS, 0, false, true, false), by)) return false;
        victim.getPersistentData().putLong(READY, now + TICKS + SPARED);
        grunt(victim);
        return true;
    }

    static void grunt(LivingEntity one) {
        one.level().playSound(null, one.getX(), one.getY(), one.getZ(), SoundEvents.PIG_AMBIENT, SoundSource.PLAYERS, 1, .9F + one.getRandom().nextFloat() * .3F);
    }

    @Override
    public boolean applyEffectTick(LivingEntity bearer, int level) {
        if (!bearer.level().isClientSide) grunt(bearer);
        return true;
    }

    @Override public boolean shouldApplyEffectTickThisTick(int left, int level) { return left % GRUNTS_EVERY == 0; }
}
