package dev.zsskayr.merlins_inferno.entity.celestial;

import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import dev.zsskayr.merlins_inferno.celestial.CelestialStage;

/**
 * Gevri'el, the Messenger - the first angel the heavens send after the world's sinners (Celestial route, Circle II), through
 * the Sin Counter's pursuit ({@code celestial.CelestialPursuit}). Always drops the Halo of the Messenger.
 * <p>
 * Provisional: a melee brute drawn as a zombie until its model, animations and moveset exist.
 */
public class GevrielEntity extends CelestialBossEntity {
    public static final double MAX_HEALTH = 420.0;
    public static final double ATTACK_DAMAGE = 16.0;
    public static final double MOVEMENT_SPEED = 0.29;

    public GevrielEntity(EntityType<? extends GevrielEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
        this.xpReward = 80;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public CelestialStage stage() {
        return CelestialStage.GEVRIEL;
    }
}
