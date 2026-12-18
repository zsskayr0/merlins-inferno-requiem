package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBreeding;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeHabitat;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tamed Hydes having young, against a real server level. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeBreedingGameTests {

    private static HydeEntity tamed(GameTestHelper h, int x, int z, Sex sex, Player owner) {
        HydeEntity hyde = h.spawn(ModEntityTypes.HYDE.get(), new BlockPos(x, 2, z));
        hyde.setAge(HydeAge.ADULT_AGE);
        hyde.kin().sex(sex);
        hyde.configureDevelopmentMount(owner);
        h.assertTrue(hyde.owned(), "bound to the owner");
        hyde.vitals().hunger(100);
        return hyde;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "bench_empty")
    public static void aTamedPairHasACubOfItsOwners(GameTestHelper h) {
        floor(h);
        Player owner = h.makeMockPlayer(GameType.CREATIVE);
        HydeEntity female = tamed(h, 2, 4, Sex.FEMALE, owner), male = tamed(h, 6, 4, Sex.MALE, owner);
        h.assertTrue(HydeBreeding.settled(female) && HydeBreeding.settled(male), "fed, calm and left to stay");
        h.assertTrue(HydeBreeding.pair(HydeBreeding.parent(female), HydeBreeding.parent(male)), "a pair");

        // Hungry, she does not carry, whatever the roll.
        female.vitals().hunger(30);
        for (int i = 0; i < 40; i++) h.assertTrue(!HydeBreeding.conceive(female), "a hungry female conceived");
        h.assertTrue(!HydeBreeding.conceive(male), "a male conceived");
        female.vitals().hunger(100);

        HydeBreeding.carry(female, male, HydeHabitat.DEFAULT);
        h.assertTrue(female.kin().gestation() == HydeHabitat.DEFAULT.gestation() && male.getUUID().equals(female.kin().sire()),
                "she carries his young");
        h.assertTrue(!HydeBreeding.conceive(female), "conceived while carrying");

        h.assertTrue(HydeBreeding.birth(female), "room for the cub");
        var cubs = h.getLevel().getEntitiesOfClass(HydeEntity.class, female.getBoundingBox().inflate(3),
                c -> c != female && c != male);
        h.assertTrue(cubs.size() == 1, "one cub, got " + cubs.size());
        HydeEntity cub = cubs.getFirst();
        h.assertTrue(cub.owned() && cub.isOwnedBy(owner), "the cub is its mother's owner's");
        h.assertTrue(cub.ageStage() == HydeAge.Stage.BABY && cub.young(), "born today");
        h.assertTrue(female.getUUID().equals(cub.kin().mother()) && male.getUUID().equals(cub.kin().father()), "it knows its parents");
        h.assertTrue(cub.phenotype() == female.phenotype() || cub.phenotype() == male.phenotype()
                || HydeHabitat.DEFAULT.inheritChance() < 1, "a coat from its parents");
        h.assertTrue(!HydeBreeding.pair(HydeBreeding.parent(female), HydeBreeding.parent(cub)), "never with her own young");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aYoungHydeLeavesNoLoot(GameTestHelper h) {
        floor(h);
        HydeEntity cub = h.spawn(ModEntityTypes.HYDE.get(), new BlockPos(4, 2, 4));
        cub.setAge(5 * HydeAge.DAY);
        cub.hurt(h.getLevel().damageSources().generic(), Float.MAX_VALUE);
        h.runAfterDelay(30, () -> {
            h.assertItemEntityCountIs(dev.zsskayr.merlins_inferno.registry.ModItems.DEVIL_FLESH.get(), new BlockPos(4, 2, 4), 4, 0);
            h.succeed();
        });
    }
}
