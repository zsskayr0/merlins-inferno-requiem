package dev.zsskayr.merlins_inferno.compat.epicfight.vigil;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.client.input.InputManager;
import yesman.epicfight.api.client.input.PlayerInputState;
import yesman.epicfight.api.event.EntityEventListener;
import yesman.epicfight.api.utils.side.ClientOnly;
import yesman.epicfight.client.events.engine.ControlEngine;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.network.server.SPSkillFeedback;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.modules.ChargeableSkill;
import yesman.epicfight.skill.weaponinnate.WeaponInnateSkill;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/**
 * Last Vigil, Vigil's Sorrow's innate skill. Held: the wielder kneels and plants the sword (and cannot walk). Released:
 * rises with a cut that tears the sword out of the ground, then a great cleave whose shockwave grows with the charge.
 * <ul>
 *   <li>Charge: {@value #MIN_CHARGE} ticks at least, full at {@value #FULL_CHARGE}, held at most {@value #MAX_HOLD}.</li>
 *   <li>Shockwave: radius 2.5 to 4 blocks around the blade's landing point, damage 50% to 150% of the sword's.</li>
 * </ul>
 */
public class LastVigilSkill extends WeaponInnateSkill implements ChargeableSkill {
    public static final int MIN_CHARGE = 8;
    public static final int FULL_CHARGE = 40;
    public static final int MAX_HOLD = 80;

    /** How much of the charge each wielder released with, read by the shockwave a moment later (server only). */
    private static final Map<UUID, Integer> RELEASED_CHARGE = new ConcurrentHashMap<>();

    public LastVigilSkill(WeaponInnateSkill.Builder<?> builder) {
        super(builder);
    }

    @Override
    public void onInitiate(SkillContainer container, EntityEventListener listener) {
        super.onInitiate(container, listener);
        // Kneeling: no walking while the charge is held.
        listener.registerEvent(EpicFightClientEventHooks.Control.MAPPED_MOVEMENT_INPUT_UPDATE, event -> {
            if (container.getExecutor().isHoldingSkill(this)) {
                LocalPlayer player = (LocalPlayer) container.getClientExecutor().getOriginal();
                player.setSprinting(false);
                ControlEngine.setSprintingKeyStateNotDown();
                PlayerInputState current = event.getInputState();
                InputManager.setInputState(current.withForwardImpulse(0.0F).withLeftImpulse(0.0F));
            }
        }, this);
    }

    /** Skill parameters go to the two phases of the release: [0] the rising cut, [1] the cleave. */
    @Override
    public WeaponInnateSkill registerPropertiesToAnimation() {
        for (AttackAnimation anim : new AttackAnimation[] {VigilAnimations.LAST_VIGIL.get(), VigilAnimations.TWIN_LAST_VIGIL.get()}) {
            for (int i = 0; i < anim.phases.length && i < this.properties.size(); i++) {
                anim.phases[i].addProperties(this.properties.get(i).entrySet());
            }
        }
        return this;
    }

    /** With a second Vigil in the off hand the kneel and the cleave use both swords. */
    private static boolean twin(PlayerPatch<?> patch) {
        return VigilCombatHooks.holdsTwin(patch.getOriginal());
    }

    @Override public int getAllowedMaxChargingTicks() { return MAX_HOLD; }
    @Override public int getMaxChargingTicks() { return FULL_CHARGE; }
    @Override public int getMinChargingTicks() { return MIN_CHARGE; }

    @Override
    public void startHolding(SkillContainer container) {
        AssetAccessor<? extends StaticAnimation> playing = container.getExecutor().getAnimator().getPlayerFor(null).getRealAnimation();
        if (playing.get().isMainFrameAnimation()) {
            container.getExecutor().stopPlaying(playing);
        }
        container.getExecutor().playAnimationSynchronized(twin(container.getExecutor()) ? VigilAnimations.TWIN_CHARGE : VigilAnimations.CHARGE, 0.0F);
    }

    @Override
    public void resetHolding(SkillContainer container) {
        ChargeableSkill.super.resetHolding(container);
        var charge = twin(container.getExecutor()) ? VigilAnimations.TWIN_CHARGE : VigilAnimations.CHARGE;
        if (container.getExecutor().isLogicalClient()) {
            container.getExecutor().getAnimator().stopPlaying(charge);
        } else {
            container.getExecutor().stopPlaying(charge);
        }
    }

    @Override
    public void onStopHolding(SkillContainer container, SPSkillFeedback feedback) {
        PlayerPatch<?> patch = container.getExecutor();
        RELEASED_CHARGE.put(patch.getOriginal().getUUID(), patch.getAccumulatedChargeTicks());
        patch.playAnimationSynchronized(twin(patch) ? VigilAnimations.TWIN_LAST_VIGIL : VigilAnimations.LAST_VIGIL, 0.0F);
        this.cancelOnServer(container, (CompoundTag) null);
    }

    @Override
    public void holdTick(SkillContainer container) {
        ChargeableSkill.super.holdTick(container);
    }

    @ClientOnly
    @Override
    public KeyMapping getKeyMapping() {
        return EpicFightKeyMappings.WEAPON_INNATE_SKILL;
    }

    /** The cleave lands: a holy shockwave around the blade, sized by the charge. Server side. */
    public static final AnimationEvent.E0 SHOCKWAVE = (patch, animation, params) -> {
        if (!(patch.getOriginal() instanceof Player player) || !(player.level() instanceof ServerLevel level)) return;
        int charge = RELEASED_CHARGE.getOrDefault(player.getUUID(), MIN_CHARGE);
        RELEASED_CHARGE.remove(player.getUUID());
        float f = Math.max(0.0F, Math.min(1.0F, (charge - MIN_CHARGE) / (float) (FULL_CHARGE - MIN_CHARGE)));
        double radius = 2.5D + 1.5D * f;
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * (0.5F + f);

        Vec3 look = Vec3.directionFromRotation(0.0F, patch.getYRot());
        Vec3 center = player.position().add(look.scale(1.9D));
        List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius, 1.5D, radius),
                e -> e != player && e.isAlive() && !e.isAlliedTo(player)
                        && !(e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID()))
                        && e.position().distanceToSqr(center.x, e.getY(), center.z) <= radius * radius);
        for (LivingEntity target : hit) {
            target.invulnerableTime = 0;
            if (target.hurt(level.damageSources().playerAttack(player), damage)) {
                Vec3 push = target.position().subtract(center).multiply(1, 0, 1).normalize().scale(0.5D + 0.4D * f);
                target.push(push.x, 0.25D + 0.15D * f, push.z);
            }
        }
        // a ring of light running out from the blade
        int points = 28 + (int) (20 * f);
        for (int ring = 0; ring < 3; ring++) {
            double r = radius * (0.45D + 0.275D * ring);
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2 * i / points;
                level.sendParticles(ParticleTypes.END_ROD, center.x + Math.cos(a) * r, center.y + 0.15D, center.z + Math.sin(a) * r,
                        1, 0.0D, 0.05D, 0.0D, 0.02D);
            }
        }
        level.sendParticles(ParticleTypes.FLASH, center.x, center.y + 0.3D, center.z, 1, 0, 0, 0, 0);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.6F, 0.7F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8F + 0.6F * f, 0.9F);
    };
}
