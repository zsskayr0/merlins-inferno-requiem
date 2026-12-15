package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.vessel.CreatureVessels;
import dev.zsskayr.merlins_inferno.vessel.SoulContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class SoulVesselGameTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        var player = FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(
                java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
        return player;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static HydeEntity hyde(GameTestHelper h, ServerPlayer owner, HydePhenotype coat) {
        HydeEntity mount = h.spawn(ModEntityTypes.HYDE.get(), 4, 2, 4);
        mount.configureDevelopmentMount(owner);
        mount.setPhenotype(coat);
        return mount;
    }

    private static BlockHitResult ground(GameTestHelper h, int x, int z) {
        BlockPos block = h.absolutePos(new BlockPos(x, 1, z));
        return new BlockHitResult(Vec3.atBottomCenterOf(block).add(0, 1, 0), Direction.UP, block, false);
    }

    @GameTest(template = "bench_empty")
    public static void vesselKeepsTheIndividualThroughRepeatedCycles(GameTestHelper h) {
        floor(h);
        var owner = player(h, "vessel_owner");
        for (HydePhenotype coat : HydePhenotype.values()) {
            var mount = hyde(h, owner, coat);
            var id = mount.getUUID();
            mount.setCustomName(Component.literal("Morrigan " + coat.id()));
            mount.setBodyArmorItem(new ItemStack(ModItems.EBONY_HYDE_ARMOR.get()));
            mount.getPersistentData().putString("untouched", coat.id());
            mount.setHealth(57);
            var before = mount.saveWithoutId(new CompoundTag());
            var vessel = new ItemStack(ModItems.SOUL_VESSEL.get());
            HydeEntity current = mount;
            for (int cycle = 0; cycle < 3; cycle++) {
                h.assertTrue(CreatureVessels.store(owner, vessel, current), "store " + coat + " cycle " + cycle);
                h.assertTrue(current.isRemoved() && CreatureVessels.loaded(owner.server, id) == null, "left in the world");
                h.assertTrue(vessel.has(ModDataComponents.SOUL_CONTENTS.get()), "vessel stayed empty");
                h.assertTrue(CreatureVessels.release(owner, vessel, ground(h, 4, 4)), "release " + coat);
                h.assertTrue(!vessel.has(ModDataComponents.SOUL_CONTENTS.get()), "vessel stayed filled");
                current = (HydeEntity)CreatureVessels.loaded(owner.server, id);
                h.assertTrue(current != null, "missing after release");
            }
            h.assertTrue(current.phenotype() == coat && current.getHealth() == 57, "coat or wound changed");
            h.assertTrue(current.individuality().equals(mount.individuality()), "personality or traits changed in storage");
            h.assertTrue(current.getItemBySlot(EquipmentSlot.BODY).is(ModItems.EBONY_HYDE_ARMOR.get()), "armor");
            h.assertTrue(current.getCustomName().getString().equals("Morrigan " + coat.id()), "name");
            h.assertTrue(current.getPersistentData().getString("untouched").equals(coat.id()), "unknown data");
            h.assertTrue(current.mayRide(owner) && current.friendship() == mount.friendship(), "owner or bond");
            var after = current.saveWithoutId(new CompoundTag());
            h.assertTrue(after.getCompound("HydeEffort").equals(before.getCompound("HydeEffort")), "stamina changed in storage");
            current.discard();
        }
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void vesselRefusesStrangersWildAndRidden(GameTestHelper h) {
        floor(h);
        var owner = player(h, "vessel_owner_two");
        var thief = player(h, "vessel_thief");
        var vessel = new ItemStack(ModItems.SOUL_VESSEL.get());
        var wild = h.spawn(ModEntityTypes.HYDE.get(), 4, 2, 4);
        h.assertTrue(!CreatureVessels.store(owner, vessel, wild), "wild");
        wild.discard();
        var cow = h.spawn(EntityType.COW, 4, 2, 4);
        h.assertTrue(!CreatureVessels.store(owner, vessel, cow), "vanilla creature");
        cow.discard();
        var mount = hyde(h, owner, HydePhenotype.BASALT);
        h.assertTrue(!CreatureVessels.store(thief, vessel, mount), "stranger");
        h.assertTrue(owner.startRiding(mount, true) && !CreatureVessels.store(owner, vessel, mount), "ridden");
        owner.stopRiding();
        h.assertTrue(!mount.isRemoved() && !vessel.has(ModDataComponents.SOUL_CONTENTS.get()), "a refusal changed something");
        h.assertTrue(CreatureVessels.store(owner, vessel, mount), "owner");
        h.assertTrue(!CreatureVessels.release(thief, vessel, ground(h, 4, 4)), "stranger released");
        h.assertTrue(vessel.has(ModDataComponents.SOUL_CONTENTS.get()), "stranger emptied the vessel");
        h.assertTrue(CreatureVessels.release(owner, vessel, ground(h, 4, 4)), "cleanup");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void vesselCopiesOpenOnlyOnce(GameTestHelper h) {
        floor(h);
        var owner = player(h, "vessel_copier");
        var mount = hyde(h, owner, HydePhenotype.CARMITE);
        var vessel = new ItemStack(ModItems.SOUL_VESSEL.get());
        h.assertTrue(CreatureVessels.store(owner, vessel, mount), "store");
        ItemStack copy = vessel.copy();
        SoulContents contents = copy.get(ModDataComponents.SOUL_CONTENTS.get());
        h.assertTrue(CreatureVessels.release(owner, vessel, ground(h, 4, 4)), "first");
        h.assertTrue(!CreatureVessels.release(owner, copy, ground(h, 2, 6)), "second release from a copy");
        h.assertTrue(!copy.has(ModDataComponents.SOUL_CONTENTS.get()), "the copy should go hollow");
        h.assertTrue(CreatureVessels.loaded(owner.server, contents.creature()) != null, "one creature remains");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void vesselKeepsItsCreatureWhenThereIsNoRoom(GameTestHelper h) {
        floor(h);
        var owner = player(h, "vessel_cramped");
        var mount = hyde(h, owner, HydePhenotype.QUARTZ);
        var vessel = new ItemStack(ModItems.SOUL_VESSEL.get());
        h.assertTrue(CreatureVessels.store(owner, vessel, mount), "store");
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        h.assertTrue(!CreatureVessels.release(owner, vessel, ground(h, 4, 4)), "released into stone");
        h.assertTrue(vessel.has(ModDataComponents.SOUL_CONTENTS.get()), "contents lost");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void vesselClickDoesNotMountTheHyde(GameTestHelper h) {
        floor(h);
        var owner = player(h, "vessel_clicker");
        var mount = hyde(h, owner, HydePhenotype.BASALT);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SOUL_VESSEL.get()));
        owner.getCooldowns().removeCooldown(ModItems.SOUL_VESSEL.get());
        owner.interactOn(mount, InteractionHand.MAIN_HAND);
        h.assertTrue(!owner.isPassenger() && mount.isRemoved(), "mounted instead of stored");
        h.assertTrue(owner.getMainHandItem().has(ModDataComponents.SOUL_CONTENTS.get()), "vessel stayed empty");
        h.succeed();
    }
}
