package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenKind;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeEcology;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeHabitat;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.vessel.CreatureVessels;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Age and growth against a real level: body, collisions, riding, Hyde Kibble, saving, the Soul Vessel and wild ages. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeAgeGameTests {
    private static final long DAY = HydeAge.DAY;

    private static void floor(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static ServerPlayer player(GameTestHelper h, String name) {
        var player = FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(
                java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
        return player;
    }

    private static HydeEntity owned(GameTestHelper h, ServerPlayer owner, long age) {
        HydeEntity hyde = h.spawn(ModEntityTypes.HYDE.get(), 4, 2, 4);
        hyde.configureDevelopmentMount(owner);
        // The reference body is a male's: a female is a little smaller.
        hyde.kin().sex(dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex.MALE);
        hyde.setAge(age);
        return hyde;
    }

    private static boolean near(double a, double b, double eps) { return Math.abs(a - b) <= eps; }

    @GameTest(template = "bench_empty")
    public static void theBodyIsAsBigAsTheAge(GameTestHelper h) {
        floor(h);
        HydeEntity hyde = owned(h, player(h, "age_body"), 0);
        for (double day : new double[]{0, 3, 8, 15, 25, 60, 90}) {
            hyde.setAge((long)(day * DAY));
            hyde.refreshDimensions();
            double scale = HydeAge.scale((long)(day * DAY));
            h.assertTrue(near(hyde.getScale(), scale, 1e-3), "scale at day " + day + ": " + hyde.getScale());
            h.assertTrue(near(hyde.getBbWidth(), 1.35 * scale, 1e-3), "width at day " + day + ": " + hyde.getBbWidth());
            h.assertTrue(near(hyde.getBbHeight(), 1.55 * scale, 1e-3), "height at day " + day + ": " + hyde.getBbHeight());
            h.assertTrue(near(hyde.getEyeHeight(), 1.3 * scale, 1e-3), "eyes at day " + day + ": " + hyde.getEyeHeight());
        }
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aGrownFemaleIsATenthSmaller(GameTestHelper h) {
        floor(h);
        HydeEntity hyde = owned(h, player(h, "age_female"), HydeAge.ADULT_AGE);
        hyde.kin().sex(dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex.FEMALE);
        hyde.refreshYouth();
        h.assertTrue(near(hyde.getScale(), HydeAge.FEMALE, 1e-3), "scale " + hyde.getScale());
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void anAdultIsExactlyTheApprovedHyde(GameTestHelper h) {
        floor(h);
        HydeEntity hyde = owned(h, player(h, "age_adult"), HydeAge.ADULT_AGE);
        h.assertTrue(hyde.getScale() == 1F, "scale " + hyde.getScale());
        h.assertTrue(near(hyde.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getValue()
                / hyde.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue(),
                hyde.individuality().stats().multiplier(dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat.MAX_HEALTH),
                1e-6), "only traits move an adult's health");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void growthWaitsForRoomAndCatchesUp(GameTestHelper h) {
        floor(h);
        HydeEntity hyde = owned(h, player(h, "age_tunnel"), 0);
        // A lid one block above the floor: room for a baby, not for an adult.
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
        hyde.setAge(HydeAge.ADULT_AGE);
        h.assertTrue(hyde.growth().cramped(), "it should be held back");
        h.assertTrue(hyde.getScale() < .5F, "no growth into the lid: " + hyde.getScale());
        h.assertTrue(hyde.ageStage() == Stage.ADULT, "age is never held back");
        h.assertTrue(!hyde.isInWall(), "never inside a block");
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
        hyde.refreshYouth();
        h.assertTrue(hyde.getScale() == 1F && !hyde.growth().cramped(), "caught up once free: " + hyde.getScale());
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void growingNeitherHealsNorHurts(GameTestHelper h) {
        floor(h);
        HydeEntity hyde = owned(h, player(h, "age_share"), 10 * DAY);
        hyde.setHealth(hyde.getMaxHealth() * .5F);
        float before = hyde.getMaxHealth();
        hyde.setAge(40 * DAY);
        h.assertTrue(hyde.getMaxHealth() > before, "a grown Hyde is sturdier");
        h.assertTrue(near(hyde.getHealth() / hyde.getMaxHealth(), .5, .01), "half stays half: " + hyde.getHealth() / hyde.getMaxHealth());
        float full = hyde.getMaxHealth();
        hyde.setHealth(full);
        hyde.setAge(10 * DAY);
        h.assertTrue(near(hyde.getHealth(), hyde.getMaxHealth(), 1e-3), "a full one stays full when the age goes down");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aTeenCarriesARiderAChildDoesNot(GameTestHelper h) {
        floor(h);
        // A mock player: NeoForge's FakePlayer refuses every startRiding.
        var owner = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        HydeEntity hyde = h.spawn(ModEntityTypes.HYDE.get(), 4, 2, 4);
        hyde.configureDevelopmentMount(owner);
        hyde.setAge(8 * DAY - 200);
        h.assertTrue(!owner.startRiding(hyde), "a child carries nobody");
        h.assertTrue(hyde.youthSeconds() > 0, "equipment refused before Teen");
        hyde.setAge(8 * DAY);
        h.assertTrue(hyde.youthSeconds() == 0, "gear from Teen on");
        h.assertTrue(hyde.armorYouthSeconds() > 0, "no armor on a Teen");
        hyde.setAge(15 * DAY);
        h.assertTrue(hyde.armorYouthSeconds() == 0 && hyde.armorable(), "armor from Young Adult on");
        hyde.setAge(8 * DAY);
        h.assertTrue(owner.startRiding(hyde), "a teen carries its owner");
        Vec3 seat = hyde.getPassengerRidingPosition(owner);
        h.assertTrue(near(seat.y - hyde.getY(), 1.45 * hyde.getScale(), 1e-3), "the seat follows the body");
        owner.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aKibbleIsOneDayAndOnlyThat(GameTestHelper h) {
        floor(h);
        var owner = player(h, "age_kibble");
        HydeEntity hyde = owned(h, owner, 2 * DAY);
        hyde.setHealth(hyde.getMaxHealth() * .4F);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HYDE_KIBBLE.get(), 3));
        hyde.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(hyde.growth().age() == 3 * DAY, "one day: " + hyde.growth().age());
        h.assertTrue(owner.getMainHandItem().getCount() == 2, "one kibble eaten");
        h.assertTrue(near(hyde.getHealth() / hyde.getMaxHealth(), .4, .01), "no healing");
        hyde.setAge(HydeAge.GROWTH_CAP);
        hyde.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(owner.getMainHandItem().getCount() == 2, "nothing eaten once fully grown");
        h.assertTrue(hyde.growth().age() == HydeAge.GROWTH_CAP, "never past the cap");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aKibbleIsRefusedWhereItCannotGrow(GameTestHelper h) {
        floor(h);
        var owner = player(h, "age_kibble_lid");
        // The oldest age that still stands under a one-block lid, so one more day would not.
        long fits = 0;
        for (long t = 0; t < 25 * DAY; t += DAY / 20) if (1.55 * HydeAge.scale(t) < .99) fits = t;
        h.assertTrue(1.55 * HydeAge.scale(fits + DAY) > 1, "the next day must not fit");
        HydeEntity hyde = owned(h, owner, fits);
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HYDE_KIBBLE.get(), 1));
        hyde.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(hyde.growth().age() == fits && owner.getMainHandItem().getCount() == 1, "refused, nothing eaten");
        h.assertTrue(!hyde.isInWall(), "never into the lid");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void ageSurvivesSavingAndTheVessel(GameTestHelper h) {
        floor(h);
        var owner = player(h, "age_vessel");
        HydeEntity hyde = owned(h, owner, 37 * DAY + 4321);
        hyde.setHealth(hyde.getMaxHealth() * .7F);
        CompoundTag tag = hyde.saveWithoutId(new CompoundTag());
        HydeEntity copy = ModEntityTypes.HYDE.get().create(h.getLevel());
        copy.load(tag);
        h.assertTrue(copy.growth().age() == hyde.growth().age(), "age saved: " + copy.growth().age());
        h.assertTrue(near(copy.getScale(), hyde.getScale(), 1e-4), "scale saved");
        h.assertTrue(near(copy.getHealth(), hyde.getHealth(), .05), "health saved: " + copy.getHealth() + " vs " + hyde.getHealth());
        h.assertTrue(near(copy.mountMaxStamina(), hyde.mountMaxStamina(), 1), "stamina maximum saved");
        long age = hyde.growth().age();
        var vessel = new ItemStack(ModItems.SOUL_VESSEL.get());
        h.assertTrue(CreatureVessels.store(owner, vessel, hyde), "store");
        var contents = vessel.get(ModDataComponents.SOUL_CONTENTS.get());
        BlockPos block = h.absolutePos(new BlockPos(4, 1, 4));
        h.assertTrue(CreatureVessels.release(owner, vessel, new BlockHitResult(Vec3.atBottomCenterOf(block).add(0, 1, 0),
                Direction.UP, block, false)), "release");
        var back = CreatureVessels.loaded(owner.server, contents.creature());
        h.assertTrue(back instanceof HydeEntity b && b.growth().age() == age, "the vessel suspends growth exactly");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void oldSavesKeepTheirHydes(GameTestHelper h) {
        floor(h);
        HydeEntity grown = owned(h, player(h, "age_legacy"), HydeAge.ADULT_AGE);
        CompoundTag tag = grown.saveWithoutId(new CompoundTag());
        tag.remove("HydeAge");
        tag.putInt("HydeYouth", 0);
        HydeEntity loaded = ModEntityTypes.HYDE.get().create(h.getLevel());
        loaded.load(tag);
        h.assertTrue(loaded.growth().age() == HydeAge.ADULT_AGE && loaded.getScale() == 1F, "a grown one stays the adult");
        tag.putInt("HydeYouth", 1800);
        HydeEntity young = ModEntityTypes.HYDE.get().create(h.getLevel());
        young.load(tag);
        h.assertTrue(young.ageStage() == Stage.TEEN, "a young one stays young, never a baby: " + young.ageStage());
        CompoundTag again = young.saveWithoutId(new CompoundTag());
        HydeEntity twice = ModEntityTypes.HYDE.get().create(h.getLevel());
        twice.load(again);
        h.assertTrue(twice.growth().age() == young.growth().age(), "migrates once");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void theClockIsSimulationNotDaylight(GameTestHelper h) {
        floor(h);
        HydeEntity hyde = owned(h, player(h, "age_clock"), 5 * DAY);
        long before = hyde.growth().age();
        h.getLevel().setDayTime(h.getLevel().getDayTime() + 3 * DAY);
        h.assertTrue(hyde.growth().age() == before, "moving the sun ages nothing");
        for (int i = 0; i < 20; i++) hyde.tick();
        h.assertTrue(hyde.growth().age() == before + 20, "twenty ticks lived, twenty ticks older: " + (hyde.growth().age() - before));
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void wildGroupsHaveAgesThatFitThem(GameTestHelper h) {
        floor(h);
        BlockPos anchor = h.absolutePos(new BlockPos(4, 2, 4));
        var group = HydeEcology.spawnGroup(h.getLevel(), HydeEcology.denTerritoryId(anchor), anchor, 20, HydeDenKind.SMALL.id(),
                Direction.SOUTH, HydeSocial.FAMILY, HydeHabitat.DEFAULT, RandomSource.create(3), MobSpawnType.STRUCTURE);
        h.assertTrue(group.size() >= 2, "a family spawned");
        for (HydeEntity member : group) {
            Role role = member.kin().role();
            long age = member.growth().age();
            String what = String.format(Locale.ROOT, "%s at %.1f days", role, HydeAge.days(age));
            if (role == Role.CUB) h.assertTrue(age < Stage.TEEN.fromTicks() && member.young(), "cub: " + what);
            else h.assertTrue(age >= HydeAge.ADULT_AGE && !member.young(), "parent: " + what);
        }
        h.succeed();
    }
}
