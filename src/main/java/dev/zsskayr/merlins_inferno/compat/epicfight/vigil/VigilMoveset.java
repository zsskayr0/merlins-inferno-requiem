package dev.zsskayr.merlins_inferno.compat.epicfight.vigil;

import net.neoforged.bus.api.IEventBus;

import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.ex_cap.data.Moveset;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.registry.deferred.MovesetRegister;
import yesman.epicfight.registry.deferred.holders.DeferredMoveset;
import yesman.epicfight.skill.guard.GuardSkill;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * Vigil's Sorrow's movesets: two-handed (its own), one-handed behind a shield (the same blows, the shield blocks), and
 * the twin style with a second Vigil in the off hand.
 * The combo list is Toll, Lament, Kneel, Rise, Requiem, then the dash (Cortege) and the air attack (Descent), as Epic
 * Fight expects. Grave Sweep (crouched) and Absolution (after a parry) are started by {@link VigilCombatHooks}.
 */
public final class VigilMoveset {
    private VigilMoveset() {}

    private static final MovesetRegister MOVESETS = MovesetRegister.create(Merlins_inferno.MODID);

    public static final DeferredMoveset TWO_HAND = MOVESETS.registerMoveset("vigils_sorrow", () -> common()
            .addLivingMotionModifier(LivingMotions.BLOCK, VigilAnimations.GUARD)
            .addGuardAnimations(GuardSkill.BlockType.GUARD, VigilAnimations.GUARD_HIT)
            .addGuardAnimations(GuardSkill.BlockType.ADVANCED_GUARD, VigilAnimations.PARRY_RIGHT, VigilAnimations.PARRY_LEFT)
            .addGuardAnimations(GuardSkill.BlockType.GUARD_BREAK, Animations.BIPED_COMMON_NEUTRALIZED));

    /** Behind a shield the shield does the blocking, with Epic Fight's own shield motions. */
    public static final DeferredMoveset ONE_HAND = MOVESETS.registerMoveset("vigils_sorrow_shield", () -> common()
            .addLivingMotionModifier(LivingMotions.BLOCK_SHIELD, Animations.BIPED_BLOCK)
            .addLivingMotionModifier(LivingMotions.BLOCK, Animations.BIPED_BLOCK));

    /** A Vigil in each hand. */
    public static final DeferredMoveset TWIN = MOVESETS.registerMoveset("vigils_sorrow_twin", () -> Moveset.builder()
            .addLivingMotionModifier(LivingMotions.IDLE, VigilAnimations.TWIN_IDLE)
            .addLivingMotionsRecursive(VigilAnimations.TWIN_WALK, LivingMotions.WALK, LivingMotions.CHASE)
            .addLivingMotionModifier(LivingMotions.RUN, VigilAnimations.TWIN_RUN)
            .addLivingMotionModifier(LivingMotions.SNEAK, VigilAnimations.TWIN_SNEAK)
            .addLivingMotionModifier(LivingMotions.KNEEL, VigilAnimations.TWIN_KNEEL)
            .addLivingMotionModifier(LivingMotions.JUMP, VigilAnimations.TWIN_JUMP)
            .addLivingMotionsRecursive(VigilAnimations.TWIN_FALL, LivingMotions.FALL, LivingMotions.FLOAT)
            .addLivingMotionModifier(LivingMotions.SWIM, VigilAnimations.TWIN_IDLE)
            .addLivingMotionModifier(LivingMotions.BLOCK, VigilAnimations.TWIN_GUARD)
            .addComboAttacks(VigilAnimations.KNELL, VigilAnimations.ECHO, VigilAnimations.CROSS, VigilAnimations.VESPERS,
                    VigilAnimations.TWIN_REQUIEM, VigilAnimations.PROCESSION, VigilAnimations.NIGHTFALL)
            .addMountAttacks(Animations.SWORD_MOUNT_ATTACK)
            .addGuardAnimations(GuardSkill.BlockType.GUARD, VigilAnimations.TWIN_GUARD_HIT)
            .addGuardAnimations(GuardSkill.BlockType.ADVANCED_GUARD, VigilAnimations.TWIN_PARRY_RIGHT, VigilAnimations.TWIN_PARRY_LEFT)
            .addGuardAnimations(GuardSkill.BlockType.GUARD_BREAK, Animations.BIPED_COMMON_NEUTRALIZED)
            .addInnateSkill((stack, patch) -> VigilSkills.LAST_VIGIL.get())
            .shouldRenderSheath(patch -> false));

    private static Moveset.Builder common() {
        return Moveset.builder()
                .addLivingMotionModifier(LivingMotions.IDLE, VigilAnimations.IDLE)
                .addLivingMotionsRecursive(VigilAnimations.WALK, LivingMotions.WALK, LivingMotions.CHASE)
                .addLivingMotionModifier(LivingMotions.RUN, VigilAnimations.RUN)
                .addLivingMotionModifier(LivingMotions.SNEAK, VigilAnimations.SNEAK)
                .addLivingMotionModifier(LivingMotions.KNEEL, VigilAnimations.KNEEL)
                .addLivingMotionModifier(LivingMotions.JUMP, VigilAnimations.JUMP)
                .addLivingMotionsRecursive(VigilAnimations.FALL, LivingMotions.FALL, LivingMotions.FLOAT)
                .addLivingMotionModifier(LivingMotions.SWIM, VigilAnimations.IDLE)
                .addComboAttacks(VigilAnimations.TOLL, VigilAnimations.LAMENT, VigilAnimations.KNEEL_CLEAVE, VigilAnimations.RISE,
                        VigilAnimations.REQUIEM, VigilAnimations.CORTEGE, VigilAnimations.DESCENT)
                .addMountAttacks(Animations.SWORD_MOUNT_ATTACK)
                .addInnateSkill((stack, patch) -> VigilSkills.LAST_VIGIL.get())
                .shouldRenderSheath(patch -> true);
    }

    public static void register(IEventBus modEventBus) {
        MOVESETS.register(modEventBus);
    }
}
