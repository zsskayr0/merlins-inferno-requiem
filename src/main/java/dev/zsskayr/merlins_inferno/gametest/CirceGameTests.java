package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.effect.HexedEffect;
import dev.zsskayr.merlins_inferno.entity.circe.CirceEntity;
import dev.zsskayr.merlins_inferno.entity.circe.CirceEntity.Act;
import dev.zsskayr.merlins_inferno.entity.circe.GrovePig;
import dev.zsskayr.merlins_inferno.entity.circe.GroveWolf;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Circe in a world: she never starts it, the hex and what keeps it away, and the two phases. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class CirceGameTests {
    private static CirceEntity circe(GameTestHelper h) { return h.spawn(ModEntityTypes.CIRCE.get(), new BlockPos(2, 2, 1)); }

    private static Player visitor(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 4.5)));
        return player;
    }

    @GameTest(template = "bench_empty")
    public static void sheLeavesAVisitorAlone(GameTestHelper h) {
        CirceEntity circe = circe(h);
        visitor(h);
        h.runAfterDelay(60, () -> {
            h.assertTrue(!circe.fighting() && circe.getTarget() == null, "Nobody hurt anything, so she fights nobody");
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty")
    public static void hurtingAPigIsHurtingHer(GameTestHelper h) {
        CirceEntity circe = circe(h);
        GrovePig pig = h.spawn(ModEntityTypes.GROVE_PIG.get(), new BlockPos(3, 2, 3));
        GroveWolf wolf = h.spawn(ModEntityTypes.GROVE_WOLF.get(), new BlockPos(1, 2, 3));
        Player player = visitor(h);
        pig.hurt(h.getLevel().damageSources().playerAttack(player), 1);
        h.assertTrue(circe.fighting() && circe.getTarget() == player && wolf.getTarget() == player, "She and the wolves turn on whoever did it");
        h.runAfterDelay(5, () -> {
            h.assertTrue(circe.act() == Act.WOLVES, "and her first answer is the call: " + circe.act());
            circe.discard();
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty")
    public static void theHexTakesTheFightOutOfYou(GameTestHelper h) {
        CirceEntity circe = circe(h);
        Player player = visitor(h);
        Pig prey = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 3));
        h.assertTrue(HexedEffect.hex(player, circe) && player.hasEffect(ModEffects.HEXED), "The hex takes hold");
        h.assertTrue(!prey.hurt(h.getLevel().damageSources().playerAttack(player), 4) && prey.getHealth() == prey.getMaxHealth(), "Whoever bears it hurts nothing");
        player.removeAllEffects();
        h.assertTrue(!HexedEffect.hex(player, circe), "It does not take hold twice in a row");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void theTranceStopsTheHexAndNothingElse(GameTestHelper h) {
        CirceEntity circe = circe(h);
        Player player = visitor(h);
        player.addEffect(new MobEffectInstance(ModEffects.DRUIDIC_TRANCE, 600));
        h.assertTrue(!HexedEffect.hex(player, circe), "No hex in the Trance");
        player.hurt(h.getLevel().damageSources().indirectMagic(circe, circe), 6);
        h.assertTrue(Math.abs(player.getMaxHealth() - player.getHealth() - 6) < .01, "Her blows are not softened: " + player.getHealth());
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.hurt(h.getLevel().damageSources().magic(), 5);
        h.assertTrue(Math.abs(player.getMaxHealth() - player.getHealth() - 1) < .01, "Everything else still is: " + player.getHealth());
        h.succeed();
    }

    @GameTest(template = "bench_empty", timeoutTicks = 200)
    public static void theSpellSlipsFromHerHands(GameTestHelper h) {
        CirceEntity circe = circe(h);
        Player player = visitor(h);
        circe.setHealth(circe.getMaxHealth() * CirceEntity.UNRAVELS_AT - 1);
        circe.hurt(h.getLevel().damageSources().playerAttack(player), 1);
        h.runAfterDelay(5, () -> h.assertTrue(circe.wild() && circe.act() == Act.UNRAVEL, "At 35% of her health the second phase begins: " + circe.act()));
        h.runAfterDelay(60, () -> {
            h.assertTrue(circe.isAlive() && circe.wild(), "and it lasts");
            circe.discard();
            h.succeed();
        });
    }
}
