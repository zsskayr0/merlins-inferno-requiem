package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeDrinking;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeForaging;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Healing, hunger and foraging on a real Hyde: fluids, fights, the hand, saves, prey, meat on the ground and orders. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeVitalsGameTests {
    /** Stone floor with a wall round it, so nothing wanders off the test. */
    private static void pen(GameTestHelper h) {
        for (int x = 0; x <= 9; x++) for (int z = 0; z <= 11; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            boolean edge = x == 0 || x == 9 || z == 0 || z == 11;
            for (int y = 2; y <= 3; y++) h.setBlock(new BlockPos(x, y, z), edge ? Blocks.STONE : Blocks.AIR);
        }
    }

    private static HydeEntity hyde(GameTestHelper h, int x, int z, Personality personality, Trait... traits) {
        HydeEntity mount = h.spawn(ModEntityTypes.HYDE.get(), x, 2, z);
        mount.setAge(HydeAge.ADULT_AGE);
        mount.setIndividuality(new Individuality(personality, List.of(traits)));
        // Full unless a test says otherwise, so a test about healing does not turn into a hunt.
        mount.vitals().hunger(HydeVitals.MAX_HUNGER);
        return mount;
    }

    /** Health gained over these ticks from 30, the Hyde held still (no AI) so it stays where it was put. */
    private static float regen(HydeEntity mount, int ticks) {
        mount.setNoAi(true);
        mount.setHealth(30);
        var calm = mount.vitals().save();
        calm.putInt("Calm", HydeVitals.REGEN_DELAY);
        mount.vitals().load(calm);
        for (int i = 0; i < ticks; i++) mount.tick();
        mount.setNoAi(false);
        return mount.getHealth() - 30;
    }

    private static String why(HydeEntity mount) {
        return "[" + mount.foraging().phase() + " active=" + mount.foraging().active() + " | " + mount.debugStatus() + "]";
    }

    private static boolean near(double a, double b, double tolerance) { return Math.abs(a - b) <= tolerance; }

    @GameTest(template = "bench_empty")
    public static void healingIsFasterOnLavaFastestOnSoulLava(GameTestHelper h) {
        pen(h);
        var plain = hyde(h, 2, 2, Personality.CALM);
        h.assertTrue(plain.ground() == HydeVitals.Ground.NORMAL, "stone is " + plain.ground());
        float open = regen(plain, 600);
        plain.discard();
        h.assertTrue(near(open, 2, .01), "1 HP / 15 s in the open: " + open);

        h.setBlock(new BlockPos(5, 1, 5), Blocks.LAVA);
        var lava = hyde(h, 5, 2, Personality.CALM);
        lava.moveTo(h.absoluteVec(new Vec3(5.5, 1.5, 5.5)));
        for (int i = 0; i < 10; i++) lava.tick();
        h.assertTrue(lava.ground() == HydeVitals.Ground.LAVA, "standing on lava reads " + lava.ground() + " at " + lava.position());
        float onLava = regen(lava, 600);
        lava.discard();
        h.assertTrue(near(onLava, 4, .01), "1 HP / 7.5 s on lava: " + onLava);

        h.setBlock(new BlockPos(5, 1, 8), ModFluids.SOUL_LAVA_BLOCK.get());
        var soul = hyde(h, 5, 8, Personality.CALM);
        soul.moveTo(h.absoluteVec(new Vec3(5.5, 1.5, 8.5)));
        for (int i = 0; i < 10; i++) soul.tick();
        h.assertTrue(soul.ground() == HydeVitals.Ground.SOUL_LAVA, "soul lava reads " + soul.ground());
        float onSoul = regen(soul, 600);
        h.assertTrue(near(onSoul, 6, .01), "1 HP / 5 s on Soul Lava: " + onSoul);
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void insideLavaCountsToo(GameTestHelper h) {
        pen(h);
        for (int y = 2; y <= 3; y++) h.setBlock(new BlockPos(4, y, 4), Blocks.LAVA);
        var mount = hyde(h, 2, 2, Personality.CALM);
        mount.moveTo(h.absoluteVec(new Vec3(4.5, 2, 4.5)));
        h.assertTrue(mount.ground() == HydeVitals.Ground.LAVA, "in lava reads " + mount.ground());
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void resilientHealsATenthMore(GameTestHelper h) {
        pen(h);
        var tough = hyde(h, 4, 4, Personality.CALM, CreatureTraits.RESILIENT);
        float healed = regen(tough, 900);
        h.assertTrue(near(healed, 3 * 1.1, .01), "Resilient: " + healed);
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aBlowPutsHealingOffForTwentySeconds(GameTestHelper h) {
        pen(h);
        var mount = hyde(h, 4, 4, Personality.CALM);
        mount.setNoAi(true);
        mount.setHealth(40);
        mount.hurt(mount.damageSources().generic(), 2);
        float after = mount.getHealth();
        for (int i = 0; i < HydeVitals.REGEN_DELAY - 20; i++) mount.tick();
        h.assertTrue(mount.getHealth() == after, "healed during the twenty seconds: " + mount.getHealth() + " vs " + after);
        // The flinch (ten ticks) counts as the fight, then twenty quiet seconds, then a point: well within this.
        for (int i = 0; i < 400; i++) mount.tick();
        h.assertTrue(mount.getHealth() > after, "healing did not come back");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void anEmptyStomachTakesNothingAway(GameTestHelper h) {
        pen(h);
        var mount = hyde(h, 4, 3, Personality.CALM);
        mount.vitals().hunger(0);
        float healed = regen(mount, 600);
        h.assertTrue(near(healed, 2, .01), "starving Hyde heals as fast: " + healed);
        mount.setHealth(mount.getMaxHealth());
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        mount.befriend(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.FRIENDS); // the charge under a rider comes with Friends
        h.assertTrue(rider.startRiding(mount, true), "a starving Hyde can be ridden");
        mount.setDeltaMovement(0, 0, .7);
        mount.acceptInput(rider, new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false), HydeInputBuffer.CHARGE);
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.movementState() == HydeMovementState.CHARGE, "a starving Hyde can charge");
        h.assertTrue(mount.getMaxHealth() > 100 && mount.friendship() != null, "nothing else moved");
        rider.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void handFeedingFillsItAndHeals(GameTestHelper h) {
        pen(h);
        var mount = hyde(h, 4, 4, Personality.CALM);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        h.assertTrue(!mount.vitals().allowHunting(), "taming leaves hunting off");
        mount.setHealth(40);
        mount.vitals().hunger(30);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PORKCHOP, 8));
        mount.mobInteract(owner, InteractionHand.MAIN_HAND);
        float pork = HydeBehaviour.mealHealing(20) * (float)mount.tuning().healing();
        h.assertTrue(near(mount.vitals().hunger(), 50, 1e-6) && near(mount.getHealth(), 40 + pork, 1e-3),
                "pork: hunger " + mount.vitals().hunger() + " health " + mount.getHealth());
        mount.setHealth(mount.getMaxHealth());
        for (int i = 0; i < 4; i++) mount.mobInteract(owner, InteractionHand.MAIN_HAND);
        // 50, 70, 90, 100: three more pieces; the fourth is turned down full and unhurt, and the click does not mount.
        h.assertTrue(mount.vitals().full() && owner.getMainHandItem().getCount() == 4 && owner.getVehicle() != mount,
                "fed past 70 up to full: " + mount.vitals().hunger() + " left " + owner.getMainHandItem().getCount()
                + " riding " + (owner.getVehicle() == mount));
        // Full but hurt: it still takes the meat, for the wound.
        mount.setHealth(40);
        mount.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(owner.getMainHandItem().getCount() == 3 && near(mount.getHealth(), 40 + pork, 1e-3) && mount.vitals().full(),
                "full and hurt: health " + mount.getHealth() + " left " + owner.getMainHandItem().getCount());
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 2));
        mount.vitals().hunger(10);
        mount.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(owner.getMainHandItem().getCount() == 2 && near(mount.vitals().hunger(), 10, 1e-6), "bread is not Hyde food");
        h.succeed();
    }

    @GameTest(template = "bench_empty", timeoutTicks = 100)
    public static void meatTheOwnerDropsAtItsFeetIsEaten(GameTestHelper h) {
        pen(h);
        var mount = hyde(h, 4, 4, Personality.CALM);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        mount.vitals().hunger(50);
        Vec3 at = h.absoluteVec(new Vec3(5.5, 2, 4.5));
        var mine = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.BEEF, 2));
        mine.setThrower(owner);
        mine.setPickUpDelay(10);
        var stranger = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.MUTTON, 1));
        stranger.setPickUpDelay(0);
        h.getLevel().addFreshEntity(mine);
        h.getLevel().addFreshEntity(stranger);
        // 50 + 15 + 15 = 80, a piece every half second once it lands; nobody's mutton stays where it is.
        h.succeedWhen(() -> {
            h.assertTrue(!mine.isAlive() && near(mount.vitals().hunger(), 80, 1), "hunger " + mount.vitals().hunger()
                    + " left " + (mine.isAlive() ? mine.getItem().getCount() : 0));
            h.assertTrue(stranger.isAlive() && stranger.getItem().getCount() == 1, "ate meat nobody gave it");
        });
    }

    // ---- drinking

    /** A 2x2 pool sunk into the pen's floor, open above, with stone banks round it. */
    private static void pool(GameTestHelper h, net.minecraft.world.level.block.Block fluid) {
        for (int x = 7; x <= 8; x++) for (int z = 8; z <= 9; z++) h.setBlock(new BlockPos(x, 1, z), fluid);
    }

    private static void drinksFrom(GameTestHelper h, net.minecraft.world.level.block.Block fluid) {
        pen(h);
        pool(h, fluid);
        var drinker = hyde(h, 2, 3, Personality.CALM);
        drinker.drinking().thirsty();
        h.succeedWhen(() -> h.assertTrue(drinker.drinking().drinks() >= 1, "no drink yet: " + drinker.drinking().phase()
                + " pool " + drinker.drinking().pool() + " " + why(drinker)));
    }

    @GameTest(template = "bench_empty", timeoutTicks = 400)
    public static void aThirstyHydeWalksToTheLavaAndDrinks(GameTestHelper h) { drinksFrom(h, Blocks.LAVA); }

    @GameTest(template = "bench_empty", timeoutTicks = 400)
    public static void soulLavaServesToo(GameTestHelper h) { drinksFrom(h, ModFluids.SOUL_LAVA_BLOCK.get()); }

    @GameTest(template = "bench_empty")
    public static void aMealMakesItThirstySoon(GameTestHelper h) {
        pen(h);
        var mount = hyde(h, 4, 4, Personality.CALM);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        mount.drinking().tick(new HydeForaging.Host() {
            public void attack(net.minecraft.world.entity.LivingEntity target, boolean strike) {}
            public BlockPos range() { return mount.blockPosition(); }
            public int leash() { return 8; }
            public int chaseTicks() { return 0; }
        });
        h.assertTrue(mount.drinking().due() >= HydeDrinking.IDLE_MIN / 4 - 1, "starts unthirsty: " + mount.drinking().due());
        mount.vitals().hunger(50);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 1));
        mount.mobInteract(owner, InteractionHand.MAIN_HAND);
        h.assertTrue(mount.drinking().due() <= HydeDrinking.MEAL_MAX, "a meal should bring the drink closer: " + mount.drinking().due());
        h.succeed();
    }

    @GameTest(template = "bench_empty", timeoutTicks = 200)
    public static void aCompanionOnStayDoesNotGoForADrink(GameTestHelper h) {
        pen(h);
        pool(h, Blocks.LAVA);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        var mount = hyde(h, 2, 3, Personality.CALM);
        mount.configureDevelopmentMount(owner);
        order(mount, owner, HydeBehaviour.Order.STAY);
        mount.drinking().thirsty();
        h.runAfterDelay(160, () -> {
            h.assertTrue(mount.drinking().drinks() == 0 && !mount.drinking().active(), "it left its post to drink");
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty")
    public static void hungerAndTheSwitchSurviveSavesAndOwners(GameTestHelper h) {
        pen(h);
        var mount = hyde(h, 4, 4, Personality.CALM);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        mount.vitals().hunger(42.5);
        mount.allowHunting(true);
        var copy = ModEntityTypes.HYDE.get().create(h.getLevel());
        copy.load(mount.saveWithoutId(new CompoundTag()));
        h.assertTrue(near(copy.vitals().hunger(), 42.5, 1e-6) && copy.vitals().allowHunting(), "lost on reload");
        var other = h.makeMockPlayer(GameType.SURVIVAL);
        copy.setOwnerUUID(other.getUUID());
        h.assertTrue(copy.vitals().allowHunting() && near(copy.vitals().hunger(), 42.5, 1e-6), "a new owner changed it");
        h.succeed();
    }

    // ---- foraging, in real time

    private static long porkOnGround(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(16),
                item -> item.getItem().is(Items.PORKCHOP)).stream().mapToLong(item -> item.getItem().getCount()).sum();
    }

    @GameTest(template = "bench_empty", timeoutTicks = 900)
    public static void aHungryWildHydeKillsAPigAndEatsIt(GameTestHelper h) {
        pen(h);
        var hunter = hyde(h, 2, 2, Personality.BOLD);
        hunter.vitals().hunger(35);
        Pig pig = h.spawn(EntityType.PIG, 7, 2, 9);
        h.succeedWhen(() -> {
            h.assertTrue(!pig.isAlive(), "pig still alive, hunter " + hunter.debugStatus());
            h.assertTrue(hunter.vitals().hunger() >= 50, "it did not eat a piece (a pig drops one to three): " + hunter.vitals().hunger() + " " + why(hunter));
            h.assertTrue(hunter.vitals().sated() || porkOnGround(h) == 0, "stopped with pork left while hungry");
        });
    }

    @GameTest(template = "bench_empty", timeoutTicks = 400)
    public static void meatOnTheGroundIsEatenBeforeAnythingIsKilled(GameTestHelper h) {
        pen(h);
        var hunter = hyde(h, 2, 2, Personality.AGGRESSIVE);
        hunter.vitals().hunger(30);
        Pig pig = h.spawn(EntityType.PIG, 7, 2, 9);
        pig.setNoAi(true);
        var meat = new ItemEntity(h.getLevel(), h.absoluteVec(new Vec3(5.5, 2, 5.5)).x, h.absoluteVec(new Vec3(5.5, 2, 5.5)).y,
                h.absoluteVec(new Vec3(5.5, 2, 5.5)).z, new ItemStack(Items.BEEF, 3));
        h.getLevel().addFreshEntity(meat);
        hunter.setHealth(60);
        h.succeedWhen(() -> {
            h.assertTrue(pig.isAlive() && pig.getHealth() == pig.getMaxHealth(), "it killed with meat lying there");
            // Three pieces of beef eaten on its own: half the hand's healing each, plus at most a point of passive regen.
            float healed = 3 * HydeBehaviour.forageHealing(15) * (float)hunter.tuning().healing();
            h.assertTrue(hunter.getHealth() >= 60 + healed - .05 && hunter.getHealth() <= 60 + healed + 1.5, "health " + hunter.getHealth() + " expected " + (60 + healed));
            // 30 + 15 + 15 = 60, + 15 = 75 (less the little it burns walking over): the third piece carries it past 70.
            h.assertTrue(!meat.isAlive() && near(hunter.vitals().hunger(), 75, 1), "hunger " + hunter.vitals().hunger()
                    + " meat " + (meat.isAlive() ? meat.getItem().getCount() : 0) + " " + why(hunter));
        });
    }

    @GameTest(template = "bench_empty", timeoutTicks = 300)
    public static void itStopsEatingOnceSated(GameTestHelper h) {
        pen(h);
        var hunter = hyde(h, 2, 2, Personality.CALM);
        hunter.vitals().hunger(38);
        var meat = new ItemEntity(h.getLevel(), h.absoluteVec(new Vec3(4.5, 2, 4.5)).x, h.absoluteVec(new Vec3(4.5, 2, 4.5)).y,
                h.absoluteVec(new Vec3(4.5, 2, 4.5)).z, new ItemStack(Items.PORKCHOP, 5));
        h.getLevel().addFreshEntity(meat);
        // 38 + 20 = 58, + 20 = 78: two pieces, then it leaves the other three.
        h.runAfterDelay(260, () -> {
            h.assertTrue(meat.isAlive() && meat.getItem().getCount() == 3, "ate " + (5 - (meat.isAlive() ? meat.getItem().getCount() : 0)) + " " + why(hunter));
            h.assertTrue(near(hunter.vitals().hunger(), 78, 1) && !hunter.foraging().active(), "hunger " + hunter.vitals().hunger());
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty", timeoutTicks = 300)
    public static void twoHydesNeverEatTheSamePieceTwice(GameTestHelper h) {
        pen(h);
        var first = hyde(h, 2, 5, Personality.CALM);
        var second = hyde(h, 7, 5, Personality.CALM);
        first.vitals().hunger(10);
        second.vitals().hunger(10);
        var meat = new ItemEntity(h.getLevel(), h.absoluteVec(new Vec3(4.5, 2, 5.5)).x, h.absoluteVec(new Vec3(4.5, 2, 5.5)).y,
                h.absoluteVec(new Vec3(4.5, 2, 5.5)).z, new ItemStack(Items.PORKCHOP, 1));
        h.getLevel().addFreshEntity(meat);
        h.runAfterDelay(240, () -> {
            double gained = first.vitals().hunger() - 10 + second.vitals().hunger() - 10;
            h.assertTrue(!meat.isAlive() && near(gained, 20, 1), "one piece fed " + gained);
            h.succeed();
        });
    }

    /** Orders are taken face to face, so the owner stands beside it. */
    private static void order(HydeEntity mount, net.minecraft.world.entity.player.Player owner, HydeBehaviour.Order order) {
        owner.moveTo(mount.getX() + 1.6, mount.getY(), mount.getZ());
        mount.receiveOrder(owner, order.ordinal());
        h_assert(mount.activeOrder() == order, "order " + order + " not taken");
    }

    private static void h_assert(boolean ok, String message) {
        if (!ok) throw new net.minecraft.gametest.framework.GameTestAssertException(message);
    }

    private static HydeEntity companion(GameTestHelper h, net.minecraft.world.entity.player.Player owner, boolean allow) {
        var mount = hyde(h, 2, 2, Personality.AGGRESSIVE);
        mount.configureDevelopmentMount(owner);
        order(mount, owner, HydeBehaviour.Order.WANDER);
        mount.vitals().hunger(20);
        mount.allowHunting(allow);
        return mount;
    }

    @GameTest(template = "bench_empty", timeoutTicks = 900)
    public static void aWanderingCompanionHuntsOnlyWhenAllowed(GameTestHelper h) {
        pen(h);
        var mount = companion(h, h.makeMockPlayer(GameType.SURVIVAL), true);
        Pig pig = h.spawn(EntityType.PIG, 7, 2, 9);
        h.succeedWhen(() -> {
            h.assertTrue(!pig.isAlive(), "allowed, wandering and hungry, it did not hunt: " + mount.debugStatus());
            h.assertTrue(mount.vitals().hunger() > 20, "it killed but did not eat");
        });
    }

    @GameTest(template = "bench_empty", timeoutTicks = 400)
    public static void aCompanionLeftOffLeavesThePigAlone(GameTestHelper h) {
        pen(h);
        var mount = companion(h, h.makeMockPlayer(GameType.SURVIVAL), false);
        Pig pig = h.spawn(EntityType.PIG, 6, 2, 7);
        h.runAfterDelay(360, () -> {
            h.assertTrue(pig.isAlive() && pig.getHealth() == pig.getMaxHealth(), "hunted with the switch off");
            h.assertTrue(near(mount.vitals().hunger(), 20, 1), "and nothing came of being hungry: " + mount.vitals().hunger());
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty", timeoutTicks = 400)
    public static void stayAndFollowOutrankHunger(GameTestHelper h) {
        pen(h);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        var mount = companion(h, owner, true);
        order(mount, owner, HydeBehaviour.Order.STAY);
        var start = mount.position();
        Pig pig = h.spawn(EntityType.PIG, 6, 2, 7);
        h.runAfterDelay(300, () -> {
            h.assertTrue(pig.isAlive() && mount.position().distanceTo(start) < 1.5, "a staying Hyde went hunting: " + mount.debugStatus());
            h.succeed();
        });
    }

    @GameTest(template = "bench_empty", timeoutTicks = 400)
    public static void anOrderMidChaseEndsTheHunt(GameTestHelper h) {
        pen(h);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        var mount = companion(h, owner, true);
        Pig pig = h.spawn(EntityType.PIG, 7, 2, 9);
        pig.setNoAi(true);
        // As soon as the chase is under way, the order comes.
        h.succeedWhen(() -> {
            h.assertTrue(mount.foraging().game() == pig, "not chasing yet: " + why(mount));
            order(mount, owner, HydeBehaviour.Order.STAY);
            h.assertTrue(!mount.foraging().active() && mount.foraging().game() == null, "the order did not end the hunt");
        });
    }

    @GameTest(template = "bench_empty")
    public static void aRiderEndsAnyHunt(GameTestHelper h) {
        pen(h);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        var mount = companion(h, rider, true);
        h.spawn(EntityType.PIG, 7, 2, 9);
        for (int i = 0; i < 40; i++) mount.tick();
        h.assertTrue(rider.startRiding(mount, true), "rider");
        mount.tick();
        h.assertTrue(!mount.foraging().active(), "still foraging under a rider");
        rider.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void onlyTheOwnerWithTheProfileOpenFlipsHunting(GameTestHelper h) {
        pen(h);
        var mount = hyde(h, 4, 4, Personality.CALM);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        var stranger = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        mount.requestHunting(stranger, true);
        h.assertTrue(!mount.huntingAllowed(), "a stranger switched it on");
        mount.requestHunting(owner, true);
        h.assertTrue(!mount.huntingAllowed(), "switched on without the profile open");
        owner.containerMenu = new dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu(1, owner.getInventory(), mount);
        mount.requestHunting(owner, true);
        h.assertTrue(mount.huntingAllowed() && mount.vitals().allowHunting(), "the owner could not switch it on");
        stranger.containerMenu = new dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu(2, stranger.getInventory(), mount);
        mount.requestHunting(stranger, false);
        h.assertTrue(mount.huntingAllowed(), "a stranger with the profile switched it off");
        mount.tick();
        h.assertTrue(mount.hungerShown() == Math.round(mount.vitals().hunger()), "hunger shown " + mount.hungerShown());
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void tamedAndNamedAnimalsAreNotPrey(GameTestHelper h) {
        pen(h);
        var named = h.spawn(EntityType.PIG, 3, 2, 3);
        named.setCustomName(net.minecraft.network.chat.Component.literal("Wilbur"));
        var baby = h.spawn(EntityType.PIG, 4, 2, 3);
        baby.setAge(-24000);
        var leashed = h.spawn(EntityType.COW, 5, 2, 3);
        leashed.setLeashedTo(h.makeMockPlayer(GameType.SURVIVAL), true);
        var wild = h.spawn(EntityType.PIG, 6, 2, 3);
        var villager = h.spawn(EntityType.VILLAGER, 7, 2, 3);
        var other = hyde(h, 7, 7, Personality.CALM);
        h.assertTrue(dev.zsskayr.merlins_inferno.entity.hyde.HydeForaging.prey(wild), "a plain pig is prey");
        for (var spared : List.of(named, baby, leashed, villager, other))
            h.assertTrue(!dev.zsskayr.merlins_inferno.entity.hyde.HydeForaging.prey(spared), spared.getType() + " was prey");
        h.succeed();
    }
}
