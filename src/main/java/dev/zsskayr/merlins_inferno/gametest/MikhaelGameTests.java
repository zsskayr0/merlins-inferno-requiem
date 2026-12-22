package dev.zsskayr.merlins_inferno.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelMoves;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelTuning;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatBrain;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;

/**
 * Mikha'el on the combat engine, in a world: the body, the damage rules and one blow end to end. He is spawned as a
 * dummy (he chooses nothing by himself) so each test studies exactly the move it asks for.
 */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class MikhaelGameTests {
    private static MikhaelEntity dummy(GameTestHelper h) {
        MikhaelEntity boss = h.spawn(ModEntityTypes.MIKHAEL.get(), new BlockPos(2, 2, 1));
        boss.setYRot(0);
        boss.yBodyRot = boss.yHeadRot = 0;
        boss.brain().debug().dummy(true);
        return boss;
    }

    @GameTest(template = "bench_empty")
    public static void theBodyIsFiveBlocksOfArchangel(GameTestHelper h) {
        MikhaelEntity boss = dummy(h);
        h.assertTrue(Math.abs(boss.getBbHeight() - MikhaelTuning.HEIGHT) < 1e-3 && Math.abs(boss.getBbWidth() - MikhaelTuning.WIDTH) < 1e-3, "Hitbox 1.6 x 4.95");
        h.assertTrue(boss.getMaxHealth() == (float) MikhaelTuning.MAX_HEALTH, "900 health");
        h.assertTrue(boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1, "He is not pushed around");
        h.assertTrue(boss.combatPhase() == 1 && boss.move() == null && !boss.airborne(), "He starts on the ground, in the first phase, doing nothing");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void noBlowCrossesMoreThanOnePhase(GameTestHelper h) {
        MikhaelEntity boss = dummy(h);
        float max = boss.getMaxHealth();
        boss.hurt(h.getLevel().damageSources().generic(), 5000);
        h.assertTrue(boss.getHealth() == max * MikhaelTuning.PHASE_2_AT, "A blow of any size stops at 65%: " + boss.getHealth());
        boss.invulnerableTime = 0;
        boss.hurt(h.getLevel().damageSources().generic(), 5000);
        h.assertTrue(boss.getHealth() == max * MikhaelTuning.PHASE_3_AT, "the next at 30%: " + boss.getHealth());
        h.runAfterDelay(3, () -> {
            h.assertTrue(boss.brain().phase() == 3 && boss.combatPhase() == 3, "and the phase follows, on both sides");
            boss.invulnerableTime = 0;
            boss.hurt(h.getLevel().damageSources().generic(), 5000);
            h.assertTrue(boss.isDeadOrDying(), "Nothing guards the last phase");
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty")
    public static void theFistsReachTheFrontAndNotTheBack(GameTestHelper h) {
        MikhaelEntity boss = dummy(h);
        Pig front = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 4));
        Pig behind = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 0));
        boss.setTarget(front);
        h.assertTrue(boss.brain().force(MikhaelMoves.ONSLAUGHT_1), "The move exists");
        h.runAfterDelay(8, () -> h.assertTrue(front.getHealth() == front.getMaxHealth(), "Nothing hurts before the lock"));
        h.runAfterDelay(22, () -> {
            h.assertTrue(!front.isAlive() || front.getHealth() < front.getMaxHealth(), "The hook lands on whoever stands in front of him");
            h.assertTrue(behind.isAlive() && behind.getHealth() == behind.getMaxHealth(), "and never on whoever is behind");
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty")
    public static void brokenPoiseStaggersHimAndOpensHim(GameTestHelper h) {
        MikhaelEntity boss = dummy(h);
        CombatBrain brain = boss.brain();
        brain.poise().set(1);
        boss.hurt(h.getLevel().damageSources().generic(), 10);
        h.runAfterDelay(3, () -> {
            h.assertTrue(brain.move() != null && brain.move().name.equals(MikhaelMoves.STAGGER), "The blow that empties his poise staggers him");
            h.assertTrue(boss.exposed(), "and the client knows he is open");
            h.assertTrue(brain.poise().capacity() == 120 && brain.poise().value() == 120, "The next stagger asks for more");
            float before = boss.getHealth();
            boss.invulnerableTime = 0;
            boss.hurt(h.getLevel().damageSources().magic(), 20);
            h.assertTrue(Math.abs(before - boss.getHealth() - 20 * MikhaelTuning.STAGGER_VULNERABILITY) < .01f, "Staggered, he takes a quarter more: " + (before - boss.getHealth()));
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty")
    public static void heldTimeIsHeldForBothSides(GameTestHelper h) {
        MikhaelEntity boss = dummy(h);
        CombatBrain brain = boss.brain();
        brain.force(MikhaelMoves.BREAKER);
        h.runAfterDelay(6, () -> {
            h.assertTrue(brain.move() != null && brain.move().name.equals(MikhaelMoves.BREAKER), "The forced move is under way");
            brain.debug().pause(true);
        });
        int[] held = new int[1];
        h.runAfterDelay(8, () -> held[0] = brain.moveTick());
        h.runAfterDelay(20, () -> {
            h.assertTrue(brain.moveTick() == held[0], "Paused, the move does not advance");
            h.assertTrue((int) boss.moveElapsed(0) == held[0], "and the synced clock agrees: " + boss.moveElapsed(0) + " vs " + held[0]);
            brain.debug().step(3);
        });
        h.runAfterDelay(30, () -> {
            h.assertTrue(brain.moveTick() == held[0] + 3, "Three steps are three ticks");
            brain.debug().pause(false);
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty")
    public static void paralysisStallsAnAnticipationButNeverHoldsHim(GameTestHelper h) {
        MikhaelEntity boss = dummy(h);
        CombatBrain brain = boss.brain();
        brain.force(MikhaelMoves.BREAKER);
        int[] at = new int[1];
        h.runAfterDelay(5, () -> {
            at[0] = brain.moveTick();
            boss.addEffect(new MobEffectInstance(ModEffects.PARALYSIS, 200, 0));
            h.assertTrue(!boss.hasEffect(ModEffects.PARALYSIS), "The effect itself never sticks");
        });
        h.runAfterDelay(5 + CombatBrain.FREEZE_TICKS, () -> h.assertTrue(brain.moveTick() <= at[0] + 1, "The wind-up is stalled: " + brain.moveTick()));
        h.runAfterDelay(5 + CombatBrain.FREEZE_TICKS + 6, () -> {
            h.assertTrue(brain.moveTick() > at[0] + 3, "and then goes on");
            int now = brain.moveTick();
            boss.addEffect(new MobEffectInstance(ModEffects.PARALYSIS, 200, 0));
            h.runAfterDelay(4, () -> {
                h.assertTrue(brain.moveTick() >= now + 3, "A second one right after does nothing: he cannot be locked down");
                h.succeed();
            });
        });
    }
}
