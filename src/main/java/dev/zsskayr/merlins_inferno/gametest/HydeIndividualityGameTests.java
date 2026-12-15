package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Personality and traits on a real Hyde: native attributes, saves, the old builds, riding numbers and obedience. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeIndividualityGameTests {
    private static final ResourceLocation TRAITS = ResourceLocation.fromNamespaceAndPath("merlins_inferno", "individuality");

    private static void floor(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static HydeEntity hyde(GameTestHelper h, Personality personality, Trait... traits) {
        HydeEntity mount = h.spawn(ModEntityTypes.HYDE.get(), 4, 2, 2);
        mount.setYRot(0);
        mount.setOnGround(true);
        mount.setIndividuality(new Individuality(personality, List.of(traits)));
        return mount;
    }

    private static boolean near(double a, double b, double tolerance) { return Math.abs(a - b) <= tolerance; }

    /** How many copies of the trait modifier an attribute carries: never more than one. */
    private static int copies(HydeEntity mount, Holder<Attribute> attribute) {
        var instance = mount.getAttribute(attribute);
        return (int)instance.getModifiers().stream().filter(m -> m.id().equals(TRAITS)).count();
    }

    private static HydeEntity reload(GameTestHelper h, CompoundTag data) {
        var copy = ModEntityTypes.HYDE.get().create(h.getLevel());
        copy.load(data);
        return copy;
    }

    @GameTest(template = "bench_empty")
    public static void traitsReachTheNativeAttributesOnce(GameTestHelper h) {
        floor(h);
        var plain = hyde(h, Personality.CALM);
        double health = plain.getMaxHealth(), bite = plain.getAttributeValue(Attributes.ATTACK_DAMAGE),
                knockback = plain.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),
                toughness = plain.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        for (var attribute : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.KNOCKBACK_RESISTANCE, Attributes.ARMOR_TOUGHNESS))
            h.assertTrue(copies(plain, attribute) == 0, "a Hyde without traits carries a trait modifier");
        plain.discard();

        var strong = hyde(h, Personality.BOLD, CreatureTraits.ROBUST, CreatureTraits.POWERFUL);
        h.assertTrue(near(strong.getMaxHealth(), health * 1.15, 1e-3), "Robust health " + strong.getMaxHealth() + " vs " + health);
        h.assertTrue(near(strong.getAttributeValue(Attributes.ATTACK_DAMAGE), bite * 1.12, 1e-6), "Powerful bite");
        h.assertTrue(near(strong.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), knockback * 1.10, 1e-6), "Robust knockback");
        // Setting the same set again, saving and loading twice: still one modifier each, still the same numbers.
        strong.setIndividuality(strong.individuality());
        var once = reload(h, strong.saveWithoutId(new CompoundTag()));
        var twice = reload(h, once.saveWithoutId(new CompoundTag()));
        for (var attribute : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.KNOCKBACK_RESISTANCE))
            h.assertTrue(copies(strong, attribute) == 1 && copies(twice, attribute) == 1, "duplicated modifier on " + attribute);
        h.assertTrue(twice.individuality().equals(strong.individuality()), "traits changed on reload: " + twice.individuality().encode());
        h.assertTrue(near(twice.getMaxHealth(), strong.getMaxHealth(), 1e-3)
                && near(twice.getAttributeValue(Attributes.ATTACK_DAMAGE), strong.getAttributeValue(Attributes.ATTACK_DAMAGE), 1e-6),
                "numbers changed on reload");
        strong.discard();

        var tough = hyde(h, Personality.CALM, CreatureTraits.RESILIENT);
        h.assertTrue(near(tough.getAttributeValue(Attributes.ARMOR_TOUGHNESS), toughness + 2, 1e-6), "Resilient toughness");
        tough.setIndividuality(new Individuality(Personality.CALM, List.of(CreatureTraits.FRAGILE, CreatureTraits.FRAIL)));
        h.assertTrue(near(tough.getAttributeValue(Attributes.ARMOR_TOUGHNESS), toughness, 1e-6) && copies(tough, Attributes.ARMOR_TOUGHNESS) == 0,
                "an old trait left its toughness behind");
        h.assertTrue(near(tough.getMaxHealth(), health * .9, 1e-3) && near(tough.getAttributeValue(Attributes.ATTACK_DAMAGE), bite * .9, 1e-6),
                "Fragile and Frail");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void woundsAndBreathKeepTheirShareAcrossTraitsAndSaves(GameTestHelper h) {
        floor(h);
        var mount = hyde(h, Personality.CURIOUS);
        mount.setHealth(mount.getMaxHealth() * .5F);
        mount.setIndividuality(new Individuality(Personality.CURIOUS, List.of(CreatureTraits.ROBUST, CreatureTraits.TIRELESS)));
        h.assertTrue(near(mount.getHealth() / mount.getMaxHealth(), .5, .01), "health share lost: " + mount.getHealth());
        int capacity = mount.mountMaxStamina();
        var copy = reload(h, mount.saveWithoutId(new CompoundTag()));
        h.assertTrue(near(copy.getHealth(), mount.getHealth(), .05), "health " + copy.getHealth() + " vs " + mount.getHealth());
        h.assertTrue(copy.mountMaxStamina() == capacity && copy.stamina() == mount.stamina(), "stamina changed on reload");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void tirelessAndResilientShowOnTheLiveHyde(GameTestHelper h) {
        floor(h);
        var plain = hyde(h, Personality.CALM);
        int capacity = plain.mountMaxStamina();
        plain.setHealth(20);
        plain.heal(10);
        float healed = plain.getHealth() - 20;
        plain.discard();
        var tireless = hyde(h, Personality.CALM, CreatureTraits.TIRELESS, CreatureTraits.RESILIENT);
        h.assertTrue(near(tireless.mountMaxStamina(), capacity * 1.15, 1.01), "Tireless " + tireless.mountMaxStamina() + " vs " + capacity);
        h.assertTrue(tireless.stamina() == tireless.mountMaxStamina(), "a new trait set left the bar part empty");
        tireless.setHealth(20);
        tireless.heal(10);
        h.assertTrue(near(tireless.getHealth() - 20, healed * 1.10, 1e-3), "Resilient healing " + (tireless.getHealth() - 20));
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void oldBuildsBecomeTraitsWithoutARoll(GameTestHelper h) {
        floor(h);
        String[][] cases = {{"LIGHTFOOTED", "WARY", "athletic", "cautious"}, {"POWERFUL", "BOLD", "relentless", "bold"},
                {"BALANCED", "CALM", "tireless", "calm"}, {"", "", "tireless", null}};
        for (String[] c : cases) {
            var source = hyde(h, Personality.AGGRESSIVE, CreatureTraits.NIMBLE, CreatureTraits.SLUGGISH);
            source.setHealth(source.getMaxHealth() * .4F);
            var data = source.saveWithoutId(new CompoundTag());
            source.discard();
            // What a save from before traits looked like: a build inside the effort, a temper at the top.
            data.remove(Individuality.TAG);
            var effort = data.getCompound("HydeEffort");
            effort.remove("Capacity");
            effort.putInt("Reserve", 750);
            if (c[0].isEmpty()) effort.remove("Build"); else effort.putString("Build", c[0]);
            data.put("HydeEffort", effort);
            if (c[1].isEmpty()) data.remove("HydeTemper"); else data.putString("HydeTemper", c[1]);
            var migrated = reload(h, data);
            var who = migrated.individuality();
            h.assertTrue(who.traits().size() == 1 && who.traits().get(0).id().equals(c[2]), c[0] + " became " + who.encode());
            if (c[3] != null) h.assertTrue(who.personality().id().equals(c[3]), c[1] + " became " + who.personality().id());
            h.assertTrue(near(migrated.getHealth() / migrated.getMaxHealth(), .4, .01), "wounds not kept on migration");
            // Half of the old 1500 stays half of the new bar.
            h.assertTrue(near((double)migrated.stamina() / migrated.mountMaxStamina(), .5, .02),
                    "stamina share " + migrated.stamina() + "/" + migrated.mountMaxStamina());
            // The same old save read twice is the same Hyde, and once saved it stays what it became.
            h.assertTrue(reload(h, data).individuality().equals(who), "the migration rolled");
            h.assertTrue(reload(h, migrated.saveWithoutId(new CompoundTag())).individuality().equals(who), "changed after its first save");
        }
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void individualityFollowsOwnershipChanges(GameTestHelper h) {
        floor(h);
        var mount = hyde(h, Personality.CAUTIOUS, CreatureTraits.SUREFOOTED, CreatureTraits.RESTLESS);
        var first = h.makeMockPlayer(GameType.SURVIVAL);
        var second = h.makeMockPlayer(GameType.SURVIVAL);
        var who = mount.individuality();
        mount.configureDevelopmentMount(first);
        h.assertTrue(mount.individuality().equals(who), "taming changed it");
        mount.setOwnerUUID(second.getUUID());
        var copy = reload(h, mount.saveWithoutId(new CompoundTag()));
        h.assertTrue(copy.individuality().equals(who) && copy.isOwnedBy(second), "a new owner changed it");
        h.succeed();
    }

    private static double runUp(GameTestHelper h, Trait... traits) {
        var mount = hyde(h, Personality.CALM, traits);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        h.assertTrue(rider.startRiding(mount, true), "rider");
        // Manual entity ticks share one world tick: one continuous input, as in HydeGameTests.
        mount.acceptInput(rider, new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false), 1);
        for (int t = 0; t < 8; t++) mount.tick();
        double speed = mount.groundSpeed();
        rider.stopRiding();
        mount.discard();
        return speed;
    }

    @GameTest(template = "bench_empty")
    public static void explosiveGetsGoingSoonerSluggishLater(GameTestHelper h) {
        floor(h);
        double base = runUp(h), quick = runUp(h, CreatureTraits.EXPLOSIVE), slow = runUp(h, CreatureTraits.SLUGGISH);
        h.assertTrue(base > .1, "the run-up did not start: " + base);
        h.assertTrue(quick > base && base > slow, "run-up " + quick + " / " + base + " / " + slow);
        h.assertTrue(near(quick / base, 1.12, .04) && near(slow / base, .88, .04), "ratios " + quick / base + " " + slow / base);
        h.succeed();
    }

    private static int chargeSpend(GameTestHelper h, Trait... traits) {
        var mount = hyde(h, Personality.CALM, traits);
        var rider = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(rider);
        mount.befriend(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.FRIENDS); // the charge under a rider comes with Friends
        h.assertTrue(rider.startRiding(mount, true), "rider");
        int before = mount.stamina();
        float health = mount.getHealth();
        mount.setDeltaMovement(0, 0, .7);
        mount.acceptInput(rider, new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, false), HydeInputBuffer.CHARGE);
        mount.travel(Vec3.ZERO);
        h.assertTrue(mount.movementState() == HydeMovementState.CHARGE, "no charge for " + List.of(traits));
        h.assertTrue(mount.getHealth() == health, "a rested charge cost health");
        int spent = before - mount.stamina();
        rider.stopRiding();
        mount.discard();
        return spent;
    }

    @GameTest(template = "bench_empty")
    public static void relentlessChargesForLessButNeverFree(GameTestHelper h) {
        floor(h);
        int base = chargeSpend(h), relentless = chargeSpend(h, CreatureTraits.RELENTLESS);
        h.assertTrue(base >= 18, "the charge's opening cost: " + base);
        h.assertTrue(relentless < base && relentless >= Math.floor(base * .8), "Relentless " + relentless + " vs " + base);
        h.succeed();
    }

    @GameTest(template = "bench_empty", timeoutTicks = 260)
    public static void aCuriousCompanionStillStaysWhenTold(GameTestHelper h) {
        floor(h);
        var mount = hyde(h, Personality.CURIOUS);
        var owner = h.makeMockPlayer(GameType.SURVIVAL);
        mount.configureDevelopmentMount(owner);
        mount.receiveOrder(owner, HydeBehaviour.Order.STAY.ordinal());
        var start = mount.position();
        var item = new ItemEntity(h.getLevel(), h.absoluteVec(new Vec3(4.5, 2, 6.5)).x, h.absoluteVec(new Vec3(4.5, 2, 6.5)).y,
                h.absoluteVec(new Vec3(4.5, 2, 6.5)).z, new ItemStack(Items.BONE));
        item.setNeverPickUp();
        item.setUnlimitedLifetime();
        h.getLevel().addFreshEntity(item);
        h.runAfterDelay(200, () -> {
            h.assertTrue(mount.position().distanceTo(start) < 1.5, "a staying Curious Hyde walked off: "
                    + mount.position().distanceTo(start) + " " + mount.debugStatus());
            item.discard();
            h.succeed();
        });
    }
}
