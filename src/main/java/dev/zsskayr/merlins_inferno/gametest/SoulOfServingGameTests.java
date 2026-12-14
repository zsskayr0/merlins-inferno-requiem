package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class SoulOfServingGameTests {
    private static Player holdingSoul(GameTestHelper helper, GameType type) {
        var player = helper.makeMockPlayer(type);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.SOUL_OF_SERVING.toStack());
        return player;
    }

    @GameTest(template = "bench_empty")
    public static void servingBondsExistingHydeWithoutReplacingOrStealingIt(GameTestHelper h) {
        var owner = h.makeMockPlayer(GameType.CREATIVE);
        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.HYDE_SPAWN_EGG.toStack());
        h.useBlock(new BlockPos(3, 2, 3), owner);
        var hyde = h.findOneEntity(ModEntityTypes.HYDE.get());
        h.assertTrue(!hyde.owned() && !hyde.isDevelopmentMount(), "egg should spawn a wild Hyde");
        hyde.setPhenotype(HydePhenotype.CARMITE);
        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.SOUL_OF_SERVING.toStack());
        var other = holdingSoul(h, GameType.CREATIVE);
        owner.interactOn(hyde, InteractionHand.MAIN_HAND);
        h.assertTrue(hyde.mayRide(owner) && !hyde.isDevelopmentMount(), "ordinary bond on egg-spawned Hyde");
        h.assertTrue(hyde.friendship() == CreatureBond.Friendship.UNEASY, "initial friendship");
        owner.interactOn(hyde, InteractionHand.MAIN_HAND);
        h.assertTrue(hyde.friendship() == CreatureBond.Friendship.TOLERANT, "second use advances one stage");
        other.interactOn(hyde, InteractionHand.MAIN_HAND);
        h.assertTrue(hyde.friendship() == CreatureBond.Friendship.TOLERANT, "another player advanced the bond");
        h.assertTrue(!hyde.isVehicle() && !hyde.mayRide(other), "no accidental mount or ownership transfer");
        var restored = ModEntityTypes.HYDE.get().create(h.getLevel());
        restored.load(hyde.saveWithoutId(new CompoundTag()));
        h.assertTrue(restored.friendship() == CreatureBond.Friendship.TOLERANT, "bond stage lost on reload");
        h.assertTrue(restored.mayRide(owner) && restored.phenotype() == HydePhenotype.CARMITE, "owner and coat survive reload");
        h.assertTrue(owner.getMainHandItem().getCount() == 1, "creative tool was consumed");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void servingAdvancesOwnedHydeOneStagePerUseAndStopsAtBonded(GameTestHelper h) {
        var hyde = h.spawn(ModEntityTypes.HYDE.get(), 3, 2, 3);
        var owner = holdingSoul(h, GameType.CREATIVE);
        hyde.configureDevelopmentMount(owner);
        for (var expected : new CreatureBond.Friendship[]{CreatureBond.Friendship.TOLERANT,
                CreatureBond.Friendship.FRIENDS, CreatureBond.Friendship.LOYAL,
                CreatureBond.Friendship.BONDED, CreatureBond.Friendship.BONDED}) {
            owner.interactOn(hyde, InteractionHand.MAIN_HAND);
            h.assertTrue(hyde.friendship() == expected, "expected " + expected);
        }
        h.assertTrue(!hyde.isVehicle() && owner.getMainHandItem().getCount() == 1, "unexpected mount or consumption");
        var survival = holdingSoul(h, GameType.SURVIVAL);
        var second = h.spawn(ModEntityTypes.HYDE.get(), 6, 2, 3);
        second.configureDevelopmentMount(survival);
        survival.interactOn(second, InteractionHand.MAIN_HAND);
        h.assertTrue(second.friendship() == CreatureBond.Friendship.UNEASY, "survival owner bypassed progression");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void servingRequiresCreativeEvenWhenGivenByCommand(GameTestHelper h) {
        var hyde = h.spawn(ModEntityTypes.HYDE.get(), 3, 2, 3);
        var wolf = h.spawn(EntityType.WOLF, 6, 2, 3);
        var horse = h.spawn(EntityType.HORSE, 6, 2, 6);
        for (GameType mode : new GameType[]{GameType.SURVIVAL, GameType.ADVENTURE, GameType.SPECTATOR}) {
            var player = holdingSoul(h, mode);
            player.interactOn(hyde, InteractionHand.MAIN_HAND);
            player.interactOn(wolf, InteractionHand.MAIN_HAND);
            player.interactOn(horse, InteractionHand.MAIN_HAND);
            h.assertTrue(!hyde.owned() && !wolf.isTame() && !horse.isTamed(), "unauthorized use in " + mode);
        }
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void servingUsesNativeTamingAndLeavesOtherMobsAlone(GameTestHelper h) {
        var owner = holdingSoul(h, GameType.CREATIVE);
        var other = holdingSoul(h, GameType.CREATIVE);
        var wolf = h.spawn(EntityType.WOLF, 2, 2, 2);
        var horse = h.spawn(EntityType.HORSE, 6, 2, 6);
        var cow = h.spawn(EntityType.COW, 2, 2, 6);
        var before = cow.saveWithoutId(new CompoundTag());
        owner.interactOn(wolf, InteractionHand.MAIN_HAND);
        owner.interactOn(horse, InteractionHand.MAIN_HAND);
        owner.interactOn(cow, InteractionHand.MAIN_HAND);
        other.interactOn(wolf, InteractionHand.MAIN_HAND);
        other.interactOn(horse, InteractionHand.MAIN_HAND);
        h.assertTrue(wolf.isTame() && owner.getUUID().equals(wolf.getOwnerUUID()), "wolf owner");
        h.assertTrue(horse.isTamed() && owner.getUUID().equals(horse.getOwnerUUID()) && !horse.isVehicle(), "horse owner");
        h.assertTrue(before.equals(cow.saveWithoutId(new CompoundTag())), "unrelated animal changed");
        h.succeed();
    }
}
