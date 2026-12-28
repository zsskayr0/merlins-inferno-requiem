package dev.zsskayr.merlins_inferno.effect;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;

/**
 * "Rooted" - a Verdant's roots. They hold whoever they catch where it stands, and wound it all the while; what is too strong for
 * them only drags them along (the second level). The holding itself is {@code event.RootedHandler}'s.
 */
public class RootedEffect extends MobEffect {
    public static final int HELD = 0, DRAGGING = 1;
    /** Health a second, through armor. */
    public static final float DAMAGE_PER_SECOND = 2;
    /** What the strong lose of their pace. */
    public static final double DRAG = .4;
    public static final ResourceKey<DamageType> DAMAGE_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "rooted"));
    private static final String BY = "merlins_inferno_rooted_by";

    public RootedEffect(MobEffectCategory category, int color) {
        super(category, color);
        slows(Attributes.MOVEMENT_SPEED, "rooted_still", DRAG);
        slows(Attributes.FLYING_SPEED, "rooted_grounded", DRAG);
        slows(Attributes.JUMP_STRENGTH, "rooted_fast", 0);
        slows(Attributes.ATTACK_SPEED, "rooted_bound", 0);
    }
    private void slows(Holder<Attribute> what, String name, double dragging) {
        addAttributeModifier(what, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, name), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, level -> level == HELD ? -1 : -dragging);
    }

    /** Roots it for so long; whether it is rooted now. A longer hold it was in already stays. */
    public static boolean root(LivingEntity victim, int ticks, Entity by) {
        boolean strong = strong(victim), already = victim.hasEffect(ModEffects.ROOTED); // the breath renews it many times a second
        victim.addEffect(new MobEffectInstance(ModEffects.ROOTED, ticks, strong ? DRAGGING : HELD, false, false, true), by);
        if (!victim.hasEffect(ModEffects.ROOTED)) return false;
        victim.getPersistentData().putUUID(BY, by.getUUID());
        if (!already) victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.VERDANT_ROOTS.get(), by.getSoundSource(), 1.2F, .94F + victim.getRandom().nextFloat() * .12F);
        if (!strong) victim.stopRiding();
        return true;
    }
    /** Bosses, wyverns, and whatever somebody rides. */
    public static boolean strong(LivingEntity victim) {
        return great(victim) || victim instanceof WyvernEntity || victim.getFirstPassenger() instanceof Player;
    }
    /** The bosses. */
    public static boolean great(LivingEntity one) {
        var type = one.getType();
        return type.is(Tags.EntityTypes.BOSSES) || type.is(ModTags.EntityTypes.REWARD_CHEST_BOSSES) || type.is(ModTags.EntityTypes.BOSS_COMPASS_TARGETS);
    }
    public static boolean holds(LivingEntity one) {
        MobEffectInstance roots = one.getEffect(ModEffects.ROOTED);
        return roots != null && roots.getAmplifier() == HELD;
    }

    /** By its bearer's own clock: the breath renews it many times a second, which would keep starting the effect's over. */
    @Override public boolean applyEffectTick(LivingEntity bearer, int level) {
        if (!(bearer.level() instanceof ServerLevel world) || bearer.tickCount % 20 != 0) return true;
        Entity by = bearer.getPersistentData().hasUUID(BY) ? world.getEntity(bearer.getPersistentData().getUUID(BY)) : null;
        int spared = bearer.invulnerableTime;
        bearer.hurt(new DamageSource(world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE_TYPE), null, by), DAMAGE_PER_SECOND); // not from their hand, or the weapon in it would strike too
        bearer.invulnerableTime = spared; // it takes nothing from the next blow
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), bearer.getX(), bearer.getY() + .2, bearer.getZ(), 8, bearer.getBbWidth() / 2, .1, bearer.getBbWidth() / 2, .05);
        return true;
    }
    @Override public boolean shouldApplyEffectTickThisTick(int left, int level) { return true; }
}
