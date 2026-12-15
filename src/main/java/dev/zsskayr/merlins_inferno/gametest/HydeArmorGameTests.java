package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeArmorGameTests {
    private static HydeEntity spawn(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        var mount = h.spawn(ModEntityTypes.HYDE.get(), 4, 2, 4);
        // The armor numbers below are for a Hyde with no traits: Robust or Resilient would move them.
        mount.setIndividuality(new Individuality(Personality.CALM, java.util.List.of()));
        return mount;
    }

    private static void wear(HydeEntity mount, Item item) {
        mount.setBodyArmorItem(item == null ? ItemStack.EMPTY : new ItemStack(item));
        mount.tick();
    }

    private static boolean defends(HydeEntity mount, double armor, double toughness, double knockback) {
        return Math.abs(mount.getAttributeValue(Attributes.ARMOR) - armor) < 1e-6
                && Math.abs(mount.getAttributeValue(Attributes.ARMOR_TOUGHNESS) - toughness) < 1e-6
                && Math.abs(mount.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - knockback) < 1e-6;
    }

    private static float taken(HydeEntity mount, DamageSource source) {
        mount.setHealth(mount.getMaxHealth());
        mount.invulnerableTime = 0;
        mount.hurt(source, 20);
        return mount.getMaxHealth() - mount.getHealth();
    }

    @GameTest(template = "bench_empty")
    public static void armorSwapsNeverStack(GameTestHelper h) {
        var mount = spawn(h);
        // Another system's bonus must survive every change of armor.
        mount.getAttribute(Attributes.ARMOR).addPermanentModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath("merlins_inferno", "test_build"), 1,
                AttributeModifier.Operation.ADD_VALUE));
        double speed = mount.getAttributeValue(Attributes.MOVEMENT_SPEED);
        for (int cycle = 0; cycle < 3; cycle++) {
            wear(mount, ModItems.DEMONBLOOD_HYDE_ARMOR.get());
            h.assertTrue(defends(mount, 21, 8, .6), "demonblood");
            wear(mount, ModItems.EBONY_HYDE_ARMOR.get());
            h.assertTrue(defends(mount, 25, 10, .7), "ebony");
            h.assertTrue(mount.getMaxHealth() == 130 && mount.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed,
                    "armor changed something that is not defense");
            wear(mount, ModItems.DEMONBLOOD_HYDE_ARMOR.get());
            h.assertTrue(defends(mount, 21, 8, .6), "back to demonblood");
            wear(mount, null);
            h.assertTrue(defends(mount, 13, 6, .6), "removal left something behind");
        }
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void onlyTheHydeSetsAreAccepted(GameTestHelper h) {
        var mount = spawn(h);
        h.assertTrue(mount.isBodyArmorItem(new ItemStack(ModItems.DEMONBLOOD_HYDE_ARMOR.get()))
                && mount.isBodyArmorItem(new ItemStack(ModItems.EBONY_HYDE_ARMOR.get())), "own sets");
        h.assertTrue(!mount.isBodyArmorItem(new ItemStack(Items.IRON_HORSE_ARMOR))
                && !mount.isBodyArmorItem(new ItemStack(Items.WOLF_ARMOR))
                && !mount.isBodyArmorItem(new ItemStack(ModItems.EBONY_CHESTPLATE.get())), "foreign armor");
        var horse = h.spawn(EntityType.HORSE, 2, 2, 2);
        h.assertTrue(!horse.isBodyArmorItem(new ItemStack(ModItems.EBONY_HYDE_ARMOR.get())), "a horse took it");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void armorSoftensBlowsButNotStrain(GameTestHelper h) {
        var mount = spawn(h);
        var attacker = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 2, 2);
        var blow = mount.damageSources().mobAttack(attacker);
        float bare = taken(mount, blow), starveBare = taken(mount, mount.damageSources().starve());
        wear(mount, ModItems.DEMONBLOOD_HYDE_ARMOR.get());
        float demonblood = taken(mount, blow);
        wear(mount, ModItems.EBONY_HYDE_ARMOR.get());
        float ebony = taken(mount, blow);
        h.assertTrue(ebony > 0 && ebony < demonblood && demonblood < bare,
                "blows " + bare + " / " + demonblood + " / " + ebony);
        h.assertTrue(taken(mount, mount.damageSources().starve()) == starveBare, "armor soaked strain");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void armorSurvivesReloadWithoutStacking(GameTestHelper h) {
        var mount = spawn(h);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        var stack = new ItemStack(ModItems.EBONY_HYDE_ARMOR.get());
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Iron Night"));
        mount.setBodyArmorItem(stack);
        mount.tick();
        HydeEntity current = mount;
        for (int cycle = 0; cycle < 3; cycle++) {
            var data = current.saveWithoutId(new CompoundTag());
            current = ModEntityTypes.HYDE.get().create(h.getLevel());
            current.load(data);
            current.tick();
            h.assertTrue(defends(current, 24, 10, .7), "reload " + cycle);
            h.assertTrue(ItemStack.matches(current.getItemBySlot(EquipmentSlot.BODY), stack), "stack changed");
        }
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void deathGivesTheArmorBackOnce(GameTestHelper h) {
        var loot = h.getLevel().getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean before = loot.get();
        for (boolean mobLoot : new boolean[]{true, false}) {
            var mount = spawn(h);
            var area = new AABB(mount.blockPosition()).inflate(4);
            h.getLevel().getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
            mount.setBodyArmorItem(new ItemStack(ModItems.DEMONBLOOD_HYDE_ARMOR.get()));
            loot.set(mobLoot, h.getLevel().getServer());
            mount.kill();
            loot.set(before, h.getLevel().getServer());
            long dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, area,
                    item -> item.getItem().is(ModItems.DEMONBLOOD_HYDE_ARMOR.get())).size();
            h.assertTrue(dropped == 1, "mob loot " + mobLoot + " dropped " + dropped);
            h.assertTrue(mount.getBodyArmorItem().isEmpty(), "the dead Hyde kept a copy");
            mount.discard();
        }
        h.succeed();
    }
}
