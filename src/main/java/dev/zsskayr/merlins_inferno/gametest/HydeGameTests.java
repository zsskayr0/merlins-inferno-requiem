package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.*;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeGameTests {
    private static HydeEntity spawn(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++)
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        HydeEntity mount = h.spawn(ModEntityTypes.HYDE.get(), 4, 2, 3);
        mount.setYRot(0);
        mount.setOnGround(true);
        return mount;
    }

    @GameTest(template = "bench_empty")
    public static void hydeRejectsForeignIntentAndClearsOnDismount(GameTestHelper h) {
        var mount = spawn(h);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        var other = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        h.assertTrue(!other.startRiding(mount), "foreign passenger");
        h.assertTrue(owner.startRiding(mount), "owner must mount");
        h.assertTrue(!other.startRiding(mount), "second seat");
        var jump = new HydeLocomotion.Intent(1, 0, 0, true, false, false, true, false);
        mount.acceptInput(other, jump, 8);
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.onGround() && mount.groundSpeed() == 0, "non-owner input moved the mount");
        mount.acceptInput(owner, jump, 8);
        owner.stopRiding();
        h.assertTrue(!mount.isVehicle(), "passenger must be detached");
        h.assertTrue(owner.startRiding(mount, true), "force immediate reattachment within cooldown");
        double floor = mount.getY();
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.getY() == floor && mount.groundSpeed() == 0, "pending jump must not survive dismount");
        mount.acceptInput(owner, jump, 8);
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.getY() == floor && mount.jumpStage() == 1, "press should only prepare the jump");
        mount.acceptInput(owner, HydeLocomotion.Intent.idle(0), 0);
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.getY() > floor, "release must launch the rider");
        owner.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void hydeKeepsOwnerGearBudgetAndCoat(GameTestHelper h) {
        var mount = spawn(h);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        mount.setPhenotype(HydePhenotype.QUARTZ);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.zsskayr.merlins_inferno.registry.ModItems.DEMONBLOOD_HYDE_ARMOR.get()));
        owner.interactOn(mount, InteractionHand.MAIN_HAND);
        h.assertTrue(owner.getMainHandItem().isEmpty() && mount.isWearingBodyArmor(), "armor transfer");
        var data = mount.saveWithoutId(new CompoundTag());
        data.putInt("HydeGlideTicks", 79);
        var restored = ModEntityTypes.HYDE.get().create(h.getLevel());
        restored.load(data);
        h.assertTrue(restored.mayRide(owner) && restored.isPersistenceRequired(), "missing persistent owner");
        h.assertTrue(restored.glideTicks() == 79 && restored.phenotype() == HydePhenotype.QUARTZ, "reset after reload");
        h.assertTrue(restored.getItemBySlot(EquipmentSlot.BODY).is(dev.zsskayr.merlins_inferno.registry.ModItems.DEMONBLOOD_HYDE_ARMOR.get()), "armor missing");
        restored.tick();
        h.assertTrue(restored.getAttributeValue(Attributes.ARMOR) == 20, "body armor must confer protection");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void hydeRunsOnLavaWithoutBurning(GameTestHelper h) {
        var mount = spawn(h);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        h.assertTrue(mount.fireImmune() && !mount.hurt(mount.damageSources().inFire(), 3)
                && !mount.hurt(mount.damageSources().lava(), 4), "fire or lava damaged Hyde");
        // Replace the floor instead of raising it. The test enclosure needs headroom for the rider.
        for (int x = 2; x <= 6; x++) for (int z = 1; z <= 7; z++)
            h.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
        double bottom = mount.getY() - 1;
        mount.setOnGround(false);
        h.assertTrue(owner.startRiding(mount), "rider on lava course");
        for (int t = 0; t < 8 && !mount.onGround(); t++) mount.tick();
        h.assertTrue(mount.onGround() && Math.abs(mount.getY() - bottom - .5) < .01,
                "failed to land on lava, height=" + (mount.getY() - bottom));
        double start = mount.getZ();
        // Manual entity ticks share a single world tick. Send one continuous input, not a packet flood.
        mount.acceptInput(owner, new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false), 1);
        for (int t = 0; t < 10; t++) mount.tick();
        h.assertTrue(mount.onGround() && Math.abs(mount.getY() - bottom - .5) < .01,
                "failed to settle on lava surface, height=" + (mount.getY() - bottom));
        h.assertTrue(mount.getZ() > start + 2, "lava travel distance=" + (mount.getZ() - start) + " speed=" + mount.groundSpeed());
        h.assertTrue(mount.getHealth() == mount.getMaxHealth(), "lava damage while crossing");
        mount.acceptInput(owner, new HydeLocomotion.Intent(0, 0, 0, false, false, false, true, true), 24);
        mount.tick();
        h.assertTrue(mount.jumpStage() == 1, "jump did not start charging on lava");
        mount.acceptInput(owner, HydeLocomotion.Intent.idle(0), 0);
        mount.tick();
        h.assertTrue(!mount.onGround() && mount.getY() > bottom + 1,
                "jump from lava, height=" + (mount.getY() - bottom) + " state=" + mount.movementState());
        owner.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void hydeLandingProtectsMountAndSeatedRider(GameTestHelper h) {
        var mount = spawn(h);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(!mount.causeFallDamage(100, 1, mount.damageSources().fall()), "wild fall immunity");
        h.assertTrue(!mount.hurt(mount.damageSources().fall(), 100), "direct fall damage");
        h.assertTrue(mount.getHealth() == mount.getMaxHealth(), "unmounted fall immunity");
        mount.configureDevelopmentMount(rider);
        h.assertTrue(rider.startRiding(mount), "ride before falling");
        for (boolean glide : new boolean[]{false, true}) {
            mount.setPos(mount.position().add(0, 1.2, 0));
            mount.setOnGround(false);
            mount.setDeltaMovement(0, -1.75, 0);
            mount.fallDistance = 28;
            mount.acceptInput(rider, new HydeLocomotion.Intent(0, 0, 0, false, false, false, false, glide), glide ? 16 : 0);
            mount.travel(Vec3.ZERO);
            h.assertTrue(mount.onGround() && mount.getHealth() == mount.getMaxHealth(), "impact with glide=" + glide);
            h.assertTrue(rider.getHealth() == rider.getMaxHealth(), "seated rider took fall damage");
        }
        rider.stopRiding();
        h.assertTrue(rider.causeFallDamage(9, 1, rider.damageSources().fall()), "immunity leaked to dismounted rider");
        h.assertTrue(mount.hurt(mount.damageSources().generic(), 2), "non-fall damage should still work");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void hydeCanBackOutUnderLowCeiling(GameTestHelper h) {
        var mount = spawn(h);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        h.setBlock(new BlockPos(4, 4, 3), Blocks.STONE);
        rider.interactOn(mount, InteractionHand.MAIN_HAND);
        double start = mount.getZ();
        mount.acceptInput(rider, new HydeLocomotion.Intent(-1, 0, 0, false, false, false, false, false), 0);
        for (int i = 0; i < 8; i++) mount.travel(Vec3.ZERO);
        h.assertTrue(mount.isVehicle() && mount.getZ() < start - .7, "overhang trapped the rider");
        rider.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void hydeMigratesBondAndIgnoresOwnersAttacks(GameTestHelper h) {
        var mount = spawn(h);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        var data = mount.saveWithoutId(new CompoundTag());
        h.assertTrue(owner.getUUID().equals(data.getUUID("Owner")), "missing vanilla pet owner");
        data.remove("Owner");
        var restored = ModEntityTypes.HYDE.get().create(h.getLevel());
        restored.load(data);
        h.assertTrue(restored.isTame() && restored.isOwnedBy(owner), "legacy bond did not migrate");
        h.assertTrue(restored.skipAttackInteraction(owner), "owner swing should be ignored");
        h.assertTrue(!restored.hurt(owner.damageSources().playerAttack(owner), 5), "owner damaged pet");
        h.assertTrue(restored.hurt(restored.damageSources().generic(), 2), "pet immune to unrelated damage");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void hydeCannotHitThroughWall(GameTestHelper h) {
        var mount = spawn(h);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        mount.befriend(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.FRIENDS); // the charge under a rider comes with Friends
        rider.interactOn(mount, InteractionHand.MAIN_HAND);
        h.assertTrue(mount.isVehicle(), "clear seat must be usable");
        mount.setPos(mount.position().add(0, 0, -.25));
        var enemy = h.spawn(EntityType.ZOMBIE, 4, 2, 5);
        for (int y = 2; y < 5; y++) h.setBlock(new BlockPos(4, y, 4), Blocks.STONE);
        mount.setDeltaMovement(0, 0, .7);
        mount.acceptInput(rider, new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false), HydeInputBuffer.CHARGE);
        mount.travel(Vec3.ZERO);
        h.assertTrue(enemy.getHealth() == enemy.getMaxHealth(), "damage crossed solid wall");
        h.assertTrue(mount.movementState() != HydeMovementState.CHARGE, "wall must end charge");
        rider.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void hydeChargeStopsOnFirstHostile(GameTestHelper h) {
        var mount = spawn(h);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        mount.befriend(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.FRIENDS); // the charge under a rider comes with Friends
        rider.startRiding(mount);
        var first = h.spawn(EntityType.ZOMBIE, 4, 2, 5);
        var second = h.spawn(EntityType.ZOMBIE, 4, 2, 6);
        var pet = h.spawn(EntityType.WOLF, 4, 2, 4);
        mount.setDeltaMovement(0, 0, .7);
        var run = new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false);
        mount.acceptInput(rider, run, HydeInputBuffer.CHARGE);
        mount.travel(Vec3.ZERO);
        h.assertTrue(first.getHealth() < first.getMaxHealth() && first.isAlive(), "missing bounded impact");
        h.assertTrue(mount.movementState() == HydeMovementState.IMPACT, "missing impact");
        h.assertTrue(second.getHealth() == second.getMaxHealth() && pet.getHealth() == pet.getMaxHealth(), "collateral damage");
        rider.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aRiderChargesOnlyFromFriends(GameTestHelper h) {
        var mount = spawn(h);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        h.assertTrue(rider.startRiding(mount, true), "rider");
        var run = new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false);
        mount.befriend(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.TOLERANT);
        mount.setDeltaMovement(0, 0, .7);
        mount.acceptInput(rider, run, HydeInputBuffer.CHARGE);
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.movementState() != HydeMovementState.CHARGE, "a Tolerant Hyde charged under its rider");
        mount.befriend(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.FRIENDS);
        mount.acceptInput(rider, run, HydeInputBuffer.CHARGE);
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.movementState() == HydeMovementState.CHARGE, "a Friend did not charge");
        rider.stopRiding();
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void alightItRunsOverWaterAndSinksAsItStops(GameTestHelper h) {
        var mount = spawn(h);
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
        double top = h.absolutePos(new BlockPos(4, 1, 3)).getY() + 8 / 9.0;
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        mount.befriend(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.FRIENDS);
        h.assertTrue(rider.startRiding(mount, true), "rider");
        mount.setOnGround(true);
        mount.setDeltaMovement(0, 0, .4);
        mount.acceptInput(rider, new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false), HydeInputBuffer.CHARGE);
        for (int i = 0; i < 3; i++) {
            mount.travel(Vec3.ZERO);
            h.assertTrue(mount.onGround() && Math.abs(mount.getY() - top) < .05, "the water must bear it");
        }
        mount.acceptInput(rider, HydeLocomotion.Intent.idle(0), 0);
        mount.setDeltaMovement(Vec3.ZERO);
        for (int i = 0; i < 4; i++) mount.travel(Vec3.ZERO);
        h.assertTrue(mount.getY() < top - .05, "it must go under once it stands");
        rider.stopRiding();
        h.succeed();
    }
}
