package dev.zsskayr.merlins_inferno.compat.epicfight.vigil;

import java.util.Set;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import yesman.epicfight.api.animation.property.AnimationProperty.AttackPhaseProperty;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.weaponinnate.WeaponInnateSkill;
import yesman.epicfight.world.damagesource.EpicFightDamageTypeTags;
import yesman.epicfight.world.damagesource.StunType;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * Vigil's Sorrow's Epic Fight skills. Cost: {@code data/merlins_inferno/skill_parameters/last_vigil.json}; icon:
 * {@code textures/gui/skills/weapon_innate/last_vigil.png}.
 */
public final class VigilSkills {
    private VigilSkills() {}

    private static final DeferredRegister<Skill> SKILLS = DeferredRegister.create(EpicFightRegistries.Keys.SKILL, Merlins_inferno.MODID);

    /** Phase 0: the rising cut out of the ground. Phase 1: the cleave (the shockwave is separate, see LastVigilSkill). */
    public static final DeferredHolder<Skill, LastVigilSkill> LAST_VIGIL = SKILLS.register("last_vigil", key ->
            ((WeaponInnateSkill.Builder<?>) WeaponInnateSkill.createWeaponInnateBuilder(LastVigilSkill::new)
                    .setActivateType(Skill.ActivateType.HELD))
                    .newProperty()
                    .addProperty(AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(1.0F))
                    .addProperty(AttackPhaseProperty.STUN_TYPE, StunType.HOLD)
                    .addProperty(AttackPhaseProperty.SOURCE_TAG, Set.of(EpicFightDamageTypeTags.WEAPON_INNATE))
                    .newProperty()
                    .addProperty(AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(2.0F))
                    .addProperty(AttackPhaseProperty.IMPACT_MODIFIER, ValueModifier.multiplier(2.5F))
                    .addProperty(AttackPhaseProperty.ARMOR_NEGATION_MODIFIER, ValueModifier.adder(30.0F))
                    .addProperty(AttackPhaseProperty.MAX_STRIKES_MODIFIER, ValueModifier.adder(4.0F))
                    .addProperty(AttackPhaseProperty.STUN_TYPE, StunType.KNOCKDOWN)
                    .addProperty(AttackPhaseProperty.SOURCE_TAG, Set.of(EpicFightDamageTypeTags.WEAPON_INNATE, EpicFightDamageTypeTags.FINISHER))
                    .build(key));

    public static void register(IEventBus modEventBus) {
        SKILLS.register(modEventBus);
    }
}
