package dev.zsskayr.merlins_inferno.entity.celestial;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import dev.zsskayr.merlins_inferno.celestial.CelestialStage;

/**
 * Mîkha'el, the Unanswered - sent once Gevri'el has fallen: the punishment escalated, far more dangerous than the Messenger.
 * His fall ends the named pursuit for the world. Always drops the Halo of the Unanswered, the Broken Trumpet (the Celestial
 * route's Pandora Box item) and the celestial gate key item.
 * <p>
 * Provisional: a heavier melee brute (drawn as a larger zombie) whose blows weaken, and who mends slowly while he has no
 * target. The real moveset comes with the model.
 */
public class MikhaelEntity extends CelestialBossEntity {
    public static final double MAX_HEALTH = 780.0;
    public static final double ATTACK_DAMAGE = 24.0;
    public static final double MOVEMENT_SPEED = 0.31;
    private static final int WEAKNESS_TICKS = 100;

    public MikhaelEntity(EntityType<? extends MikhaelEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE);
        this.xpReward = 160;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.ARMOR, 14.0)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.FOLLOW_RANGE, 56.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public CelestialStage stage() {
        return CelestialStage.MIKHAEL;
    }

    @Override
    protected void onMeleeHit(Entity target) {
        if (target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS, 0), this);
        }
    }

    @Override
    protected void hunterTick(ServerLevel level) {
        if (this.getTarget() == null && this.tickCount % 40 == 0 && this.getHealth() < this.getMaxHealth()) {
            this.heal(2.0F);
        }
    }
}
